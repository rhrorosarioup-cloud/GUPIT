export const PRIMARY_GEMINI_MODEL = "gemini-helium";
export const FALLBACK_GEMINI_MODEL = "gemini-3.5-flash-lite";
export const DEFAULT_GEMINI_TIMEOUT_MS = 20_000;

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
  timeoutMs?: number;
  fetchImpl?: typeof fetch;
  logger?: GeminiLogger;
}

export interface GenerateJsonRequest {
  stage: string;
  payload: Record<string, unknown>;
  badRequestError?: GeminiBadRequestError;
  primaryModel?: string;
  fallbackModel?: string;
  timeoutMs?: number;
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

async function invokeModelJson(
  apiKey: string,
  model: string,
  request: GenerateJsonRequest,
  timeoutMs: number,
  fetchImpl: typeof fetch,
): Promise<unknown> {
  const endpoint = `${GEMINI_API_BASE_URL}/${encodeURIComponent(model)}:generateContent`;

  let response: Response;
  try {
    response = await fetchImpl(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify(request.payload),
      signal: AbortSignal.timeout(timeoutMs),
    });
  } catch (err) {
    if (isTimeoutError(err)) {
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
}

export function createGeminiClient(options: GeminiClientOptions): GeminiClient {
  const defaultPrimaryModel = options.primaryModel?.trim() || PRIMARY_GEMINI_MODEL;
  const defaultFallbackModel = options.fallbackModel !== undefined
    ? options.fallbackModel.trim()
    : FALLBACK_GEMINI_MODEL;
  const defaultTimeoutMs = options.timeoutMs ?? DEFAULT_GEMINI_TIMEOUT_MS;
  const fetchImpl = options.fetchImpl ?? fetch;
  const logger: GeminiLogger = options.logger ?? {
    warn: (message: string) => console.warn(message),
    error: (message: string) => console.error(message),
  };

  async function generateJsonWithMeta<T = unknown>(
    request: GenerateJsonRequest,
  ): Promise<GenerateJsonResult<T>> {
    const primaryModel = request.primaryModel?.trim() || defaultPrimaryModel;
    const fallbackModel = request.fallbackModel !== undefined
      ? request.fallbackModel.trim()
      : defaultFallbackModel;
    const timeoutMs = request.timeoutMs ?? defaultTimeoutMs;

    try {
      const data = await invokeModelJson(
        options.apiKey,
        primaryModel,
        request,
        timeoutMs,
        fetchImpl,
      );
      return {
        data: data as T,
        model: primaryModel,
        usedFallback: false,
      };
    } catch (primaryErr) {
      if (!(primaryErr instanceof GeminiApiError)) {
        throw primaryErr;
      }

      const shouldFallback =
        primaryErr.transient &&
        fallbackModel.length > 0 &&
        fallbackModel !== primaryModel;

      if (!shouldFallback) {
        logger.error(
          `[gupit-analyze] ${primaryErr.status} stage=${request.stage} model=${primaryModel} status=${
            primaryErr.upstreamStatus ?? "error"
          } error=${primaryErr.reason}`,
        );
        throw primaryErr;
      }

      logger.warn(
        `[gupit-analyze] Gemini fallback triggered stage=${request.stage} primaryModel=${primaryModel} fallbackModel=${fallbackModel} reason=${primaryErr.reason}`,
      );

      try {
        const fallbackData = await invokeModelJson(
          options.apiKey,
          fallbackModel,
          request,
          timeoutMs,
          fetchImpl,
        );
        return {
          data: fallbackData as T,
          model: fallbackModel,
          usedFallback: true,
        };
      } catch (fallbackErr) {
        if (fallbackErr instanceof GeminiApiError) {
          logger.error(
            `[gupit-analyze] ${fallbackErr.status} stage=${request.stage} primaryModel=${primaryModel} primaryReason=${primaryErr.reason} fallbackModel=${fallbackModel} fallbackStatus=${
              fallbackErr.upstreamStatus ?? "error"
            } fallbackReason=${fallbackErr.reason}`,
          );
          throw new GeminiApiError({
            status: fallbackErr.status,
            code: fallbackErr.code,
            message: fallbackErr.message,
            retryable: fallbackErr.retryable,
            transient: fallbackErr.transient,
            model: fallbackErr.model,
            stage: fallbackErr.stage,
            reason: fallbackErr.reason,
            upstreamStatus: fallbackErr.upstreamStatus,
            upstreamMessage: fallbackErr.upstreamMessage,
            primaryError: primaryErr,
          });
        }
        throw fallbackErr;
      }
    }
  }

  return {
    generateJsonWithMeta,
    async generateJson<T = unknown>(request: GenerateJsonRequest): Promise<T> {
      const result = await generateJsonWithMeta<T>(request);
      return result.data;
    },
  };
}
