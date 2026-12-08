import { apiClient } from './client';
import type { Area, Plant, Workstation } from './types';

export const organizationApi = {
  getPlants: (): Promise<Plant[]> => apiClient.get<Plant[]>('/api/v1/plants'),
  getAreas: (): Promise<Area[]> => apiClient.get<Area[]>('/api/v1/areas'),
  getPlant: (id: string): Promise<Plant> =>
    apiClient.get<Plant>(`/api/v1/plants/${id}`),
  getPlantAreas: (plantId: string): Promise<Area[]> =>
    apiClient.get<Area[]>(`/api/v1/plants/${plantId}/areas`),
  getAreaWorkstations: (areaId: string): Promise<Workstation[]> =>
    apiClient.get<Workstation[]>(`/api/v1/areas/${areaId}/workstations`),
};
