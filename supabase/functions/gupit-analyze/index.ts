import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";
import {
  createGeminiClient,
  DEFAULT_GEMINI_MAX_RETRIES,
  DEFAULT_GEMINI_TIMEOUT_MS,
  FALLBACK_GEMINI_MODEL,
  PRIMARY_GEMINI_MODEL,
  TERTIARY_GEMINI_MODEL,
  type GeminiClient,
} from "../_shared/geminiClient.ts";
import {
  collectCatalogCandidates,
  handleAnalyzeRequest,
  HttpError,
  MAX_CANDIDATES,
  type AuthenticatedUser,
  type CandidateTierFilter,
  type FaceShape,
  type FullScanReservation,
  type HairstyleRow,
  type HairType,
  type PreferencesInput,
  type UsageRequestType,
} from "./analyzeCore.ts";

function buildCorsHeaders(): Record<string, string> {
  const allowedOrigin = Deno.env.get("ALLOWED_ORIGIN")?.trim() || "*";
  const headers: Record<string, string> = {
    "Access-Control-Allow-Origin": allowedOrigin,
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  };
  if (allowedOrigin !== "*") {
    headers["Vary"] = "Origin";
  }
  return headers;
}

function getAnonSupabaseConfig(): { supabaseUrl: string; supabaseAnonKey: string } {
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim() ?? "";
  const supabaseAnonKey =
    Deno.env.get("SUPABASE_ANON_KEY")?.trim() ||
    Deno.env.get("SUPABASE_PUBLISHABLE_KEY")?.trim() ||
    "";

  if (!supabaseUrl || !supabaseAnonKey) {
    throw new HttpError(500, "INTERNAL_ERROR", "Backend authentication is not configured.");
  }

  return { supabaseUrl, supabaseAnonKey };
}

function getServiceRoleConfig(): { supabaseUrl: string; serviceRoleKey: string } {
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim() ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim() ?? "";

  if (!supabaseUrl || !serviceRoleKey) {
    throw new HttpError(500, "INTERNAL_ERROR", "Backend service role is not configured.");
  }

  return { supabaseUrl, serviceRoleKey };
}

function buildGeminiClientFromEnv(): GeminiClient {
  const geminiApiKey = Deno.env.get("GEMINI_API_KEY")?.trim();
  if (!geminiApiKey) {
    console.error(
      "[gupit-analyze] 503 stage=config status=missing_secret error=GEMINI_API_KEY secret is not configured",
    );
    throw new HttpError(
      503,
      "UPSTREAM_UNAVAILABLE",
      "Analysis provider is not configured.",
      true,
    );
  }

  const fallbackModelsEnv = Deno.env.get("GEMINI_FALLBACK_MODELS")?.trim();
  const fallbackModels = fallbackModelsEnv
    ? fallbackModelsEnv.split(",").map((model) => model.trim()).filter(Boolean)
    : [
        Deno.env.get("GEMINI_FALLBACK_MODEL")?.trim() || FALLBACK_GEMINI_MODEL,
        Deno.env.get("GEMINI_TERTIARY_MODEL")?.trim() || TERTIARY_GEMINI_MODEL,
      ];

  return createGeminiClient({
    apiKey: geminiApiKey,
    primaryModel: Deno.env.get("GEMINI_PRIMARY_MODEL")?.trim() || PRIMARY_GEMINI_MODEL,
    fallbackModels,
    timeoutMs: DEFAULT_GEMINI_TIMEOUT_MS,
    maxRetries: DEFAULT_GEMINI_MAX_RETRIES,
  });
}

async function fetchCandidateTier(
  supabase: SupabaseClient,
  filters: CandidateTierFilter,
): Promise<HairstyleRow[]> {
  let query = supabase
    .from("hairstyles")
    .select(
      "id, name, local_alias, barber_script_tl, face_shapes, hair_types, length, maintenance, description, styling_tips, image_url",
    );

  if (filters.faceShape) {
    query = query.contains("face_shapes", [filters.faceShape]);
  }
  if (filters.hairType) {
    query = query.contains("hair_types", [filters.hairType]);
  }
  if (filters.length) {
    query = query.eq("length", filters.length);
  }
  if (filters.maintenance) {
    query = query.eq("maintenance", filters.maintenance);
  }

  const { data, error } = await query.order("id", { ascending: true }).limit(MAX_CANDIDATES);
  if (error) {
    console.error(
      `[gupit-analyze] 503 stage=catalog_query status=${error.code ?? "db_error"} error=${error.message}${
        error.details ? ` (${error.details})` : ""
      }`,
    );
    throw new HttpError(
      503,
      "UPSTREAM_UNAVAILABLE",
      "Could not query hairstyle catalog.",
      true,
    );
  }

  return (data ?? []) as HairstyleRow[];
}

async function queryCatalogCandidates(
  supabase: SupabaseClient,
  faceShape: FaceShape,
  effectiveHairType: HairType,
  preferences: PreferencesInput,
): Promise<HairstyleRow[]> {
  const candidates = await collectCatalogCandidates(
    faceShape,
    effectiveHairType,
    preferences,
    (tier) => fetchCandidateTier(supabase, tier),
  );

  if (candidates.length === 0) {
    console.error(
      `[gupit-analyze] 503 stage=catalog_empty status=200 error=Hairstyle catalog returned 0 rows across all fallback tiers (faceShape=${faceShape}, effectiveHairType=${effectiveHairType})`,
    );
    throw new HttpError(
      503,
      "UPSTREAM_UNAVAILABLE",
      "Hairstyle catalog is currently empty.",
      true,
    );
  }

  return candidates;
}

