import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  createGeminiClient,
  FALLBACK_GEMINI_MODEL,
  GeminiApiError,
  PRIMARY_GEMINI_MODEL,
  TERTIARY_GEMINI_MODEL,
  type GeminiLogger,
} from "../_shared/geminiClient.ts";
import {
  buildCandidateTiers,
  buildVisionExtractPayload,
  collectCatalogCandidates,
  executeAnalyzePipeline,
  extractVisionTraits,
  HttpError,
  MAX_BARBER_NOTES_CHARS,
  MAX_WHY_IT_FITS_CHARS,
  parseAnalyzeRequest,
  rankCandidatesDeterministically,
  VISION_SYSTEM_RULES,
  type CandidateTierFilter,
  type HairstyleRow,
} from "./analyzeCore.ts";

const TEST_API_KEY = "AIzaSyTEST_ANALYZE_CORE_KEY";
// Minimal valid JPEG header bytes (\xff\xd8\xff\xe0) encoded in base64
const VALID_JPEG_BASE64 = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]).toString("base64");

const SAMPLE_CANDIDATES: HairstyleRow[] = [
  {
    id: "textured-crop",
    name: "Textured French Crop",
    local_alias: "French Crop / Textured Bangs",
    barber_script_tl: "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    face_shapes: ["oval", "square"],
    hair_types: ["straight", "wavy"],
    length: "short",
    maintenance: "low",
    description: "Point-cut top with forward textured fringe and clean tapered sides.",
    styling_tips: "Work a pea-sized amount of matte clay into towel-dried hair.",
    image_url: "https://example.supabase.co/storage/v1/object/public/blueprints/textured-crop.png",
  },
  {
    id: "ivy-league",
    name: "Classic Ivy League",
    local_alias: null,
    barber_script_tl: null,
    face_shapes: ["oval", "square"],
    hair_types: ["straight"],
    length: "short",
    maintenance: "low",
    description: "Neat tapered sides with enough length on top for a subtle side part.",
    styling_tips: "Comb lightly with a low-shine cream while damp.",
    image_url: null,
  },
  {
    id: "side-part-taper",
    name: "Low Taper Side Part",
    local_alias: "  Hati sa Gilid  ",
    barber_script_tl: "   ",
    face_shapes: ["oval", "square", "round"],
    hair_types: ["straight", "wavy"],
    length: "medium",
    maintenance: "medium",
    description: "Structured side part with gradual low taper around ears and nape.",
    styling_tips: "Blow-dry along the natural part and finish with light pomade.",
    image_url: "   ",
  },
];

function makeGeminiSuccessResponse(jsonData: unknown): Response {
  return new Response(
    JSON.stringify({
      candidates: [
        {
          finishReason: "STOP",
          content: {
            parts: [{ text: JSON.stringify(jsonData) }],
          },
        },
      ],
    }),
    {
      status: 200,
      headers: { "Content-Type": "application/json" },
    },
  );
}

function makeGeminiErrorResponse(status: number, apiStatus: string, message: string): Response {
  return new Response(
    JSON.stringify({
      error: {
        code: status,
        status: apiStatus,
        message,
      },
    }),
    {
      status,
      headers: { "Content-Type": "application/json" },
    },
  );
}

function extractModelFromUrl(url: string | URL | Request): string {
  const raw = typeof url === "string" ? url : url instanceof URL ? url.toString() : url.url;
  const match = /\/models\/([^:]+):generateContent$/.exec(raw);
  return match ? decodeURIComponent(match[1]) : raw;
}

const SILENT_LOGGER: GeminiLogger = {
  warn: () => {},
  error: () => {},
};

const NOOP_SLEEP = async () => {};

