import { apiClient } from './client';
import type { UserDetail, Worker } from './types';

export const identityApi = {
  getWorkers: (): Promise<Worker[]> =>
    apiClient.get<Worker[]>('/api/v1/workers'),
  getUsers: (): Promise<UserDetail[]> =>
    apiClient.get<UserDetail[]>('/api/v1/users'),
};