async function reserveFullScan(
  serviceClient: SupabaseClient,
  userId: string,
  dayStartIso: string,
  resetsAtIso: string,
  dailyLimit: number,
): Promise<FullScanReservation> {
  const { data, error } = await serviceClient.rpc("reserve_ai_full_scan", {
    p_user_id: userId,
    p_day_start: dayStartIso,
    p_resets_at: resetsAtIso,
    p_daily_limit: dailyLimit,
  });

  const row = Array.isArray(data) ? data[0] : data;
  if (error || !row || typeof row.allowed !== "boolean" || typeof row.used_today !== "number") {
    console.error(
      `[gupit-analyze] 503 stage=reserve_full_scan status=${error?.code ?? "rpc_error"} error=${
        error?.message ?? "Invalid reservation RPC response"
      }`,
    );
    throw new HttpError(
      503,
      "UPSTREAM_UNAVAILABLE",
      "Could not verify daily AI scan quota.",
      true,
    );
  }

  return {
    allowed: row.allowed,
    logId: typeof row.log_id === "string" ? row.log_id : null,
    usedToday: row.used_today,
  };
}

async function releaseFullScan(
  serviceClient: SupabaseClient,
  logId: string,
): Promise<void> {
  const { error } = await serviceClient
    .from("ai_usage_logs")
    .delete()
    .eq("id", logId);

  if (error) {
    console.warn(
      `[gupit-analyze] stage=release_full_scan logId=${logId} status=${error.code ?? "db_error"} error=${error.message}`,
    );
  }
}

async function countFullScansInWindow(
  serviceClient: SupabaseClient,
  userId: string,
  dayStartIso: string,
  resetsAtIso: string,
): Promise<number> {
  const { count, error } = await serviceClient
    .from("ai_usage_logs")
    .select("id", { count: "exact", head: true })
    .eq("user_id", userId)
    .eq("request_type", "full_scan")
    .gte("created_at", dayStartIso)
    .lt("created_at", resetsAtIso);

  if (error) {
    console.error(
      `[gupit-analyze] 503 stage=quota_query status=${error.code ?? "db_error"} error=${error.message}`,
    );
    throw new HttpError(
      503,
      "UPSTREAM_UNAVAILABLE",
      "Could not verify daily AI scan quota.",
      true,
    );
  }

  return count ?? 0;
}

async function recordUsageLog(
  serviceClient: SupabaseClient,
  userId: string,
  requestType: UsageRequestType,
): Promise<void> {
  const { error } = await serviceClient
    .from("ai_usage_logs")
    .insert({ user_id: userId, request_type: requestType });

  if (error) {
    console.warn(
      `[gupit-analyze] stage=usage_log_insert requestType=${requestType} status=${
        error.code ?? "db_error"
      } error=${error.message}`,
    );
  }
}

Deno.serve(async (req: Request): Promise<Response> => {
  const corsHeaders = buildCorsHeaders();
  let serviceClient: SupabaseClient | null = null;

  const ensureServiceClient = (): SupabaseClient => {
    if (!serviceClient) {
      const { supabaseUrl, serviceRoleKey } = getServiceRoleConfig();
      serviceClient = createClient(supabaseUrl, serviceRoleKey, {
        auth: { persistSession: false, autoRefreshToken: false },
      });
    }
    return serviceClient;
  };

  return await handleAnalyzeRequest(req, {
    corsHeaders,
    authenticateUser: async (token: string) => {
      const { supabaseUrl, supabaseAnonKey } = getAnonSupabaseConfig();
      const supabase = createClient(supabaseUrl, supabaseAnonKey, {
        auth: { persistSession: false, autoRefreshToken: false },
        global: { headers: { Authorization: `Bearer ${token}` } },
      });

      const { data, error } = await supabase.auth.getUser(token);
      if (error || !data?.user) {
        throw new HttpError(401, "UNAUTHORIZED", "Invalid or expired authentication token.");
      }

      const user: AuthenticatedUser = {
        id: data.user.id,
        emailConfirmedAt: data.user.email_confirmed_at ?? null,
      };

      return {
        user,
        queryCandidates: (faceShape, effectiveHairType, preferences) =>
          queryCatalogCandidates(supabase, faceShape, effectiveHairType, preferences),
      };
    },
    reserveFullScan: (userId, dayStartIso, resetsAtIso, dailyLimit) =>
      reserveFullScan(ensureServiceClient(), userId, dayStartIso, resetsAtIso, dailyLimit),
    releaseFullScan: (logId) => releaseFullScan(ensureServiceClient(), logId),
    countFullScansInWindow: (userId, dayStartIso, resetsAtIso) =>
      countFullScansInWindow(ensureServiceClient(), userId, dayStartIso, resetsAtIso),
    recordUsageLog: (userId, requestType) =>
      recordUsageLog(ensureServiceClient(), userId, requestType),
    getGeminiClient: buildGeminiClientFromEnv,
    visionModelOverride: Deno.env.get("GEMINI_VISION_MODEL")?.trim() || undefined,
    rankModelOverride: Deno.env.get("GEMINI_RANK_MODEL")?.trim() || undefined,
  });
});
