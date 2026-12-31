import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";
import {
  createGeminiClient,
  DEFAULT_GEMINI_MAX_RETRIES,
  DEFAULT_GEMINI_TIMEOUT_MS,
  FALLBACK_GEMINI_MODEL,
  GeminiApiError,
  PRIMARY_GEMINI_MODEL,
  TERTIARY_GEMINI_MODEL,
} from "../_shared/geminiClient.ts";
import {
  collectCatalogCandidates,
  executeAnalyzePipeline,
  HttpError,
  isPlainObject,
  MAX_CANDIDATES,
  MAX_RAW_BODY_BYTES,
  parseAnalyzeRequest,
  type CandidateTierFilter,
  type FaceShape,
  type HairstyleRow,
  type HairType,
  type PreferencesInput,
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

function jsonResponse(
  body: unknown,
  status: number,
  corsHeaders: Record<string, string>,
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json; charset=utf-8",
    },
  });
}

async function readJsonBodyWithLimit(
  req: Request,
  maxBytes: number,
): Promise<Record<string, unknown>> {
  const contentLengthHeader = req.headers.get("content-length");
  if (contentLengthHeader !== null) {
    const contentLength = Number(contentLengthHeader);
    if (Number.isFinite(contentLength) && contentLength > maxBytes) {
      throw new HttpError(413, "PAYLOAD_TOO_LARGE", `Request body exceeds ${maxBytes} bytes.`);
    }
  }

  if (!req.body) {
    throw new HttpError(400, "INVALID_PAYLOAD", "Request body is required.");
  }

  const reader = req.body.getReader();
  const chunks: Uint8Array[] = [];
  let totalBytes = 0;

  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (!value) continue;
      totalBytes += value.byteLength;
      if (totalBytes > maxBytes) {
        await reader.cancel().catch(() => {});
        throw new HttpError(413, "PAYLOAD_TOO_LARGE", `Request body exceeds ${maxBytes} bytes.`);
      }
      chunks.push(value);
    }
  } finally {
    reader.releaseLock();
  }

  if (totalBytes === 0) {
    throw new HttpError(400, "INVALID_PAYLOAD", "Request body cannot be empty.");
  }

  const merged = new Uint8Array(totalBytes);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(new TextDecoder().decode(merged));
  } catch {
    throw new HttpError(400, "INVALID_PAYLOAD", "Request body must be valid JSON.");
  }

  if (!isPlainObject(parsed)) {
    throw new HttpError(400, "INVALID_PAYLOAD", "Request body must be a JSON object.");
  }

  return parsed;
}

async function authenticateCaller(req: Request): Promise<SupabaseClient> {
  const authHeader = req.headers.get("authorization") ?? "";
  const bearerMatch = /^Bearer\s+(.+)$/i.exec(authHeader.trim());
  const token = bearerMatch?.[1]?.trim() ?? "";

  if (!token) {
    throw new HttpError(401, "UNAUTHORIZED", "Missing Bearer authorization token.");
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const supabaseKey =
    Deno.env.get("SUPABASE_ANON_KEY")?.trim() ||
    Deno.env.get("SUPABASE_PUBLISHABLE_KEY")?.trim();

  if (!supabaseUrl || !supabaseKey) {
    throw new HttpError(500, "INTERNAL_ERROR", "Backend authentication is not configured.");
  }

  const supabase = createClient(supabaseUrl, supabaseKey, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { Authorization: `Bearer ${token}` } },
  });

  const { data, error } = await supabase.auth.getUser(token);
  if (error || !data?.user) {
    throw new HttpError(401, "UNAUTHORIZED", "Invalid or expired authentication token.");
  }

  return supabase;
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

Deno.serve(async (req: Request): Promise<Response> => {
  const corsHeaders = buildCorsHeaders();

  if (req.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: corsHeaders });
  }

  try {
    if (req.method !== "POST") {
      throw new HttpError(405, "METHOD_NOT_ALLOWED", "Only POST requests are supported.");
    }

    const contentType = req.headers.get("content-type")?.toLowerCase() ?? "";
    const mediaType = contentType.split(";")[0]?.trim() ?? "";
    if (mediaType !== "application/json") {
      throw new HttpError(400, "INVALID_PAYLOAD", "Content-Type must be application/json.");
    }

    const supabase = await authenticateCaller(req);
    const rawBody = await readJsonBodyWithLimit(req, MAX_RAW_BODY_BYTES);
    const parsedRequest = parseAnalyzeRequest(rawBody);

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

    const geminiClient = createGeminiClient({
      apiKey: geminiApiKey,
      primaryModel: Deno.env.get("GEMINI_PRIMARY_MODEL")?.trim() || PRIMARY_GEMINI_MODEL,
      fallbackModels,
      timeoutMs: DEFAULT_GEMINI_TIMEOUT_MS,
      maxRetries: DEFAULT_GEMINI_MAX_RETRIES,
    });

    const result = await executeAnalyzePipeline(parsedRequest, {
      geminiClient,
      queryCandidates: (faceShape, effectiveHairType, preferences) =>
        queryCatalogCandidates(supabase, faceShape, effectiveHairType, preferences),
      visionModelOverride: Deno.env.get("GEMINI_VISION_MODEL")?.trim() || undefined,
      rankModelOverride: Deno.env.get("GEMINI_RANK_MODEL")?.trim() || undefined,
    });

    return jsonResponse(result, 200, corsHeaders);
  } catch (err) {
    if (err instanceof HttpError || err instanceof GeminiApiError) {
      return jsonResponse(
        {
          error: {
            code: err.code,
            message: err.message,
            retryable: err.retryable,
          },
        },
        err.status,
        corsHeaders,
      );
    }

    console.error("Unhandled gupit-analyze error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse(
      {
        error: {
          code: "INTERNAL_ERROR",
          message: "An unexpected error occurred.",
          retryable: false,
        },
      },
      500,
      corsHeaders,
    );
  }
});
