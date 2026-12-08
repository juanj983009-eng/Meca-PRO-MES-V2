import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { executionApi } from './executionApi';
import { ApiError } from './types';

describe('Execution API Client', () => {
  const originalCookie = document.cookie;
  const dummyToken = 'sec_dev_dummy_token_12345';
  const dummyScheduleId = '11111111-1111-1111-1111-111111111111';
  const dummyExecutionId = '22222222-2222-2222-2222-222222222222';

  beforeEach(() => {
    vi.restoreAllMocks();
    document.cookie = '';
  });

  afterEach(() => {
    document.cookie = originalCookie;
  });

  it('1. GET device-context includes X-Device-Token', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        configured: true,
        device: { code: 'TAB-017' },
      }),
    } as Response);

    await executionApi.getDeviceContext(dummyToken);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url, config] = fetchSpy.mock.calls[0];
    expect(url).toBe('/api/v1/device-context');
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBe(dummyToken);
    expect(config?.credentials).toBe('include');
  });

  it('2. GET execution-queue includes X-Device-Token', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        { scheduleId: dummyScheduleId, operationCode: 'OP-010' },
      ],
    } as Response);

    const queue = await executionApi.getExecutionQueue(dummyToken);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url, config] = fetchSpy.mock.calls[0];
    expect(url).toBe('/api/v1/execution-queue');
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBe(dummyToken);
    expect(queue).toHaveLength(1);
  });

  it('3. GET active supports 204 No Content -> returns null', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 204,
      headers: new Headers(),
    } as Response);

    const active = await executionApi.getActiveExecution(dummyToken);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url, config] = fetchSpy.mock.calls[0];
    expect(url).toBe('/api/v1/executions/active');
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBe(dummyToken);
    expect(active).toBeNull();
  });

  it('4. START uses exact endpoint', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 201,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        executionId: dummyExecutionId,
        scheduleId: dummyScheduleId,
        status: 'IN_PROGRESS',
      }),
    } as Response);

    await executionApi.startExecution(dummyScheduleId, dummyToken);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url] = fetchSpy.mock.calls[0];
    expect(url).toBe(`/api/v1/schedules/${dummyScheduleId}/executions/start`);
  });

  it('5. START includes X-Device-Token', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 201,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ executionId: dummyExecutionId }),
    } as Response);

    await executionApi.startExecution(dummyScheduleId, dummyToken);

    const [, config] = fetchSpy.mock.calls[0];
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBe(dummyToken);
  });

  it('6. START uses CSRF from apiClient', async () => {
    document.cookie = 'XSRF-TOKEN=my-secure-csrf-token; path=/';

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 201,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ executionId: dummyExecutionId }),
    } as Response);

    await executionApi.startExecution(dummyScheduleId, dummyToken);

    const [, config] = fetchSpy.mock.calls[0];
    const headers = new Headers(config?.headers);
    expect(headers.get('X-XSRF-TOKEN')).toBe('my-secure-csrf-token');
  });

  it('7. START does not send physical IDs or body', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 201,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ executionId: dummyExecutionId }),
    } as Response);

    await executionApi.startExecution(dummyScheduleId, dummyToken);

    const [, config] = fetchSpy.mock.calls[0];
    expect(config?.body).toBeUndefined();
    expect(config?.method).toBe('POST');
  });

  it('8. COMPLETE uses exact endpoint', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        executionId: dummyExecutionId,
        status: 'COMPLETED',
      }),
    } as Response);

    await executionApi.completeExecution(dummyExecutionId, 10.5, dummyToken);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url] = fetchSpy.mock.calls[0];
    expect(url).toBe(`/api/v1/executions/${dummyExecutionId}/complete`);
  });

  it('9. COMPLETE body contains only processedQty', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        executionId: dummyExecutionId,
        status: 'COMPLETED',
      }),
    } as Response);

    await executionApi.completeExecution(dummyExecutionId, 15.25, dummyToken);

    const [, config] = fetchSpy.mock.calls[0];
    expect(config?.method).toBe('POST');
    expect(JSON.parse(config?.body as string)).toEqual({ processedQty: 15.25 });
  });

  it('10. COMPLETE includes X-Device-Token', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ executionId: dummyExecutionId }),
    } as Response);

    await executionApi.completeExecution(dummyExecutionId, 10, dummyToken);

    const [, config] = fetchSpy.mock.calls[0];
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBe(dummyToken);
  });

  it('11. error ProblemDetail preserved/sanitized according to client', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: false,
      status: 409,
      headers: new Headers({ 'content-type': 'application/problem+json' }),
      json: async () => ({
        type: 'https://api.mecapro.com/problems/conflict',
        title: 'Conflict',
        status: 409,
        detail: 'Workstation already has an active execution',
        code: 'CONFLICT',
      }),
    } as Response);

    await expect(
      executionApi.startExecution(dummyScheduleId, dummyToken),
    ).rejects.toThrow(ApiError);

    try {
      await executionApi.startExecution(dummyScheduleId, dummyToken);
    } catch (e) {
      if (e instanceof ApiError) {
        expect(e.status).toBe(409);
        expect(e.problem?.code).toBe('CONFLICT');
        expect(e.detail).toBe('Workstation already has an active execution');
      }
    }
  });

  it('12. GET execution by id uses exact endpoint without X-Device-Token', async () => {
    const rawDto = {
      executionId: dummyExecutionId,
      scheduleId: dummyScheduleId,
      operationId: '33333333-3333-3333-3333-333333333333',
      operationCode: 'OP-010',
      hpCode: 'HP-001',
      workOrderCode: 'OT-2026-001',
      status: 'IN_PROGRESS' as const,
      workstationId: '44444444-4444-4444-4444-444444444444',
      workstationCode: 'EST-CNC-014',
      machineId: '55555555-5555-5555-5555-555555555555',
      machineCode: 'ST20-01',
      shiftId: '66666666-6666-6666-6666-666666666666',
      shiftCode: 'TURNO_M',
      startedAt: '2026-09-19T06:00:00Z',
      completedAt: null,
      processedQty: null,
      plannedQty: 10,
    };

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => rawDto,
    } as Response);

    const res = await executionApi.getExecutionById(dummyExecutionId);

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url, config] = fetchSpy.mock.calls[0];
    expect(url).toBe(`/api/v1/executions/${dummyExecutionId}`);
    const headers = new Headers(config?.headers);
    expect(headers.get('X-Device-Token')).toBeNull();
    expect(res.executionId).toBe(dummyExecutionId);
    expect(res.status).toBe('IN_PROGRESS');
  });
});
