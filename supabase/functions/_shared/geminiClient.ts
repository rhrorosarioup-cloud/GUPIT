export const PRIMARY_GEMINI_MODEL = "gemini-3.5-flash-lite";
export const FALLBACK_GEMINI_MODEL = "gemini-3.8-flash";
export const TERTIARY_GEMINI_MODEL = "gemini-helium";
export const DEFAULT_GEMINI_FALLBACK_MODELS = [
  FALLBACK_GEMINI_MODEL,
  TERTIARY_GEMINI_MODEL,
] as const;
export const DEFAULT_GEMINI_TIMEOUT_MS = 15_000;
export const DEFAULT_GEMINI_MAX_RETRIES = 2;
export const DEFAULT_GEMINI_RETRY_DELAYS_MS = [1_000, 2_500] as const;

const GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models";
const MAX_LOG_ERROR_CHARS = 500;

export interface GeminiLogger {
  warn: (message: string) => void;
  error: (message: string) => void;
}

export interface GeminiBadRequestError {
  code: string;
  message: string;
}

export interface GeminiClientOptions {
  apiKey: string;
  primaryModel?: string;
  fallbackModel?: string;
  fallbackModels?: readonly string[];
  timeoutMs?: number;
  maxRetries?: number;
  retryBaseDelaysMs?: readonly number[];
  fetchImpl?: typeof fetch;
  logger?: GeminiLogger;
  sleep?: (ms: number) => Promise<void>;
  random?: () => number;
}

export interface GenerateJsonRequest {
  stage: string;
  payload: Record<string, unknown>;
  badRequestError?: GeminiBadRequestError;
  primaryModel?: string;
  fallbackModel?: string;
  fallbackModels?: readonly string[];
  timeoutMs?: number;
  maxRetries?: number;
}

export interface GenerateJsonResult<T = unknown> {
  data: T;
  model: string;
  usedFallback: boolean;
}

export interface GeminiApiErrorParams {
  status: number;
  code: string;
  message: string;
  retryable: boolean;
  transient: boolean;
  model: string;
  stage: string;
  reason: string;
  upstreamStatus?: number;
  upstreamMessage?: string;
  primaryError?: GeminiApiError;
}

export class GeminiApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly retryable: boolean;
  readonly transient: boolean;
  readonly model: string;
  readonly stage: string;
  readonly reason: string;
  readonly upstreamStatus?: number;
  readonly upstreamMessage?: string;
  readonly primaryError?: GeminiApiError;

  constructor(params: GeminiApiErrorParams) {
    super(params.message);
    this.name = "GeminiApiError";
    this.status = params.status;
    this.code = params.code;
    this.retryable = params.retryable;
    this.transient = params.transient;
    this.model = params.model;
    this.stage = params.stage;
    this.reason = params.reason;
    this.upstreamStatus = params.upstreamStatus;
    this.upstreamMessage = params.upstreamMessage;
    this.primaryError = params.primaryError;
  }
}

export interface GeminiClient {
  generateJson<T = unknown>(request: GenerateJsonRequest): Promise<T>;
  generateJsonWithMeta<T = unknown>(request: GenerateJsonRequest): Promise<GenerateJsonResult<T>>;
}

function isPlainObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function sanitizeBoundedText(text: string, maxChars: number): string {
  return text
    .replace(/[\u0000-\u001F\u007F]/g, " ")
    .replace(/\p{Cf}/gu, "")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, maxChars);
}

function extractSafeUpstreamError(rawBody: string): {
  summary: string;
  errorStatus: string;
  errorMessage: string;
} {
  const trimmed = rawBody.trim();
  if (!trimmed) {
    return {
      summary: "(empty upstream error body)",
      errorStatus: "",
      errorMessage: "",
    };
  }
  try {
    const parsed = JSON.parse(trimmed) as unknown;
    if (isPlainObject(parsed) && isPlainObject(parsed.error)) {
      const errorStatus = typeof parsed.error.status === "string" ? parsed.error.status : "";
      const errorMessage = typeof parsed.error.message === "string" ? parsed.error.message : "";
      const combined = [errorStatus, errorMessage].filter(Boolean).join(": ");
      if (combined) {
        return {
          summary: sanitizeBoundedText(combined, MAX_LOG_ERROR_CHARS),
          errorStatus,
          errorMessage,
        };
      }
    }
  } catch {
    // Fall through to bounded plain-text snippet.
  }
  const summary = sanitizeBoundedText(trimmed, MAX_LOG_ERROR_CHARS);
  return {
    summary,
    errorStatus: "",
    errorMessage: summary,
  };
}