describe("extractVisionTraits consistency upgrades", () => {
  it("sets MEDIA_RESOLUTION_HIGH, MINIMAL thinking, omits deprecated sampling params, and enforces visual rubric", async () => {
    const payload = buildVisionExtractPayload(VALID_JPEG_BASE64, "image/jpeg");
    const generationConfig = payload.generationConfig as Record<string, unknown>;

    assert.equal(generationConfig.mediaResolution, "MEDIA_RESOLUTION_HIGH");
    assert.deepEqual(generationConfig.thinkingConfig, { thinkingLevel: "MINIMAL" });
    assert.equal("temperature" in generationConfig, false);
    assert.equal("topP" in generationConfig, false);
    assert.equal("topK" in generationConfig, false);

    assert.match(VISION_SYSTEM_RULES, /S-shaped waves/i);
    assert.match(VISION_SYSTEM_RULES, /hair shaft/i);
    assert.match(VISION_SYSTEM_RULES, /volume.*layering.*bangs|bangs.*tips.*straight/is);
    assert.match(VISION_SYSTEM_RULES, /0\.85/);
    assert.match(VISION_SYSTEM_RULES, /sharpness|lighting|hairline|jawline/i);

    const capturedBodies: Array<Record<string, unknown>> = [];
    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async (_input, init) => {
        capturedBodies.push(JSON.parse(String(init?.body ?? "{}")));
        return makeGeminiSuccessResponse({
          faceDetected: true,
          faceShape: "square",
          hairType: "straight",
          hairDensity: "thick",
          foreheadHeight: "average",
          confidence: 0.93,
        });
      },
    });

    const traits = await extractVisionTraits(client, VALID_JPEG_BASE64, "image/jpeg");
    assert.equal(capturedBodies.length, 1);
    const sentGenConfig = capturedBodies[0].generationConfig as Record<string, unknown>;
    assert.equal(sentGenConfig.mediaResolution, "MEDIA_RESOLUTION_HIGH");
    assert.deepEqual(sentGenConfig.thinkingConfig, { thinkingLevel: "MINIMAL" });
    assert.equal("temperature" in sentGenConfig, false);
    assert.equal("topP" in sentGenConfig, false);
    assert.equal("topK" in sentGenConfig, false);
    assert.deepEqual(traits, {
      faceShape: "square",
      hairType: "straight",
      hairDensity: "thick",
      foreheadHeight: "average",
      confidence: 0.93,
    });
  });
});

describe("parseAnalyzeRequest with profileOverride", () => {
  it("accepts profileOverride without imageBase64 using snake_case contract keys", () => {
    const parsed = parseAnalyzeRequest({
      profileOverride: {
        face_shape: "square",
        hair_type: "straight",
        hair_density: "thick",
        forehead: "high",
      },
      preferences: {
        preferredLength: "short",
        maintenance: "low",
        notes: "Clean office look",
      },
    });

    assert.equal(parsed.mode, "profile_override");
    if (parsed.mode !== "profile_override") throw new Error("Expected profile_override mode");
    assert.deepEqual(parsed.profileOverride, {
      faceShape: "square",
      hairType: "straight",
      hairDensity: "thick",
      foreheadHeight: "high",
    });
    assert.deepEqual(parsed.preferences, {
      preferredLength: "short",
      maintenance: "low",
      hairTypeOverride: undefined,
      notes: "Clean office look",
    });
  });

  it("rejects profileOverride with missing or invalid enum fields", () => {
    assert.throws(
      () =>
        parseAnalyzeRequest({
          profileOverride: {
            face_shape: "square",
            hair_type: "straight",
            hair_density: "thick",
          },
        }),
      (err: unknown) => {
        assert.ok(err instanceof HttpError);
        assert.equal(err.status, 400);
        assert.equal(err.code, "INVALID_PAYLOAD");
        assert.match(err.message, /profileOverride\.forehead/);
        return true;
      },
    );

    assert.throws(
      () =>
        parseAnalyzeRequest({
          profileOverride: {
            face_shape: "hexagon",
            hair_type: "straight",
            hair_density: "thick",
            forehead: "average",
          },
        }),
      (err: unknown) => {
        assert.ok(err instanceof HttpError);
        assert.equal(err.status, 400);
        assert.equal(err.code, "INVALID_PAYLOAD");
        assert.match(err.message, /profileOverride\.face_shape/);
        return true;
      },
    );

    assert.throws(
      () => parseAnalyzeRequest({}),
      (err: unknown) => {
        assert.ok(err instanceof HttpError);
        assert.equal(err.status, 400);
        assert.equal(err.code, "INVALID_PAYLOAD");
        return true;
      },
    );
  });
});

