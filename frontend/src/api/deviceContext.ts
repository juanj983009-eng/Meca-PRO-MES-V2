import { apiClient } from './client';
import type { DeviceContextResponse } from './types';

export const deviceContextApi = {
  getDeviceContext: (deviceToken?: string): Promise<DeviceContextResponse> => {
    const headers: Record<string, string> = {};
    if (deviceToken) {
      headers['X-Device-Token'] = deviceToken;
    }
    return apiClient.get<DeviceContextResponse>('/api/v1/device-context', {
      headers,
    });
  },
};