function summarizeUsageMetadata(usage: unknown): string {
  if (!isPlainObject(usage)) return "none";
  const parts: string[] = [];
  if (typeof usage.promptTokenCount === "number") {
    parts.push(`prompt=${usage.promptTokenCount}`);
  }
  if (typeof usage.thoughtsTokenCount === "number") {
    parts.push(`thoughts=${usage.thoughtsTokenCount}`);
  }
  if (typeof usage.candidatesTokenCount === "number") {
    parts.push(`candidates=${usage.candidatesTokenCount}`);
  }
  if (typeof usage.totalTokenCount === "number") {
    parts.push(`total=${usage.totalTokenCount}`);
  }
  return parts.length > 0 ? parts.join(",") : "none";
}

function isTimeoutError(err: unknown): boolean {
  if (err instanceof DOMException || err instanceof Error) {
    return err.name === "TimeoutError" || err.name === "AbortError";
  }
  return false;
}

function isInvalidApiKeyError(errorStatus: string, errorMessage: string): boolean {
  const combined = `${errorStatus} ${errorMessage}`;
  return /API_KEY_INVALID|API key not valid|invalid api key/i.test(combined);
}

function isQuotaExceededError(errorStatus: string, errorMessage: string): boolean {
  if (errorStatus === "RESOURCE_EXHAUSTED") return true;
  if (isInvalidApiKeyError(errorStatus, errorMessage)) return false;
  if (/PERMISSION_DENIED|UNAUTHENTICATED|unauthorized|forbidden/i.test(`${errorStatus} ${errorMessage}`)) {
    return false;
  }
  return /quota\s*exceeded|rate\s*limit|too many requests|resource_exhausted/i.test(errorMessage);
}

function classifyHttpFailure(
  status: number,
  rawBody: string,
  stage: string,
  model: string,
  badRequestError?: GeminiBadRequestError,
): GeminiApiError {
  const { summary, errorStatus, errorMessage } = extractSafeUpstreamError(rawBody);
  const reason = `HTTP ${status} (${summary})`;

  if (status === 429 || (status === 403 && isQuotaExceededError(errorStatus, errorMessage))) {
    return new GeminiApiError({
      status: 429,
      code: "UPSTREAM_RATE_LIMITED",
      message: "Hair analysis rate limit reached. Please try again shortly.",
      retryable: true,
      transient: true,
      model,
      stage,
      reason,
      upstreamStatus: status,
      upstreamMessage: summary,
    });
  }

  if (status === 408) {
    return new GeminiApiError({
      status: 503,
      code: "UPSTREAM_UNAVAILABLE",
      message: "Hair analysis timed out. Please try again.",
      retryable: true,
      transient: true,
      model,
      stage,
      reason,
      upstreamStatus: status,
      upstreamMessage: summary,
    });
  }

  if (status >= 500 && status <= 599) {
    return new GeminiApiError({
      status: 503,
      code: "UPSTREAM_UNAVAILABLE",
      message: "Hair analysis service returned an upstream error.",
      retryable: true,
      transient: true,
      model,
      stage,
      reason,
      upstreamStatus: status,
      upstreamMessage: summary,
    });
  }

  if (status === 401 || status === 403) {
    return new GeminiApiError({
      status,
      code: "UPSTREAM_AUTH_ERROR",
      message: "Analysis provider authentication failed.",
      retryable: false,
      transient: false,
      model,
      stage,
      reason,
      upstreamStatus: status,
      upstreamMessage: summary,
    });
  }

  if (status === 400) {
    if (isInvalidApiKeyError(errorStatus, errorMessage)) {
      return new GeminiApiError({
        status: 400,
        code: "UPSTREAM_AUTH_ERROR",
        message: "Analysis provider API key is invalid.",
        retryable: false,
        transient: false,
        model,
        stage,
        reason,
        upstreamStatus: status,
        upstreamMessage: summary,
      });
    }
    return new GeminiApiError({
      status: 400,
      code: badRequestError?.code ?? "UPSTREAM_BAD_REQUEST",
      message: badRequestError?.message ?? "Analysis request was rejected by the upstream service.",
      retryable: false,
      transient: false,
      model,
      stage,
      reason,
      upstreamStatus: status,
      upstreamMessage: summary,
    });
  }

  return new GeminiApiError({
    status,
    code: "UPSTREAM_CLIENT_ERROR",
    message: "Analysis request failed due to a client error.",
    retryable: false,
    transient: false,
    model,
    stage,
    reason,
    upstreamStatus: status,
    upstreamMessage: summary,
  });
}

