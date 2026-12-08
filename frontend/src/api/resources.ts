import { apiClient } from './client';
import type {
  AssignWorkstationRequest,
  Device,
  DeviceProvisionResponse,
  Machine,
  MachineWithHistory,
  TransferImpactResponse,
  TransferMachineRequest,
} from './types';

export const resourcesApi = {
  getMachines: (): Promise<Machine[]> =>
    apiClient.get<Machine[]>('/api/v1/machines'),
  getMachine: (id: string): Promise<MachineWithHistory> =>
    apiClient.get<MachineWithHistory>(`/api/v1/machines/${id}`),
  getTransferImpact: (
    id: string,
    targetWorkstationId: string,
  ): Promise<TransferImpactResponse> =>
    apiClient.get<TransferImpactResponse>(
      `/api/v1/machines/${id}/transfer-impact?targetWorkstationId=${encodeURIComponent(targetWorkstationId)}`,
    ),
  transferMachine: (
    id: string,
    request: TransferMachineRequest,
  ): Promise<Machine> =>
    apiClient.post<Machine>(`/api/v1/machines/${id}/transfer`, request),

  getDevices: (): Promise<Device[]> =>
    apiClient.get<Device[]>('/api/v1/devices'),
  assignDeviceWorkstation: (
    id: string,
    request: AssignWorkstationRequest,
  ): Promise<Device> =>
    apiClient.post<Device>(`/api/v1/devices/${id}/assign-workstation`, request),
  provisionDevice: (id: string): Promise<DeviceProvisionResponse> =>
    apiClient.post<DeviceProvisionResponse>(`/api/v1/devices/${id}/provision`),
  rotateDeviceToken: (id: string): Promise<DeviceProvisionResponse> =>
    apiClient.post<DeviceProvisionResponse>(
      `/api/v1/devices/${id}/rotate-token`,
    ),
  rotateToken: (id: string): Promise<DeviceProvisionResponse> =>
    apiClient.post<DeviceProvisionResponse>(
      `/api/v1/devices/${id}/rotate-token`,
    ),
  revokeDeviceToken: (id: string): Promise<void> =>
    apiClient.post<void>(`/api/v1/devices/${id}/revoke-token`),
  revokeToken: (id: string): Promise<void> =>
    apiClient.post<void>(`/api/v1/devices/${id}/revoke-token`),
};
