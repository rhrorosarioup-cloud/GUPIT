import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  computeBackoffDelayMs,
  createGeminiClient,
  DEFAULT_GEMINI_MAX_RETRIES,
  DEFAULT_GEMINI_RETRY_DELAYS_MS,
  DEFAULT_GEMINI_TIMEOUT_MS,
  FALLBACK_GEMINI_MODEL,
  GeminiApiError,
  PRIMARY_GEMINI_MODEL,
  TERTIARY_GEMINI_MODEL,
  type GeminiLogger,
} from "./geminiClient.ts";

const TEST_API_KEY = "AIzaSyTEST_SECRET_KEY_DO_NOT_LOG";

const SAMPLE_PAYLOAD: Record<string, unknown> = {
  systemInstruction: {
    parts: [{ text: "Return structured JSON." }],
  },
  contents: [
    {
      role: "user",
      parts: [{ text: "Analyze traits." }],
    },
  ],
  generationConfig: {
    responseMimeType: "application/json",
    thinkingConfig: { thinkingLevel: "MINIMAL" },
    maxOutputTokens: 1024,
  },
};

function makeSuccessResponse(
  jsonData: unknown,
  extraParts: Array<Record<string, unknown>> = [],
): Response {
  return new Response(
    JSON.stringify({
      candidates: [
        {
          finishReason: "STOP",
          content: {
            parts: [...extraParts, { text: JSON.stringify(jsonData) }],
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

function makeErrorResponse(status: number, apiStatus: string, message: string): Response {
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

function createSpyLogger(): { logger: GeminiLogger; warnings: string[]; errors: string[] } {
  const warnings: string[] = [];
  const errors: string[] = [];
  return {
    warnings,
    errors,
    logger: {
      warn: (msg: string) => warnings.push(msg),
      error: (msg: string) => errors.push(msg),
    },
  };
}

function extractModelFromUrl(url: string | URL | Request): string {
  const raw = typeof url === "string" ? url : url instanceof URL ? url.toString() : url.url;
  const match = /\/models\/([^:]+):generateContent$/.exec(raw);
  return match ? decodeURIComponent(match[1]) : raw;
}

describe("createGeminiClient 3-model chain and retry strategy", () => {
  it("exports expected default 3-model chain, 15s timeout, and bounded retry config", () => {
    assert.equal(PRIMARY_GEMINI_MODEL, "gemini-3.5-flash-lite");
    assert.equal(FALLBACK_GEMINI_MODEL, "gemini-3.8-flash");
    assert.equal(TERTIARY_GEMINI_MODEL, "gemini-helium");
    assert.equal(DEFAULT_GEMINI_TIMEOUT_MS, 15_000);
    assert.equal(DEFAULT_GEMINI_MAX_RETRIES, 2);
    assert.deepEqual([...DEFAULT_GEMINI_RETRY_DELAYS_MS], [1_000, 2_500]);

    // Verify bounded jitter around ~1s (800-1200ms) and ~2.5s (2000-3000ms)
    assert.equal(computeBackoffDelayMs(0, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 0), 800);
    assert.equal(computeBackoffDelayMs(0, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 0.5), 1_000);
    assert.equal(computeBackoffDelayMs(0, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 1), 1_200);
    assert.equal(computeBackoffDelayMs(1, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 0), 2_000);
    assert.equal(computeBackoffDelayMs(1, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 0.5), 2_500);
    assert.equal(computeBackoffDelayMs(1, DEFAULT_GEMINI_RETRY_DELAYS_MS, () => 1), 3_000);
  });

  it("succeeds on primary model (gemini-3.5-flash-lite) without fallback and ignores thought parts", async () => {
    const calls: Array<{ model: string; body: string; apiKey: string | null }> = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const headers = new Headers(init?.headers);
      calls.push({
        model: extractModelFromUrl(input),
        body: String(init?.body ?? ""),
        apiKey: headers.get("x-goog-api-key"),
      });
      return makeSuccessResponse(
        { faceDetected: true, faceShape: "oval" },
        [{ thought: true, text: "internal reasoning should be ignored" }],
      );
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      sleep: async () => {},
    });

    const result = await client.generateJsonWithMeta<{ faceDetected: boolean; faceShape: string }>({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.equal(calls.length, 1);
    assert.equal(calls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(calls[0].apiKey, TEST_API_KEY);
    assert.deepEqual(JSON.parse(calls[0].body), SAMPLE_PAYLOAD);
    assert.equal(result.model, PRIMARY_GEMINI_MODEL);
    assert.equal(result.usedFallback, false);
    assert.deepEqual(result.data, { faceDetected: true, faceShape: "oval" });
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 0);
  });

  it("retries up to 2 times with randomized exponential backoff on 503 before succeeding on the same model", async () => {
    const calls: Array<{ model: string; signalAborted: boolean }> = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      calls.push({
        model: extractModelFromUrl(input),
        signalAborted: Boolean(init?.signal?.aborted),
      });
      if (calls.length <= 2) {
        return makeErrorResponse(503, "UNAVAILABLE", `Transient overload attempt ${calls.length}`);
      }
      return makeSuccessResponse({ recoveredOnRetry: true });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      random: () => 0.5,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    const result = await client.generateJsonWithMeta({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.deepEqual(
      calls.map((c) => c.model),
      [PRIMARY_GEMINI_MODEL, PRIMARY_GEMINI_MODEL, PRIMARY_GEMINI_MODEL],
    );
    assert.deepEqual(
      calls.map((c) => c.signalAborted),
      [false, false, false],
    );
    assert.deepEqual(delays, [1_000, 2_500]);
    assert.equal(result.model, PRIMARY_GEMINI_MODEL);
    assert.equal(result.usedFallback, false);
    assert.deepEqual(result.data, { recoveredOnRetry: true });
    assert.equal(warnings.length, 2);
    assert.match(warnings[0], /httpStatus=503/);
    assert.match(warnings[0], /Transient overload attempt 1/);
    assert.match(warnings[1], /delayMs=2500/);
    assert.equal(errors.length, 0);
  });

  it("retries 429 twice then falls back to gemini-3.8-flash with identical payload and logs status + error snippet", async () => {
    const calls: Array<{ model: string; body: string }> = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const model = extractModelFromUrl(input);
      calls.push({ model, body: String(init?.body ?? "") });
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(429, "RESOURCE_EXHAUSTED", "Quota exceeded for flash-lite.");
      }
      return makeSuccessResponse({ recommendations: [{ hairstyleId: "textured-crop" }] });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      random: () => 0.5,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    const result = await client.generateJsonWithMeta({
      stage: "rank_recommendations",
      payload: SAMPLE_PAYLOAD,
    });

    assert.deepEqual(
      calls.map((c) => c.model),
      [
        PRIMARY_GEMINI_MODEL,
        PRIMARY_GEMINI_MODEL,
        PRIMARY_GEMINI_MODEL,
        FALLBACK_GEMINI_MODEL,
      ],
    );
    assert.deepEqual(delays, [1_000, 2_500]);
    assert.equal(calls[3].body, calls[0].body);
    assert.equal(result.model, FALLBACK_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { recommendations: [{ hairstyleId: "textured-crop" }] });
    assert.equal(warnings.length, 3);
    const fallbackLog = warnings[2];
    assert.match(fallbackLog, /Gemini fallback triggered/);
    assert.match(fallbackLog, /httpStatus=429/);
    assert.match(fallbackLog, /RESOURCE_EXHAUSTED/);
    assert.match(fallbackLog, /fromModel=gemini-3\.5-flash-lite/);
    assert.match(fallbackLog, /toModel=gemini-3\.8-flash/);
    assert.ok(!fallbackLog.includes(TEST_API_KEY));
    assert.equal(errors.length, 0);
  });

  it("traverses full 3-model fallback chain (gemini-3.5-flash-lite -> gemini-3.8-flash -> gemini-helium) on persistent 503/429", async () => {
    const calls: Array<{ model: string; body: string }> = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const model = extractModelFromUrl(input);
      calls.push({ model, body: String(init?.body ?? "") });
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(503, "UNAVAILABLE", "Primary overloaded.");
      }
      if (model === FALLBACK_GEMINI_MODEL) {
        return makeErrorResponse(429, "RESOURCE_EXHAUSTED", "Secondary rate limited.");
      }
      return makeSuccessResponse({ ok: true, servedBy: model });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      random: () => 0.25,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    const result = await client.generateJsonWithMeta({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.deepEqual(
      calls.map((c) => c.model),
      [
        PRIMARY_GEMINI_MODEL,
        PRIMARY_GEMINI_MODEL,
        PRIMARY_GEMINI_MODEL,
        FALLBACK_GEMINI_MODEL,
        FALLBACK_GEMINI_MODEL,
        FALLBACK_GEMINI_MODEL,
        TERTIARY_GEMINI_MODEL,
      ],
    );
    // 0.8 + 0.25 * 0.4 = 0.9x => 900ms, 2250ms per exhausted model
    assert.deepEqual(delays, [900, 2_250, 900, 2_250]);
    assert.equal(calls[6].body, calls[0].body);
    assert.equal(result.model, TERTIARY_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { ok: true, servedBy: TERTIARY_GEMINI_MODEL });

    const fallbackLogs = warnings.filter((w) => w.includes("Gemini fallback triggered"));
    assert.equal(fallbackLogs.length, 2);
    assert.match(fallbackLogs[0], /fromModel=gemini-3\.5-flash-lite toModel=gemini-3\.8-flash httpStatus=503/);
    assert.match(fallbackLogs[0], /Primary overloaded/);
    assert.match(fallbackLogs[1], /fromModel=gemini-3\.8-flash toModel=gemini-helium httpStatus=429/);
    assert.match(fallbackLogs[1], /Secondary rate limited/);
    assert.equal(errors.length, 0);
  });

  it("falls back immediately to gemini-3.8-flash on per-attempt AbortController timeout and logs warning", async () => {
    const calls: Array<{ model: string; body: string }> = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const model = extractModelFromUrl(input);
      calls.push({ model, body: String(init?.body ?? "") });
      if (model === PRIMARY_GEMINI_MODEL) {
        return await new Promise<Response>((_resolve, reject) => {
          const signal = init?.signal;
          if (signal?.aborted) {
            reject(signal.reason ?? new DOMException("Timed out", "TimeoutError"));
            return;
          }
          signal?.addEventListener("abort", () => {
            reject(signal.reason ?? new DOMException("Timed out", "TimeoutError"));
          });
        });
      }
      return makeSuccessResponse({ recovered: true });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      timeoutMs: 25,
      fetchImpl,
      logger,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    const result = await client.generateJsonWithMeta({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.deepEqual(
      calls.map((c) => c.model),
      [PRIMARY_GEMINI_MODEL, FALLBACK_GEMINI_MODEL],
    );
    assert.deepEqual(delays, []);
    assert.equal(calls[1].body, calls[0].body);
    assert.equal(result.model, FALLBACK_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { recovered: true });
    assert.equal(warnings.length, 1);
    assert.match(warnings[0], /timeout/i);
    assert.equal(errors.length, 0);
  });

  it("does NOT retry or fall back on 400 bad request and surfaces error directly", async () => {
    const calls: string[] = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      calls.push(extractModelFromUrl(input));
      return makeErrorResponse(400, "INVALID_ARGUMENT", "Unable to process input image.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    await assert.rejects(
      () =>
        client.generateJson({
          stage: "vision_extract",
          payload: SAMPLE_PAYLOAD,
          badRequestError: {
            code: "INVALID_IMAGE",
            message: "The uploaded image could not be processed.",
          },
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 400);
        assert.equal(err.upstreamStatus, 400);
        assert.equal(err.code, "INVALID_IMAGE");
        assert.equal(err.transient, false);
        assert.equal(err.retryable, false);
        return true;
      },
    );

    assert.deepEqual(calls, [PRIMARY_GEMINI_MODEL]);
    assert.deepEqual(delays, []);
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /400/);
    assert.ok(!errors[0].includes(TEST_API_KEY));
  });

  it("does NOT retry or fall back on 400 invalid API key and surfaces auth error directly", async () => {
    const calls: string[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      calls.push(extractModelFromUrl(input));
      return makeErrorResponse(400, "INVALID_ARGUMENT", "API key not valid. Please pass a valid API key.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      sleep: async () => {},
    });

    await assert.rejects(
      () =>
        client.generateJson({
          stage: "vision_extract",
          payload: SAMPLE_PAYLOAD,
          badRequestError: {
            code: "INVALID_IMAGE",
            message: "The uploaded image could not be processed.",
          },
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 400);
        assert.equal(err.code, "UPSTREAM_AUTH_ERROR");
        assert.equal(err.transient, false);
        return true;
      },
    );

    assert.deepEqual(calls, [PRIMARY_GEMINI_MODEL]);
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 1);
    assert.ok(!errors[0].includes(TEST_API_KEY));
  });

  it("does NOT retry or fall back on 401 auth failure and surfaces error directly", async () => {
    const calls: string[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      calls.push(extractModelFromUrl(input));
      return makeErrorResponse(401, "UNAUTHENTICATED", "Request had invalid authentication credentials.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      sleep: async () => {},
    });

    await assert.rejects(
      () =>
        client.generateJson({
          stage: "rank_recommendations",
          payload: SAMPLE_PAYLOAD,
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 401);
        assert.equal(err.upstreamStatus, 401);
        assert.equal(err.code, "UPSTREAM_AUTH_ERROR");
        assert.equal(err.transient, false);
        assert.equal(err.retryable, false);
        return true;
      },
    );

    assert.deepEqual(calls, [PRIMARY_GEMINI_MODEL]);
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /401/);
  });

  it("does NOT retry or fall back on 403 permission denied and surfaces auth error directly", async () => {
    const calls: string[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      calls.push(extractModelFromUrl(input));
      return makeErrorResponse(403, "PERMISSION_DENIED", "API key does not have access to this model.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      sleep: async () => {},
    });

    await assert.rejects(
      () =>
        client.generateJson({
          stage: "vision_extract",
          payload: SAMPLE_PAYLOAD,
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 403);
        assert.equal(err.upstreamStatus, 403);
        assert.equal(err.code, "UPSTREAM_AUTH_ERROR");
        assert.equal(err.transient, false);
        assert.equal(err.retryable, false);
        return true;
      },
    );

    assert.deepEqual(calls, [PRIMARY_GEMINI_MODEL]);
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /403/);
  });

  it("surfaces error and retains primaryError when all 3 models fail with 503/429", async () => {
    const calls: string[] = [];
    const delays: number[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      const model = extractModelFromUrl(input);
      calls.push(model);
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(429, "RESOURCE_EXHAUSTED", "Primary quota exceeded.");
      }
      if (model === FALLBACK_GEMINI_MODEL) {
        return makeErrorResponse(503, "UNAVAILABLE", "Secondary model overloaded.");
      }
      return makeErrorResponse(503, "UNAVAILABLE", "Tertiary model unavailable.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
      random: () => 0.5,
      sleep: async (ms) => {
        delays.push(ms);
      },
    });

    await assert.rejects(
      () =>
        client.generateJson({
          stage: "rank_recommendations",
          payload: SAMPLE_PAYLOAD,
        }),
      (err: unknown) => {
        assert.ok(err instanceof GeminiApiError);
        assert.equal(err.status, 503);
        assert.equal(err.upstreamStatus, 503);
        assert.equal(err.model, TERTIARY_GEMINI_MODEL);
        assert.equal(err.retryable, true);
        assert.ok(err.primaryError instanceof GeminiApiError);
        assert.equal(err.primaryError.model, PRIMARY_GEMINI_MODEL);
        assert.equal(err.primaryError.upstreamStatus, 429);
        return true;
      },
    );

    assert.deepEqual(calls, [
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
    assert.deepEqual(delays, [1_000, 2_500, 1_000, 2_500, 1_000, 2_500]);
    // 2 retries * 3 models + 2 model fallbacks = 8 warnings
    assert.equal(warnings.length, 8);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /primaryModel=gemini-3\.5-flash-lite/);
    assert.match(errors[0], /finalModel=gemini-helium/);
    assert.match(errors[0], /gemini-3\.8-flash/);
    assert.ok(!errors[0].includes(TEST_API_KEY));
  });
});
