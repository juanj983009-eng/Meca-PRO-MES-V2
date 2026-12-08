import { describe, it, expect, beforeEach, vi } from 'vitest';
import { downtimeApi } from './downtimeApi';
import { apiClient } from './client';
import type { DowntimeEvent, DowntimeReason } from './types';

describe('downtimeApi', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('getDowntimeReasons llama GET /api/v1/downtime-reasons', async () => {
    const mockReasons: DowntimeReason[] = [
      {
        id: 'r-1',
        code: 'PAR-OP-01',
        name: 'Falta de material',
        category: 'LOGISTICA',
        planned: false,
      },
    ];
    const getSpy = vi
      .spyOn(apiClient, 'get')
      .mockResolvedValueOnce(mockReasons);

    const result = await downtimeApi.getDowntimeReasons();

    expect(getSpy).toHaveBeenCalledWith('/api/v1/downtime-reasons');
    expect(result).toEqual(mockReasons);
  });

  it('startDowntime llama POST /api/v1/executions/{id}/downtimes/start con X-Device-Token y body', async () => {
    const mockEvent: DowntimeEvent = {
      id: 'dt-1',
      operationExecutionId: 'exec-1',
      reasonId: 'r-1',
      reasonCode: 'PAR-OP-01',
      reasonName: 'Falta de material',
      reasonCategory: 'LOGISTICA',
      planned: false,
      note: 'Esperando barra de acero',
      status: 'ACTIVE',
      startedAt: '2026-09-19T14:00:00Z',
      startedByUsername: 'operario1',
    };
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce(mockEvent);

    const result = await downtimeApi.startDowntime(
      'exec-1',
      { reasonId: 'r-1', note: 'Esperando barra de acero' },
      'tok_123',
    );

    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/executions/exec-1/downtimes/start',
      { reasonId: 'r-1', note: 'Esperando barra de acero' },
      {
        headers: {
          'X-Device-Token': 'tok_123',
        },
      },
    );
    expect(result).toEqual(mockEvent);
  });

  it('endDowntime llama POST /api/v1/downtimes/{id}/end con X-Device-Token y SIN body (undefined)', async () => {
    const mockEvent: DowntimeEvent = {
      id: 'dt-1',
      operationExecutionId: 'exec-1',
      reasonId: 'r-1',
      reasonCode: 'PAR-OP-01',
      reasonName: 'Falta de material',
      reasonCategory: 'LOGISTICA',
      planned: false,
      status: 'CLOSED',
      startedAt: '2026-09-19T14:00:00Z',
      endedAt: '2026-09-19T14:15:00Z',
      durationSeconds: 900,
      startedByUsername: 'operario1',
      endedByUsername: 'operario1',
    };
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce(mockEvent);

    const result = await downtimeApi.endDowntime('dt-1', 'tok_123');

    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/downtimes/dt-1/end',
      undefined,
      {
        headers: {
          'X-Device-Token': 'tok_123',
        },
      },
    );
    expect(result).toEqual(mockEvent);
  });

  it('getDowntimesByExecution llama GET /api/v1/executions/{id}/downtimes', async () => {
    const mockEvents: DowntimeEvent[] = [
      {
        id: 'dt-1',
        operationExecutionId: 'exec-1',
        reasonId: 'r-1',
        reasonCode: 'PAR-OP-01',
        reasonName: 'Falta de material',
        reasonCategory: 'LOGISTICA',
        planned: false,
        status: 'CLOSED',
        startedAt: '2026-09-19T14:00:00Z',
        endedAt: '2026-09-19T14:15:00Z',
        durationSeconds: 900,
        startedByUsername: 'operario1',
      },
    ];
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValueOnce(mockEvents);

    const result = await downtimeApi.getDowntimesByExecution('exec-1');

    expect(getSpy).toHaveBeenCalledWith('/api/v1/executions/exec-1/downtimes');
    expect(result).toEqual(mockEvents);
  });

  it('getActiveDowntime retorna DowntimeEvent si status 200', async () => {
    const mockEvent: DowntimeEvent = {
      id: 'dt-1',
      operationExecutionId: 'exec-1',
      reasonId: 'r-1',
      reasonCode: 'PAR-OP-01',
      reasonName: 'Falta de material',
      reasonCategory: 'LOGISTICA',
      planned: false,
      status: 'ACTIVE',
      startedAt: '2026-09-19T14:00:00Z',
      startedByUsername: 'operario1',
    };
    vi.spyOn(apiClient, 'get').mockResolvedValueOnce(mockEvent);

    const result = await downtimeApi.getActiveDowntime('exec-1');

    expect(result).toEqual(mockEvent);
  });

  it('getActiveDowntime retorna null si status 204 No Content (apiClient retorna undefined)', async () => {
    vi.spyOn(apiClient, 'get').mockResolvedValueOnce(undefined);

    const result = await downtimeApi.getActiveDowntime('exec-1');

    expect(result).toBeNull();
  });
});
