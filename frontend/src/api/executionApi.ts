import { apiClient } from './client';
import type {
  DeviceContextResponse,
  ExecutionQueueItemResponse,
  OperationExecutionResponse,
  CompleteExecutionRequest,
} from './types';

export const executionApi = {
  getDeviceContext: (deviceToken?: string): Promise<DeviceContextResponse> => {
    const headers: Record<string, string> = {};
    if (deviceToken) {
      headers['X-Device-Token'] = deviceToken;
    }
    return apiClient.get<DeviceContextResponse>('/api/v1/device-context', {
      headers,
    });
  },

  getExecutionQueue: (
    deviceToken: string,
  ): Promise<ExecutionQueueItemResponse[]> => {
    return apiClient.get<ExecutionQueueItemResponse[]>(
      '/api/v1/execution-queue',
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
  },

  getActiveExecution: async (
    deviceToken: string,
  ): Promise<OperationExecutionResponse | null> => {
    const res = await apiClient.get<OperationExecutionResponse | undefined>(
      '/api/v1/executions/active',
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
    return res ?? null;
  },

  getExecutionById: (
    executionId: string,
  ): Promise<OperationExecutionResponse> => {
    return apiClient.get<OperationExecutionResponse>(
      `/api/v1/executions/${executionId}`,
    );
  },

  startExecution: (
    scheduleId: string,
    deviceToken: string,
  ): Promise<OperationExecutionResponse> => {
    return apiClient.post<OperationExecutionResponse>(
      `/api/v1/schedules/${scheduleId}/executions/start`,
      undefined,
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
  },

  completeExecution: (
    executionId: string,
    processedQty: number,
    deviceToken: string,
  ): Promise<OperationExecutionResponse> => {
    const body: CompleteExecutionRequest = { processedQty };
    return apiClient.post<OperationExecutionResponse>(
      `/api/v1/executions/${executionId}/complete`,
      body,
      {
        headers: {
          'X-Device-Token': deviceToken,
        },
      },
    );
  },
};