function supportsThinkingLevel(model: string): boolean {
  const lower = model.toLowerCase();
  return lower.startsWith("gemini-3") || lower.includes("helium");
}

function preparePayloadForModel(
  payload: Record<string, unknown>,
  model: string,
): Record<string, unknown> {
  if (supportsThinkingLevel(model)) return payload;
  if (!isPlainObject(payload.generationConfig)) return payload;
  if (!("thinkingConfig" in payload.generationConfig)) return payload;

  const { thinkingConfig: _omitted, ...restGenConfig } = payload.generationConfig;
  return {
    ...payload,
    generationConfig: restGenConfig,
  };
}

export function computeBackoffDelayMs(
  retryIndex: number,
  baseDelaysMs: readonly number[] = DEFAULT_GEMINI_RETRY_DELAYS_MS,
  random: () => number = Math.random,
): number {
  const baseDelay =
    baseDelaysMs[Math.min(retryIndex, baseDelaysMs.length - 1)] ??
    Math.round(1_000 * Math.pow(2.5, retryIndex));
  const boundedRandom = Math.min(1, Math.max(0, random()));
  // Bounded randomized jitter in [0.8x, 1.2x] around each step (~1s -> 800-1200ms, ~2.5s -> 2000-3000ms)
  const jitterFactor = 0.8 + boundedRandom * 0.4;
  return Math.max(0, Math.round(baseDelay * jitterFactor));
}

function shouldRetrySameModel(err: GeminiApiError): boolean {
  return err.upstreamStatus === 503 || err.upstreamStatus === 429 || err.status === 429;
}

function resolveFallbackModels(
  explicitFallbacks: readonly string[] | undefined,
  singleFallback: string | undefined,
  defaultFallbacks: readonly string[],
): string[] {
  if (explicitFallbacks !== undefined) {
    return explicitFallbacks.map((m) => m.trim()).filter(Boolean);
  }
  if (singleFallback !== undefined) {
    const trimmed = singleFallback.trim();
    return trimmed.length > 0 ? [trimmed] : [];
  }
  return [...defaultFallbacks];
}

function buildModelChain(primaryModel: string, fallbackModels: readonly string[]): string[] {
  const seen = new Set<string>();
  const chain: string[] = [];
  for (const candidate of [primaryModel, ...fallbackModels]) {
    const trimmed = candidate.trim();
    if (!trimmed || seen.has(trimmed)) continue;
    seen.add(trimmed);
    chain.push(trimmed);
  }
  return chain;
}

