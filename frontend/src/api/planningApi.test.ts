import { describe, it, expect, beforeEach, vi } from 'vitest';
import { planningApi } from './planningApi';
import { apiClient } from './client';
import type {
  CancelScheduleRequest,
  ReorderQueueRequest,
  RescheduleOperationRequest,
  ScheduleOperationRequest,
} from './types';

describe('planningApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('1. correctly requests ready-operations with plantId query param', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await planningApi.getReadyOperations('plant-123');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/planning/ready-operations?plantId=plant-123',
    );
  });

  it('2. correctly requests operation history by operationId', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await planningApi.getOperationScheduleHistory('op-456');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/planning/operations/op-456/schedules',
    );
  });

  it('3. correctly requests administrative queue with scheduledDate and shiftId', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await planningApi.getAdministrativeQueue(
      'ws-789',
      '2026-09-19',
      'shift-01',
    );
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/planning/workstations/ws-789/queue?scheduledDate=2026-09-19&shiftId=shift-01',
    );
  });

  it('4. correctly requests active shifts by plantId', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await planningApi.getActiveShifts('plant-123');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/planning/shifts?plantId=plant-123',
    );
  });

  it('5. schedule POST calls endpoint with correct payload', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'sched-1' });
    const req: ScheduleOperationRequest = {
      workstationId: 'ws-1',
      shiftId: 'shift-1',
      scheduledDate: '2026-09-19',
      queuePosition: 2,
    };

    await planningApi.scheduleOperation('op-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/planning/operations/op-1/schedule',
      req,
    );
  });

  it('6. schedule payload does NOT include actor ID or user identity', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'sched-1' });
    const req: ScheduleOperationRequest = {
      workstationId: 'ws-1',
      shiftId: 'shift-1',
      scheduledDate: '2026-09-19',
      queuePosition: null,
    };

    await planningApi.scheduleOperation('op-1', req);
    const sentBody = postSpy.mock.calls[0][1] as Record<string, unknown>;
    expect(sentBody).not.toHaveProperty('actor');
    expect(sentBody).not.toHaveProperty('actorId');
    expect(sentBody).not.toHaveProperty('userId');
    expect(sentBody).not.toHaveProperty('scheduledBy');
  });

  it('7. schedule payload does NOT include machine or device', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'sched-1' });
    const req: ScheduleOperationRequest = {
      workstationId: 'ws-1',
      shiftId: 'shift-1',
      scheduledDate: '2026-09-19',
    };

    await planningApi.scheduleOperation('op-1', req);
    const sentBody = postSpy.mock.calls[0][1] as Record<string, unknown>;
    expect(sentBody).not.toHaveProperty('machineId');
    expect(sentBody).not.toHaveProperty('deviceId');
    expect(sentBody).not.toHaveProperty('machine');
    expect(sentBody).not.toHaveProperty('device');
  });

  it('8. reschedule POST calls endpoint with correct payload including reason', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'sched-1' });
    const req: RescheduleOperationRequest = {
      targetWorkstationId: 'ws-2',
      targetShiftId: 'shift-2',
      targetScheduledDate: '2026-09-20',
      targetQueuePosition: 1,
      reason: 'Ajuste de capacidad técnica',
    };

    await planningApi.rescheduleOperation('sched-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/planning/schedules/sched-1/reschedule',
      req,
    );
  });

  it('9. cancel POST calls endpoint with cancellation reason', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue(undefined);
    const req: CancelScheduleRequest = {
      reason: 'Revisión técnica solicitada',
    };

    await planningApi.cancelSchedule('sched-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/planning/schedules/sched-1/cancel',
      req,
    );
  });

  it('10. reorder sends complete list of orderedScheduleIds with date and shift', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue(undefined);
    const req: ReorderQueueRequest = {
      scheduledDate: '2026-09-19',
      shiftId: 'shift-1',
      orderedScheduleIds: ['sched-b', 'sched-a', 'sched-c'],
    };

    await planningApi.reorderQueue('ws-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/planning/workstations/ws-1/queue/reorder',
      req,
    );
  });

  it('11. mutations leverage apiClient with mutative HTTP POST', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'sched-1' });
    await planningApi.scheduleOperation('op-1', {
      workstationId: 'ws-1',
      shiftId: 'shift-1',
      scheduledDate: '2026-09-19',
    });
    expect(postSpy).toHaveBeenCalled();
  });
});