describe("executeAnalyzePipeline fast profileOverride re-rank mode", () => {
  it("skips Stage 1 vision extraction, uses gemini-3.5-flash-lite by default, and returns Style Results JSON shape", async () => {
    const geminiCalls: Array<{ model: string; body: Record<string, unknown> }> = [];
    const catalogQueries: Array<{ faceShape: string; hairType: string; length?: string }> = [];

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async (input, init) => {
        geminiCalls.push({
          model: extractModelFromUrl(input),
          body: JSON.parse(String(init?.body ?? "{}")),
        });
        return makeGeminiSuccessResponse({
          recommendations: [
            {
              hairstyleId: "textured-crop",
              matchScore: 95,
              whyItFits: "Frames a square jawline cleanly while showcasing straight thick hair.",
              barberNotes: "Mid skin taper (#0.5 to #2), 1.5 inches point-cut on top.",
            },
            {
              hairstyleId: "ivy-league",
              matchScore: 90,
              whyItFits: "Sharp tapered sides balance a high forehead with minimal styling.",
              barberNotes: "#1.5 taper on sides, scissor-cut 1.25 inches on top for a neat side sweep.",
            },
          ],
        });
      },
    });

    const parsed = parseAnalyzeRequest({
      profileOverride: {
        face_shape: "square",
        hair_type: "straight",
        hair_density: "thick",
        forehead: "high",
      },
      preferences: {
        preferredLength: "short",
        maintenance: "low",
      },
    });

    const result = await executeAnalyzePipeline(parsed, {
      geminiClient: client,
      queryCandidates: async (faceShape, effectiveHairType, preferences) => {
        catalogQueries.push({
          faceShape,
          hairType: effectiveHairType,
          length: preferences.preferredLength,
        });
        return SAMPLE_CANDIDATES;
      },
    });

    // Stage 1 vision extraction MUST be completely skipped: only 1 Gemini call (ranking)
    assert.equal(geminiCalls.length, 1);
    assert.equal(geminiCalls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(PRIMARY_GEMINI_MODEL, "gemini-3.5-flash-lite");
    assert.deepEqual(
      (geminiCalls[0].body.generationConfig as Record<string, unknown>).thinkingConfig,
      { thinkingLevel: "LOW" },
    );

    // Verify Postgres catalog query received the overridden profile traits
    assert.deepEqual(catalogQueries, [
      { faceShape: "square", hairType: "straight", length: "short" },
    ]);

    // Verify identical Style Results JSON shape
    assert.deepEqual(result.analysis, {
      faceShape: "square",
      hairType: "straight",
      hairDensity: "thick",
      foreheadHeight: "high",
      confidence: 1,
    });
    assert.equal(result.recommendations.length, 3);
    assert.deepEqual(
      result.recommendations.map((r) => r.id),
      ["textured-crop", "ivy-league", "side-part-taper"],
    );
    assert.equal(result.recommendations[0].matchScore, 95);
    assert.equal(result.recommendations[0].name, "Textured French Crop");
    assert.equal(result.recommendations[0].local_alias, "French Crop / Textured Bangs");
    assert.equal(
      result.recommendations[0].barber_script_tl,
      "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    );
    assert.equal(result.recommendations[0].stylingTips, SAMPLE_CANDIDATES[0].styling_tips);
    assert.equal(result.recommendations[0].image_url, SAMPLE_CANDIDATES[0].image_url);
    assert.equal(result.recommendations[1].local_alias, "");
    assert.equal(result.recommendations[1].barber_script_tl, "");
    assert.equal(result.recommendations[1].image_url, null);
    assert.equal(result.recommendations[2].local_alias, "Hati sa Gilid");
    assert.equal(result.recommendations[2].barber_script_tl, "");
    assert.equal(result.recommendations[2].image_url, null);
    assert.match(result.recommendations[0].barberNotes, /Mid skin taper/);
  });

  it("honors GEMINI_RANK_MODEL override in profileOverride mode", async () => {
    const calledModels: string[] = [];

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async (input) => {
        calledModels.push(extractModelFromUrl(input));
        return makeGeminiSuccessResponse({
          recommendations: [
            {
              hairstyleId: "ivy-league",
              matchScore: 92,
              whyItFits: "Clean proportions.",
              barberNotes: "Ask for a #2 taper.",
            },
          ],
        });
      },
    });

    const parsed = parseAnalyzeRequest({
      profileOverride: {
        face_shape: "oval",
        hair_type: "straight",
        hair_density: "medium",
        forehead: "average",
      },
    });

    await executeAnalyzePipeline(parsed, {
      geminiClient: client,
      rankModelOverride: "gemini-2.5-flash-lite",
      queryCandidates: async () => SAMPLE_CANDIDATES,
    });

    assert.deepEqual(calledModels, ["gemini-2.5-flash-lite"]);
  });

  it("runs both Stage 1 (vision with MEDIA_RESOLUTION_HIGH) and Stage 2 on primary model gemini-3.5-flash-lite", async () => {
    const calls: Array<{ model: string; body: Record<string, unknown> }> = [];

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async (input, init) => {
        const callIndex = calls.length;
        calls.push({
          model: extractModelFromUrl(input),
          body: JSON.parse(String(init?.body ?? "{}")),
        });

        if (callIndex === 0) {
          return makeGeminiSuccessResponse({
            faceDetected: true,
            faceShape: "oval",
            hairType: "straight",
            hairDensity: "medium",
            foreheadHeight: "average",
            confidence: 0.91,
          });
        }
        return makeGeminiSuccessResponse({
          recommendations: [
            {
              hairstyleId: "textured-crop",
              matchScore: 94,
              whyItFits: "Balances oval proportions.",
              barberNotes: "#1.5 taper fade with textured top.",
            },
          ],
        });
      },
    });

    const parsed = parseAnalyzeRequest({
      imageBase64: VALID_JPEG_BASE64,
      mimeType: "image/jpeg",
    });

    const result = await executeAnalyzePipeline(parsed, {
      geminiClient: client,
      queryCandidates: async () => SAMPLE_CANDIDATES,
    });

    assert.equal(calls.length, 2);
    assert.equal(calls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(
      (calls[0].body.generationConfig as Record<string, unknown>).mediaResolution,
      "MEDIA_RESOLUTION_HIGH",
    );
    assert.equal(calls[1].model, PRIMARY_GEMINI_MODEL);
    assert.equal(result.analysis.faceShape, "oval");
    assert.equal(result.analysis.confidence, 0.91);
    assert.equal(result.recommendations[0].id, "textured-crop");
    assert.equal(result.recommendations[0].local_alias, "French Crop / Textured Bangs");
    assert.equal(
      result.recommendations[0].barber_script_tl,
      "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    );
    assert.equal(result.recommendations[0].image_url, SAMPLE_CANDIDATES[0].image_url);
    assert.equal(result.recommendations[1].local_alias, "");
    assert.equal(result.recommendations[1].barber_script_tl, "");
    assert.equal(result.recommendations[1].image_url, null);
    assert.equal(result.recommendations[2].local_alias, "Hati sa Gilid");
    assert.equal(result.recommendations[2].barber_script_tl, "");
    assert.equal(result.recommendations[2].image_url, null);
  });
});