async function invokeModelJson(
  apiKey: string,
  model: string,
  request: GenerateJsonRequest,
  timeoutMs: number,
  fetchImpl: typeof fetch,
): Promise<unknown> {
  const endpoint = `${GEMINI_API_BASE_URL}/${encodeURIComponent(model)}:generateContent`;
  const payloadForModel = preparePayloadForModel(request.payload, model);
  const controller = new AbortController();
  let timedOut = false;
  const timeoutId = setTimeout(() => {
    timedOut = true;
    controller.abort(new DOMException(`Request timed out after ${timeoutMs}ms`, "TimeoutError"));
  }, timeoutMs);

  try {
    let response: Response;
    try {
      response = await fetchImpl(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": apiKey,
        },
        body: JSON.stringify(payloadForModel),
        signal: controller.signal,
      });
    } catch (err) {
      if (timedOut || isTimeoutError(err)) {
        const errName = err instanceof Error ? err.name : "TimeoutError";
        const errMsg = err instanceof Error ? err.message : String(err);
        throw new GeminiApiError({
          status: 503,
          code: "UPSTREAM_UNAVAILABLE",
          message: "Hair analysis timed out. Please try again.",
          retryable: true,
          transient: true,
          model,
          stage: request.stage,
          reason: `timeout (${errName}: ${sanitizeBoundedText(errMsg, MAX_LOG_ERROR_CHARS)})`,
        });
      }

      const errMsg = err instanceof Error ? err.message : String(err);
      throw new GeminiApiError({
        status: 503,
        code: "UPSTREAM_UNAVAILABLE",
        message: "Hair analysis service is temporarily unavailable.",
        retryable: true,
        transient: true,
        model,
        stage: request.stage,
        reason: `network_error (${sanitizeBoundedText(errMsg, MAX_LOG_ERROR_CHARS)})`,
      });
    }

    if (!response.ok) {
      const rawErrorText = await response.text().catch(() => "");
      throw classifyHttpFailure(
        response.status,
        rawErrorText,
        request.stage,
        model,
        request.badRequestError,
      );
    }

    let data: Record<string, unknown>;
    try {
      data = (await response.json()) as Record<string, unknown>;
    } catch (err) {
      if (timedOut || isTimeoutError(err)) {
        const errName = err instanceof Error ? err.name : "TimeoutError";
        const errMsg = err instanceof Error ? err.message : String(err);
        throw new GeminiApiError({
          status: 503,
          code: "UPSTREAM_UNAVAILABLE",
          message: "Hair analysis timed out. Please try again.",
          retryable: true,
          transient: true,
          model,
          stage: request.stage,
          reason: `timeout (${errName}: ${sanitizeBoundedText(errMsg, MAX_LOG_ERROR_CHARS)})`,
        });
      }
      const errMsg = err instanceof Error ? err.message : String(err);
      throw new GeminiApiError({
        status: 503,
        code: "UPSTREAM_UNAVAILABLE",
        message: "Received malformed response from analysis service.",
        retryable: true,
        transient: true,
        model,
        stage: request.stage,
        reason: `malformed_json_envelope (${sanitizeBoundedText(errMsg, MAX_LOG_ERROR_CHARS)})`,
        upstreamStatus: response.status,
      });
    }

    const candidates = Array.isArray(data.candidates) ? data.candidates : [];
    const firstCandidate = isPlainObject(candidates[0]) ? candidates[0] : null;
    const finishReason = firstCandidate && typeof firstCandidate.finishReason === "string"
      ? firstCandidate.finishReason
      : "unknown";
    const promptFeedback = isPlainObject(data.promptFeedback) ? data.promptFeedback : null;
    const blockReason = promptFeedback && typeof promptFeedback.blockReason === "string"
      ? promptFeedback.blockReason
      : "none";
    const usageSummary = summarizeUsageMetadata(data.usageMetadata);
    const content = firstCandidate && isPlainObject(firstCandidate.content)
      ? firstCandidate.content
      : null;
    const parts = content && Array.isArray(content.parts) ? content.parts : [];
    const text = parts
      .filter((part) => isPlainObject(part) && part.thought !== true && typeof part.text === "string")
      .map((part) => part.text as string)
      .join("")
      .trim();

    if (!text) {
      throw new GeminiApiError({
        status: 503,
        code: "UPSTREAM_UNAVAILABLE",
        message: "Analysis service returned an empty result.",
        retryable: true,
        transient: true,
        model,
        stage: request.stage,
        reason:
          `empty_candidate_text (candidates=${candidates.length}, finishReason=${finishReason}, blockReason=${blockReason}, usage=${usageSummary})`,
        upstreamStatus: response.status,
      });
    }

    try {
      return JSON.parse(text);
    } catch (err) {
      const errMsg = err instanceof Error ? err.message : String(err);
      throw new GeminiApiError({
        status: 503,
        code: "UPSTREAM_UNAVAILABLE",
        message: "Analysis service returned invalid structured data.",
        retryable: true,
        transient: true,
        model,
        stage: request.stage,
        reason:
          `invalid_structured_json (${sanitizeBoundedText(errMsg, 200)}; finishReason=${finishReason}, textLen=${text.length}, usage=${usageSummary})`,
        upstreamStatus: response.status,
      });
    }
  } finally {
    clearTimeout(timeoutId);
  }
}

