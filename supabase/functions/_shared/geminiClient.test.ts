import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  createGeminiClient,
  FALLBACK_GEMINI_MODEL,
  GeminiApiError,
  PRIMARY_GEMINI_MODEL,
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
    thinkingConfig: { thinkingLevel: "minimal" },
    maxOutputTokens: 1024,
  },
};

function makeSuccessResponse(jsonData: unknown, extraParts: Array<Record<string, unknown>> = []): Response {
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

describe("createGeminiClient fallback strategy", () => {
  it("succeeds on primary model (gemini-helium) without fallback and ignores thought parts", async () => {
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

  it("falls back to gemini-3.5-flash-lite on 429 rate limit with identical payload and logs warning", async () => {
    const calls: Array<{ model: string; body: string }> = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const model = extractModelFromUrl(input);
      calls.push({ model, body: String(init?.body ?? "") });
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(429, "RESOURCE_EXHAUSTED", "Quota exceeded for gemini-helium.");
      }
      return makeSuccessResponse({ recommendations: [{ hairstyleId: "textured-crop" }] });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
    });

    const result = await client.generateJsonWithMeta({
      stage: "rank_recommendations",
      payload: SAMPLE_PAYLOAD,
    });

    assert.equal(calls.length, 2);
    assert.equal(calls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(calls[1].model, FALLBACK_GEMINI_MODEL);
    assert.equal(calls[1].body, calls[0].body);
    assert.equal(result.model, FALLBACK_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { recommendations: [{ hairstyleId: "textured-crop" }] });
    assert.equal(warnings.length, 1);
    assert.match(warnings[0], /429/);
    assert.match(warnings[0], /RESOURCE_EXHAUSTED/);
    assert.match(warnings[0], /gemini-helium/);
    assert.match(warnings[0], /gemini-3\.5-flash-lite/);
    assert.ok(!warnings[0].includes(TEST_API_KEY));
    assert.equal(errors.length, 0);
  });

  it("falls back to gemini-3.5-flash-lite on 503 server error and logs warning", async () => {
    const calls: Array<{ model: string; body: string }> = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input, init) => {
      const model = extractModelFromUrl(input);
      calls.push({ model, body: String(init?.body ?? "") });
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(503, "UNAVAILABLE", "Model overloaded.");
      }
      return makeSuccessResponse({ ok: true });
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
    });

    const result = await client.generateJsonWithMeta({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.equal(calls.length, 2);
    assert.equal(calls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(calls[1].model, FALLBACK_GEMINI_MODEL);
    assert.equal(calls[1].body, calls[0].body);
    assert.equal(result.model, FALLBACK_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { ok: true });
    assert.equal(warnings.length, 1);
    assert.match(warnings[0], /503/);
    assert.match(warnings[0], /Model overloaded/);
    assert.equal(errors.length, 0);
  });

  it("falls back to gemini-3.5-flash-lite on request timeout and logs warning", async () => {
    const calls: Array<{ model: string; body: string }> = [];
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
    });

    const result = await client.generateJsonWithMeta({
      stage: "vision_extract",
      payload: SAMPLE_PAYLOAD,
    });

    assert.equal(calls.length, 2);
    assert.equal(calls[0].model, PRIMARY_GEMINI_MODEL);
    assert.equal(calls[1].model, FALLBACK_GEMINI_MODEL);
    assert.equal(calls[1].body, calls[0].body);
    assert.equal(result.model, FALLBACK_GEMINI_MODEL);
    assert.equal(result.usedFallback, true);
    assert.deepEqual(result.data, { recovered: true });
    assert.equal(warnings.length, 1);
    assert.match(warnings[0], /timeout/i);
    assert.equal(errors.length, 0);
  });

  it("does NOT fall back on 400 bad request and surfaces error directly", async () => {
    const calls: string[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      calls.push(extractModelFromUrl(input));
      return makeErrorResponse(400, "INVALID_ARGUMENT", "Unable to process input image.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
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
    assert.equal(warnings.length, 0);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /400/);
    assert.ok(!errors[0].includes(TEST_API_KEY));
  });

  it("does NOT fall back on 400 invalid API key and surfaces auth error directly", async () => {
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

  it("does NOT fall back on 401 auth failure and surfaces error directly", async () => {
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

  it("does NOT fall back on 403 permission denied and surfaces auth error directly", async () => {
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

  it("surfaces error and retains primaryError when both primary and fallback models fail", async () => {
    const calls: string[] = [];
    const { logger, warnings, errors } = createSpyLogger();

    const fetchImpl: typeof fetch = async (input) => {
      const model = extractModelFromUrl(input);
      calls.push(model);
      if (model === PRIMARY_GEMINI_MODEL) {
        return makeErrorResponse(429, "RESOURCE_EXHAUSTED", "Primary quota exceeded.");
      }
      return makeErrorResponse(503, "UNAVAILABLE", "Fallback temporarily unavailable.");
    };

    const client = createGeminiClient({
      apiKey: TEST_API_KEY,
      fetchImpl,
      logger,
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
        assert.equal(err.model, FALLBACK_GEMINI_MODEL);
        assert.equal(err.retryable, true);
        assert.ok(err.primaryError instanceof GeminiApiError);
        assert.equal(err.primaryError.model, PRIMARY_GEMINI_MODEL);
        assert.equal(err.primaryError.upstreamStatus, 429);
        return true;
      },
    );

    assert.deepEqual(calls, [PRIMARY_GEMINI_MODEL, FALLBACK_GEMINI_MODEL]);
    assert.equal(warnings.length, 1);
    assert.equal(errors.length, 1);
    assert.match(errors[0], /primaryModel=gemini-helium/);
    assert.match(errors[0], /fallbackModel=gemini-3\.5-flash-lite/);
    assert.ok(!errors[0].includes(TEST_API_KEY));
  });
});