describe("zero-503 deterministic fallback for rank_recommendations", () => {
  const RANKING_POOL: HairstyleRow[] = [
    {
      id: "long-curly-mismatch",
      name: "Long Curly Shag",
      local_alias: "Mahabang Kulot",
      barber_script_tl: "Boss, layered long curly shag.",
      face_shapes: ["round"],
      hair_types: ["curly"],
      length: "long",
      maintenance: "high",
      description: "Layered long curls with volume.",
      styling_tips: "Use curl cream and diffuse.",
      image_url: "https://example.supabase.co/blueprints/long-curly-shag.png",
    },
    {
      id: "face-only-match",
      name: "Medium Quiff",
      local_alias: "Quiff",
      barber_script_tl: "Boss, medium quiff na may taper.",
      face_shapes: ["square"],
      hair_types: ["curly"],
      length: "medium",
      maintenance: "high",
      description: "Textured medium top lifted at the front.",
      styling_tips: "Blow-dry upward with volumizing mousse.",
      image_url: "https://example.supabase.co/blueprints/medium-quiff.png",
    },
    {
      id: "face-hair-length-match",
      name: "Classic Crew Cut",
      local_alias: "Semi-Kalbo / Crew",
      barber_script_tl: "Boss, crew cut, #1 sa gilid, maikli sa taas.",
      face_shapes: ["square", "oval"],
      hair_types: ["wavy", "straight"],
      length: "short",
      maintenance: "medium",
      description: "Tight tapered sides with a slightly longer top.",
      styling_tips: "Towel dry and finger comb forward.",
      image_url: "https://example.supabase.co/blueprints/crew-cut.png",
    },
    {
      id: "exact-all-four-match",
      name: "Textured French Crop",
      local_alias: "French Crop / Textured Bangs",
      barber_script_tl: "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
      face_shapes: ["square", "oval"],
      hair_types: ["wavy", "straight"],
      length: "short",
      maintenance: "low",
      description: "Point-cut top with forward textured fringe and clean tapered sides.",
      styling_tips: "Work a pea-sized amount of matte clay into towel-dried hair.",
      image_url: "https://example.supabase.co/blueprints/textured-crop.png",
    },
  ];

  it("deterministically scores and ranks top 3 candidates weighting face_shapes, hair_types, length, and maintenance", () => {
    const ranked = rankCandidatesDeterministically(
      {
        faceShape: "square",
        hairType: "wavy",
        hairDensity: "thick",
        foreheadHeight: "average",
        confidence: 0.9,
      },
      "wavy",
      { preferredLength: "short", maintenance: "low" },
      RANKING_POOL,
    );

    assert.equal(ranked.length, 3);
    assert.deepEqual(
      ranked.map((r) => r.id),
      ["exact-all-four-match", "face-hair-length-match", "face-only-match"],
    );
    assert.ok(ranked[0].matchScore > ranked[1].matchScore);
    assert.ok(ranked[1].matchScore > ranked[2].matchScore);

    // Verify intact catalog hydration and concise templated copy
    assert.equal(ranked[0].local_alias, "French Crop / Textured Bangs");
    assert.equal(
      ranked[0].barber_script_tl,
      "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    );
    assert.equal(
      ranked[0].image_url,
      "https://example.supabase.co/blueprints/textured-crop.png",
    );
    assert.match(ranked[0].whyItFits, /square/i);
    assert.match(ranked[0].whyItFits, /wavy/i);
    assert.match(ranked[0].whyItFits, /short/i);
    assert.match(ranked[0].whyItFits, /low/i);
    assert.ok(ranked[0].whyItFits.length <= MAX_WHY_IT_FITS_CHARS);
    assert.ok(ranked[0].barberNotes.length <= MAX_BARBER_NOTES_CHARS);
  });

  it("returns 200 payload with deterministic ranking when all 3 Gemini models return 503 during rank_recommendations", async () => {
    const visionModelsCalled: string[] = [];
    const rankModelsCalled: string[] = [];
    const delays: number[] = [];
    const warnings: string[] = [];

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: {
        warn: (msg) => warnings.push(msg),
        error: () => {},
      },
      random: () => 0.5,
      sleep: async (ms) => {
        delays.push(ms);
      },
      fetchImpl: async (input, init) => {
        const model = extractModelFromUrl(input);
        const body = JSON.parse(String(init?.body ?? "{}")) as Record<string, unknown>;
        const genConfig = body.generationConfig as Record<string, unknown>;
        const isVisionStage = genConfig?.mediaResolution === "MEDIA_RESOLUTION_HIGH";

        if (isVisionStage) {
          visionModelsCalled.push(model);
          // Vision recovers via fallback to gemini-3.8-flash after primary 503 retries
          if (model === PRIMARY_GEMINI_MODEL) {
            return makeGeminiErrorResponse(503, "UNAVAILABLE", "Vision primary busy.");
          }
          return makeGeminiSuccessResponse({
            faceDetected: true,
            faceShape: "square",
            hairType: "wavy",
            hairDensity: "thick",
            foreheadHeight: "average",
            confidence: 0.89,
          });
        }

        // All 3 models return 503 during rank_recommendations
        rankModelsCalled.push(model);
        return makeGeminiErrorResponse(503, "UNAVAILABLE", `Rank overloaded on ${model}`);
      },
    });

    const parsed = parseAnalyzeRequest({
      imageBase64: VALID_JPEG_BASE64,
      mimeType: "image/jpeg",
      preferences: {
        preferredLength: "short",
        maintenance: "low",
      },
    });

    const result = await executeAnalyzePipeline(parsed, {
      geminiClient: client,
      queryCandidates: async () => RANKING_POOL,
      logger: {
        warn: (msg) => warnings.push(msg),
        error: () => {},
      },
    });

    // Vision fell back from primary (3x) to gemini-3.8-flash (1x)
    assert.deepEqual(visionModelsCalled, [
      PRIMARY_GEMINI_MODEL,
      PRIMARY_GEMINI_MODEL,
      PRIMARY_GEMINI_MODEL,
      FALLBACK_GEMINI_MODEL,
    ]);

    // Ranking tried all 3 models with 2 retries each (9 calls total) before falling back deterministically
    assert.deepEqual(rankModelsCalled, [
      PRIMARY_GEMINI_MODEL,
      PRIMARY_GEMINI_MODEL,
      PRIMARY_GEMINI_MODEL,
      FALLBACK_GEMINI_MODEL,
      FALLBACK_GEMINI_MODEL,
      FALLBACK_GEMINI_MODEL,
      TERTIARY_GEMINI_MODEL,
      TERTIARY_GEMINI_MODEL,
      TERTIARY_GEMINI_MODEL,
    ]);

    // Backoff schedule: 2 sleeps on vision primary + 6 sleeps across all 3 rank models
    assert.deepEqual(delays, [1_000, 2_500, 1_000, 2_500, 1_000, 2_500, 1_000, 2_500]);

    // Returned intact 200 payload instead of throwing 503
    assert.deepEqual(result.analysis, {
      faceShape: "square",
      hairType: "wavy",
      hairDensity: "thick",
      foreheadHeight: "average",
      confidence: 0.89,
    });
    assert.equal(result.recommendations.length, 3);
    assert.deepEqual(
      result.recommendations.map((r) => r.id),
      ["exact-all-four-match", "face-hair-length-match", "face-only-match"],
    );
    assert.equal(result.recommendations[0].local_alias, "French Crop / Textured Bangs");
    assert.equal(
      result.recommendations[0].barber_script_tl,
      "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    );
    assert.equal(
      result.recommendations[0].image_url,
      "https://example.supabase.co/blueprints/textured-crop.png",
    );
    assert.ok(
      warnings.some((w) => w.includes("Deterministic ranking fallback triggered")),
    );
  });

  it("returns 200 payload with deterministic ranking when all 3 Gemini models return 429 in profileOverride mode", async () => {
    const calledModels: string[] = [];

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async (input) => {
        calledModels.push(extractModelFromUrl(input));
        return makeGeminiErrorResponse(429, "RESOURCE_EXHAUSTED", "Rate limit exceeded.");
      },
    });

    const parsed = parseAnalyzeRequest({
      profileOverride: {
        face_shape: "square",
        hair_type: "wavy",
        hair_density: "thick",
        forehead: "average",
      },
      preferences: {
        preferredLength: "short",
        maintenance: "low",
      },
    });

    const result = await executeAnalyzePipeline(parsed, {
      geminiClient: client,
      queryCandidates: async () => RANKING_POOL,
      logger: SILENT_LOGGER,
    });

    assert.equal(calledModels.length, 9);
    assert.equal(result.analysis.confidence, 1);
    assert.deepEqual(
      result.recommendations.map((r) => r.id),
      ["exact-all-four-match", "face-hair-length-match", "face-only-match"],
    );
    assert.equal(result.recommendations[0].local_alias, "French Crop / Textured Bangs");
    assert.equal(
      result.recommendations[0].barber_script_tl,
      "Boss, textured French crop: mid taper sa gilid, point-cut sa taas.",
    );
    assert.equal(
      result.recommendations[0].image_url,
      "https://example.supabase.co/blueprints/textured-crop.png",
    );
  });

  it("still throws non-transient 401 auth errors during rank_recommendations instead of masking them", async () => {
    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      logger: SILENT_LOGGER,
      sleep: NOOP_SLEEP,
      fetchImpl: async () =>
        makeGeminiErrorResponse(401, "UNAUTHENTICATED", "Invalid credentials."),
    });

    const parsed = parseAnalyzeRequest({
      profileOverride: {
        face_shape: "oval",
        hair_type: "straight",
        hair_density: "medium",
        forehead: "average",
      },
    });

    await assert.rejects(
      () =>
        executeAnalyzePipeline(parsed, {
          geminiClient: client,
          queryCandidates: async () => SAMPLE_CANDIDATES,
          logger: SILENT_LOGGER,
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 401);
        assert.equal(err.code, "UPSTREAM_AUTH_ERROR");
        return true;
      },
    );
  });
});

