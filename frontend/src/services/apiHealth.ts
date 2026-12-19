export interface ApiHealth {
  status: "UP";
  service: "gamified-to-do";
}

export class ApiHealthError extends Error {
  constructor(message: string, options?: ErrorOptions) {
    super(message, options);
    this.name = "ApiHealthError";
  }
}

export const RETRY_DELAYS_MS = [2000, 4000] as const;

type HealthRequest = (signal: AbortSignal) => Promise<ApiHealth>;
type RetryWait = (delayMs: number, signal: AbortSignal) => Promise<void>;

function isApiHealth(value: unknown): value is ApiHealth {
  return (
    typeof value === "object" &&
    value !== null &&
    "status" in value &&
    value.status === "UP" &&
    "service" in value &&
    value.service === "gamified-to-do"
  );
}

export async function getApiHealth(
  signal?: AbortSignal,
  baseUrl = import.meta.env.VITE_API_BASE_URL ?? "",
  fetcher: typeof fetch = fetch,
): Promise<ApiHealth> {
  const controller = new AbortController();
  const abortRequest = () => controller.abort();
  let timedOut = false;

  if (signal?.aborted) {
    controller.abort();
  } else {
    signal?.addEventListener("abort", abortRequest, { once: true });
  }

  const timeoutId = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, 10000);

  try {
    const response = await fetcher(
      `${baseUrl.replace(/\/+$/, "")}/api/v1/health`,
      {
        method: "GET",
        headers: { Accept: "application/json" },
        signal: controller.signal,
      },
    );

    if (!response.ok) {
      throw new ApiHealthError(`Health endpoint returned HTTP ${response.status}.`);
    }

    const body: unknown = await response.json();
    if (!isApiHealth(body)) {
      throw new ApiHealthError("Health endpoint returned an invalid response.");
    }

    return body;
  } catch (error) {
    if (signal?.aborted) {
      throw error;
    }
    if (error instanceof ApiHealthError) {
      throw error;
    }
    if (timedOut) {
      throw new ApiHealthError("Health endpoint request timed out.", {
        cause: error,
      });
    }
    throw new ApiHealthError("Health endpoint request failed.", { cause: error });
  } finally {
    clearTimeout(timeoutId);
    signal?.removeEventListener("abort", abortRequest);
  }
}

function waitForRetry(delayMs: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve, reject) => {
    const finish = () => {
      signal.removeEventListener("abort", abort);
      resolve();
    };
    const timeoutId = setTimeout(finish, delayMs);
    const abort = () => {
      clearTimeout(timeoutId);
      signal.removeEventListener("abort", abort);
      reject(new DOMException("Health check was cancelled.", "AbortError"));
    };

    signal.addEventListener("abort", abort, { once: true });
    if (signal.aborted) {
      abort();
    }
  });
}

export async function checkApiHealthWithRetries(
  signal: AbortSignal,
  request: HealthRequest = getApiHealth,
  wait: RetryWait = waitForRetry,
  onRetry?: (attempt: number) => void,
): Promise<ApiHealth> {
  for (let attempt = 0; attempt <= RETRY_DELAYS_MS.length; attempt += 1) {
    if (signal.aborted) {
      throw new DOMException("Health check was cancelled.", "AbortError");
    }

    try {
      return await request(signal);
    } catch (error) {
      if (signal.aborted) {
        throw error;
      }

      const delayMs = RETRY_DELAYS_MS[attempt];
      if (delayMs === undefined) {
        throw error;
      }

      onRetry?.(attempt + 1);
      await wait(delayMs, signal);
    }
  }

  throw new ApiHealthError("Health check attempts were exhausted.");
}
