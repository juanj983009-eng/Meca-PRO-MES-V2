import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { apiClient, getXsrfCookie, request } from './client';
import { ApiError } from './types';

describe('API Client', () => {
  const originalCookie = document.cookie;

  beforeEach(() => {
    vi.restoreAllMocks();
    document.cookie = '';
  });

  afterEach(() => {
    document.cookie = originalCookie;
  });

  it('reads XSRF-TOKEN cookie correctly', () => {
    document.cookie = 'XSRF-TOKEN=test-csrf-token-123; path=/';
    expect(getXsrfCookie()).toBe('test-csrf-token-123');
  });

  it('includes credentials on all requests', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ success: true }),
    } as Response);

    await apiClient.get('/api/test');

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [, config] = fetchSpy.mock.calls[0];
    expect(config?.credentials).toBe('include');
  });

  it('attaches X-XSRF-TOKEN header on mutative requests (POST, PUT, PATCH, DELETE)', async () => {
    document.cookie = 'XSRF-TOKEN=secret-csrf-abc; path=/';

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ success: true }),
    } as Response);

    await apiClient.post('/api/create', { name: 'Item' });
    const postConfig = fetchSpy.mock.calls[0][1];
    const postHeaders = new Headers(postConfig?.headers);
    expect(postHeaders.get('X-XSRF-TOKEN')).toBe('secret-csrf-abc');
    expect(postHeaders.get('Content-Type')).toBe('application/json');

    await apiClient.put('/api/update', { name: 'Item Updated' });
    const putHeaders = new Headers(fetchSpy.mock.calls[1][1]?.headers);
    expect(putHeaders.get('X-XSRF-TOKEN')).toBe('secret-csrf-abc');

    await apiClient.delete('/api/delete/1');
    const deleteHeaders = new Headers(fetchSpy.mock.calls[2][1]?.headers);
    expect(deleteHeaders.get('X-XSRF-TOKEN')).toBe('secret-csrf-abc');
  });

  it('does NOT attach X-XSRF-TOKEN header on GET requests unnecessarily', async () => {
    document.cookie = 'XSRF-TOKEN=secret-csrf-abc; path=/';

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ data: [1, 2, 3] }),
    } as Response);

    await apiClient.get('/api/items');

    const getConfig = fetchSpy.mock.calls[0][1];
    const getHeaders = new Headers(getConfig?.headers);
    expect(getHeaders.has('X-XSRF-TOKEN')).toBe(false);
  });

  it('parses RFC 9457 problem detail and throws ApiError on failure', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: false,
      status: 403,
      headers: new Headers({ 'content-type': 'application/problem+json' }),
      json: async () => ({
        type: 'about:blank',
        title: 'Access Denied',
        status: 403,
        detail: 'User lacks required scope for this plant',
        code: 'ACCESS_DENIED',
      }),
    } as Response);

    await expect(apiClient.get('/api/protected')).rejects.toThrow(ApiError);

    try {
      await apiClient.get('/api/protected');
    } catch (e: unknown) {
      if (e instanceof ApiError) {
        expect(e.status).toBe(403);
        expect(e.code).toBe('ACCESS_DENIED');
        expect(e.detail).toBe('User lacks required scope for this plant');
      }
    }
  });

  it('handles 204 No Content gracefully', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 204,
      headers: new Headers(),
    } as Response);

    const result = await request('/api/no-content', { method: 'DELETE' });
    expect(result).toBeUndefined();
  });
});