describe("soft preference filter cascade (collectCatalogCandidates)", () => {
  it("stops on the first filtered tier when at least 3 hairstyles match preferences", async () => {
    const queriedTiers: CandidateTierFilter[] = [];
    const matchingRows: HairstyleRow[] = [
      SAMPLE_CANDIDATES[0],
      SAMPLE_CANDIDATES[1],
      {
        ...SAMPLE_CANDIDATES[2],
        id: "crew-cut",
        name: "Classic Crew Cut",
        length: "short",
        maintenance: "low",
      },
    ];

    const result = await collectCatalogCandidates(
      "oval",
      "straight",
      { preferredLength: "short", maintenance: "low" },
      async (tier) => {
        queriedTiers.push(tier);
        return matchingRows;
      },
    );

    assert.equal(queriedTiers.length, 1);
    assert.deepEqual(queriedTiers[0], {
      faceShape: "oval",
      hairType: "straight",
      length: "short",
      maintenance: "low",
    });
    assert.equal(result.length, 3);
  });

  it("falls back safely to relaxed and unfiltered tiers when fewer than 3 hairstyles match", async () => {
    const queriedTiers: CandidateTierFilter[] = [];
    const catalog: HairstyleRow[] = [
      {
        ...SAMPLE_CANDIDATES[0],
        id: "long-low-match",
        length: "long",
        maintenance: "low",
        face_shapes: ["oval"],
        hair_types: ["wavy"],
      },
      {
        ...SAMPLE_CANDIDATES[1],
        id: "short-low-fallback",
        length: "short",
        maintenance: "low",
        face_shapes: ["oval"],
        hair_types: ["wavy"],
      },
      {
        ...SAMPLE_CANDIDATES[2],
        id: "medium-high-unfiltered",
        length: "medium",
        maintenance: "high",
        face_shapes: ["oval"],
        hair_types: ["wavy"],
      },
    ];

    const result = await collectCatalogCandidates(
      "oval",
      "wavy",
      { preferredLength: "long", maintenance: "low" },
      async (tier) => {
        queriedTiers.push(tier);
        return catalog.filter((row) => {
          if (tier.faceShape && !row.face_shapes.includes(tier.faceShape)) return false;
          if (tier.hairType && !row.hair_types.includes(tier.hairType)) return false;
          if (tier.length && row.length !== tier.length) return false;
          if (tier.maintenance && row.maintenance !== tier.maintenance) return false;
          return true;
        });
      },
    );

    assert.equal(result.length, 3);
    assert.equal(result[0].id, "long-low-match");
    assert.deepEqual(
      result.map((r) => r.id),
      ["long-low-match", "short-low-fallback", "medium-high-unfiltered"],
    );
    // Must reach the unfiltered (faceShape + hairType) tier after preference tiers return < 3 total
    assert.ok(
      queriedTiers.some(
        (t) =>
          t.faceShape === "oval" &&
          t.hairType === "wavy" &&
          t.length === undefined &&
          t.maintenance === undefined,
      ),
    );
  });

  it("omits preference tiers when neither preferredLength nor maintenance is set", () => {
    const tiers = buildCandidateTiers("square", "curly", {});
    assert.deepEqual(tiers, [
      { faceShape: "square", hairType: "curly" },
      { faceShape: "square" },
      {},
    ]);
  });
});
