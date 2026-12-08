import { apiClient } from './client';
import type { CsrfResponse, LoginCredentials, LoginResponse } from './types';

export const authApi = {
  getCsrf: (): Promise<CsrfResponse> =>
    apiClient.get<CsrfResponse>('/api/v1/auth/csrf'),
  login: (credentials: LoginCredentials): Promise<LoginResponse> =>
    apiClient.post<LoginResponse>('/api/v1/auth/login', credentials),
  logout: (): Promise<void> => apiClient.post<void>('/api/v1/auth/logout'),
  getMe: (): Promise<LoginResponse> =>
    apiClient.get<LoginResponse>('/api/v1/auth/me'),
};
