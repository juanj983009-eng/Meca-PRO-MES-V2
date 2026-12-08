import { apiClient } from './client';
import type {
  CancelScheduleRequest,
  OperationScheduleHistoryDto,
  OperationScheduleResponse,
  PlanningQueueItemDto,
  ReadyOperationDto,
  ReorderQueueRequest,
  RescheduleOperationRequest,
  ScheduleOperationRequest,
  ShiftDto,
} from './types';

export const planningApi = {
  getReadyOperations: (plantId: string): Promise<ReadyOperationDto[]> => {
    return apiClient.get<ReadyOperationDto[]>(
      `/api/v1/planning/ready-operations?plantId=${encodeURIComponent(plantId)}`,
    );
  },

  getOperationScheduleHistory: (
    operationId: string,
  ): Promise<OperationScheduleHistoryDto[]> => {
    return apiClient.get<OperationScheduleHistoryDto[]>(
      `/api/v1/planning/operations/${encodeURIComponent(operationId)}/schedules`,
    );
  },

  getAdministrativeQueue: (
    workstationId: string,
    scheduledDate: string,
    shiftId: string,
  ): Promise<PlanningQueueItemDto[]> => {
    const params = new URLSearchParams({
      scheduledDate,
      shiftId,
    });
    return apiClient.get<PlanningQueueItemDto[]>(
      `/api/v1/planning/workstations/${encodeURIComponent(workstationId)}/queue?${params.toString()}`,
    );
  },

  scheduleOperation: (
    operationId: string,
    data: ScheduleOperationRequest,
  ): Promise<OperationScheduleResponse> => {
    return apiClient.post<OperationScheduleResponse>(
      `/api/v1/planning/operations/${encodeURIComponent(operationId)}/schedule`,
      data,
    );
  },

  rescheduleOperation: (
    scheduleId: string,
    data: RescheduleOperationRequest,
  ): Promise<OperationScheduleResponse> => {
    return apiClient.post<OperationScheduleResponse>(
      `/api/v1/planning/schedules/${encodeURIComponent(scheduleId)}/reschedule`,
      data,
    );
  },

  cancelSchedule: (
    scheduleId: string,
    data: CancelScheduleRequest,
  ): Promise<void> => {
    return apiClient.post<void>(
      `/api/v1/planning/schedules/${encodeURIComponent(scheduleId)}/cancel`,
      data,
    );
  },

  reorderQueue: (
    workstationId: string,
    data: ReorderQueueRequest,
  ): Promise<void> => {
    return apiClient.post<void>(
      `/api/v1/planning/workstations/${encodeURIComponent(workstationId)}/queue/reorder`,
      data,
    );
  },

  getActiveShifts: (plantId: string): Promise<ShiftDto[]> => {
    return apiClient.get<ShiftDto[]>(
      `/api/v1/planning/shifts?plantId=${encodeURIComponent(plantId)}`,
    );
  },
};
