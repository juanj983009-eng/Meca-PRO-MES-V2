import { ApiError, type ProblemDetail } from './types';

export function getXsrfCookie(): string | null {
  if (typeof document === 'undefined') {
    return null;
  }
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
  return match ? decodeURIComponent(match[1]) : null;
}

export interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
}

export async function request<T>(
  endpoint: string,
  options: RequestOptions = {},
): Promise<T> {
  const { method = 'GET', headers = {}, body, ...rest } = options;
  const reqHeaders = new Headers(headers);

  const isMutative = ['POST', 'PUT', 'PATCH', 'DELETE'].includes(
    method.toUpperCase(),
  );
  if (isMutative) {
    const xsrfToken = getXsrfCookie();
    if (xsrfToken && !reqHeaders.has('X-XSRF-TOKEN')) {
      reqHeaders.set('X-XSRF-TOKEN', xsrfToken);
    }
  }

  const config: RequestInit = {
    method,
    credentials: 'include',
    ...rest,
  };

  if (body !== undefined && body !== null) {
    if (typeof FormData !== 'undefined' && body instanceof FormData) {
      config.body = body;
    } else {
      if (!reqHeaders.has('Content-Type')) {
        reqHeaders.set('Content-Type', 'application/json');
      }
      config.body = JSON.stringify(body);
    }
  }

  config.headers = reqHeaders;

  const response = await fetch(endpoint, config);

  if (!response.ok) {
    let problem: ProblemDetail | undefined;
    const contentType = response.headers.get('content-type');
    if (
      contentType &&
      (contentType.includes('application/json') ||
        contentType.includes('application/problem+json'))
    ) {
      try {
        problem = (await response.json()) as ProblemDetail;
      } catch {
        // ignore parse failure
      }
    }

    throw new ApiError(
      problem?.detail ||
        problem?.title ||
        `Request failed with status ${response.status}`,
      response.status,
      problem,
    );
  }

  if (response.status === 204) {
    return undefined as unknown as T;
  }

  const contentType = response.headers.get('content-type');
  if (
    contentType &&
    (contentType.includes('application/json') ||
      contentType.includes('application/problem+json'))
  ) {
    return (await response.json()) as T;
  }

  return undefined as unknown as T;
}

export const apiClient = {
  get: <T>(endpoint: string, options?: RequestOptions): Promise<T> =>
    request<T>(endpoint, { ...options, method: 'GET' }),
  post: <T>(
    endpoint: string,
    body?: unknown,
    options?: RequestOptions,
  ): Promise<T> => request<T>(endpoint, { ...options, method: 'POST', body }),
  put: <T>(
    endpoint: string,
    body?: unknown,
    options?: RequestOptions,
  ): Promise<T> => request<T>(endpoint, { ...options, method: 'PUT', body }),
  patch: <T>(
    endpoint: string,
    body?: unknown,
    options?: RequestOptions,
  ): Promise<T> => request<T>(endpoint, { ...options, method: 'PATCH', body }),
  delete: <T>(endpoint: string, options?: RequestOptions): Promise<T> =>
    request<T>(endpoint, { ...options, method: 'DELETE' }),
};