export function createGeminiClient(options: GeminiClientOptions): GeminiClient {
  const defaultPrimaryModel = options.primaryModel?.trim() || PRIMARY_GEMINI_MODEL;
  const defaultFallbackModels = resolveFallbackModels(
    options.fallbackModels,
    options.fallbackModel,
    DEFAULT_GEMINI_FALLBACK_MODELS,
  );
  const defaultTimeoutMs = options.timeoutMs ?? DEFAULT_GEMINI_TIMEOUT_MS;
  const defaultMaxRetries = Math.max(0, options.maxRetries ?? DEFAULT_GEMINI_MAX_RETRIES);
  const retryBaseDelaysMs = options.retryBaseDelaysMs?.length
    ? options.retryBaseDelaysMs
    : DEFAULT_GEMINI_RETRY_DELAYS_MS;
  const fetchImpl = options.fetchImpl ?? fetch;
  const sleep = options.sleep ?? ((ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms)));
  const random = options.random ?? Math.random;
  const logger: GeminiLogger = options.logger ?? {
    warn: (message: string) => console.warn(message),
    error: (message: string) => console.error(message),
  };

  async function generateJsonWithMeta<T = unknown>(
    request: GenerateJsonRequest,
  ): Promise<GenerateJsonResult<T>> {
    const primaryModel = request.primaryModel?.trim() || defaultPrimaryModel;
    const fallbackModels = resolveFallbackModels(
      request.fallbackModels,
      request.fallbackModel,
      defaultFallbackModels,
    );
    const modelChain = buildModelChain(primaryModel, fallbackModels);
    const timeoutMs = request.timeoutMs ?? defaultTimeoutMs;
    const maxRetries = Math.max(0, request.maxRetries ?? defaultMaxRetries);

    let primaryError: GeminiApiError | undefined;
    const attemptedErrors: Array<{ model: string; err: GeminiApiError }> = [];

    for (let modelIndex = 0; modelIndex < modelChain.length; modelIndex++) {
      const currentModel = modelChain[modelIndex];
      const nextModel = modelChain[modelIndex + 1];

      for (let retryIndex = 0; retryIndex <= maxRetries; retryIndex++) {
        try {
          const data = await invokeModelJson(
            options.apiKey,
            currentModel,
            request,
            timeoutMs,
            fetchImpl,
          );
          return {
            data: data as T,
            model: currentModel,
            usedFallback: modelIndex > 0,
          };
        } catch (err) {
          if (!(err instanceof GeminiApiError)) {
            throw err;
          }

          if (retryIndex < maxRetries && shouldRetrySameModel(err)) {
            const delayMs = computeBackoffDelayMs(retryIndex, retryBaseDelaysMs, random);
            logger.warn(
              `[gupit-analyze] Gemini transient retry stage=${request.stage} model=${currentModel} attempt=${
                retryIndex + 1
              }/${maxRetries + 1} delayMs=${delayMs} httpStatus=${
                err.upstreamStatus ?? "none"
              } error=${err.upstreamMessage || err.reason}`,
            );
            await sleep(delayMs);
            continue;
          }

          if (!primaryError) {
            primaryError = err;
          }
          attemptedErrors.push({ model: currentModel, err });

          const shouldFallback = err.transient && nextModel !== undefined;
          if (!shouldFallback) {
            if (attemptedErrors.length === 1) {
              logger.error(
                `[gupit-analyze] ${err.status} stage=${request.stage} model=${currentModel} httpStatus=${
                  err.upstreamStatus ?? "error"
                } error=${err.upstreamMessage || err.reason} reason=${err.reason}`,
              );
              throw err;
            }

            const chainSummary = attemptedErrors
              .map(
                ({ model, err: modelErr }) =>
                  `${model}[httpStatus=${modelErr.upstreamStatus ?? "error"}:${modelErr.reason}]`,
              )
              .join(" -> ");
            logger.error(
              `[gupit-analyze] ${err.status} stage=${request.stage} primaryModel=${modelChain[0]} finalModel=${currentModel} chain=${chainSummary}`,
            );
            throw new GeminiApiError({
              status: err.status,
              code: err.code,
              message: err.message,
              retryable: err.retryable,
              transient: err.transient,
              model: err.model,
              stage: err.stage,
              reason: err.reason,
              upstreamStatus: err.upstreamStatus,
              upstreamMessage: err.upstreamMessage,
              primaryError,
            });
          }

          logger.warn(
            `[gupit-analyze] Gemini fallback triggered stage=${request.stage} fromModel=${currentModel} toModel=${nextModel} httpStatus=${
              err.upstreamStatus ?? "none"
            } error=${err.upstreamMessage || err.reason} reason=${err.reason}`,
          );
          break;
        }
      }
    }

    throw new GeminiApiError({
      status: 503,
      code: "UPSTREAM_UNAVAILABLE",
      message: "No Gemini models configured for analysis.",
      retryable: true,
      transient: true,
      model: primaryModel,
      stage: request.stage,
      reason: "empty_model_chain",
    });
  }

  return {
    generateJsonWithMeta,
    async generateJson<T = unknown>(request: GenerateJsonRequest): Promise<T> {
      const result = await generateJsonWithMeta<T>(request);
      return result.data;
    },
  };
}
