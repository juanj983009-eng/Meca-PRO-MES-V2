import { apiClient } from './client';
import type {
  DowntimeEvent,
  DowntimeReason,
  StartDowntimeRequest,
} from './types';

export const downtimeApi = {
  getDowntimeReasons: (): Promise<DowntimeReason[]> => {
    return apiClient.get<DowntimeReason[]>('/api/v1/downtime-reasons');
  },

  startDowntime: (
    executionId: string,
    request: StartDowntimeRequest,
    deviceToken: string,
  ): Promise<DowntimeEvent> => {
    return apiClient.post<DowntimeEvent>(
      `/api/v1/executions/${executionId}/downtimes/start`,
      request,
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
  },

  endDowntime: (
    downtimeId: string,
    deviceToken: string,
  ): Promise<DowntimeEvent> => {
    return apiClient.post<DowntimeEvent>(
      `/api/v1/downtimes/${downtimeId}/end`,
      undefined,
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
  },

  getDowntimesByExecution: (executionId: string): Promise<DowntimeEvent[]> => {
    return apiClient.get<DowntimeEvent[]>(
      `/api/v1/executions/${executionId}/downtimes`,
    );
  },

  getActiveDowntime: async (
    executionId: string,
  ): Promise<DowntimeEvent | null> => {
    const res = await apiClient.get<DowntimeEvent | undefined>(
      `/api/v1/executions/${executionId}/downtimes/active`,
    );
    return res ?? null;
  },
};
