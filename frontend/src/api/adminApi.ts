import { apiClient } from './client';
import type {
  Area,
  AreaStatus,
  AreaType,
  Machine,
  Plant,
  PlantStatus,
  ScopeType,
  UserDetail,
  Workstation,
  WorkstationStatus,
  WorkstationType,
} from './types';

export interface RoleCatalogItem {
  id: string;
  code: string;
  name: string;
  description?: string | null;
}

export interface AuditLogEntry {
  id: string;
  companyId: string;
  plantId: string | null;
  actorUserId: string | null;
  actorUsername: string;
  action: string;
  entityType: string;
  entityId: string;
  summary: string;
  metadata: Record<string, unknown>;
  occurredAt: string;
}

export interface AuditLogFilters {
  companyId?: string;
  plantId?: string;
  action?: string;
  entityType?: string;
  from?: string;
  to?: string;
  limit?: number;
}

export interface ShiftCatalogItem {
  id: string;
  companyId: string;
  code: string;
  name: string;
  startTime: string;
  endTime: string;
  active: boolean;
}

export interface CreateShiftRequest {
  companyId: string;
  code: string;
  name: string;
  startTime: string;
  endTime: string;
}

export interface CapabilityCatalogItem {
  id: string;
  code: string;
  name: string;
  description?: string | null;
}

export interface ResourceCapabilities {
  resourceId: string;
  resourceCode: string;
  capabilityCodes: string[];
}

export interface CreatePlantRequest {
  companyId: string;
  code: string;
  name: string;
  description?: string;
  location?: string;
  status?: PlantStatus;
}

export interface CreateAreaRequest {
  code: string;
  name: string;
  areaType: AreaType;
  status?: AreaStatus;
}

export interface CreateWorkstationRequest {
  areaId: string;
  code: string;
  name: string;
  workstationType: WorkstationType;
  status?: WorkstationStatus;
}

export interface CreateMachineRequest {
  companyId: string;
  code: string;
  name: string;
  machineType: string;
  manufacturer?: string;
  model?: string;
  serialNumber?: string;
}

export interface ScopeAssignmentItem {
  scopeType: ScopeType;
  companyId?: string | null;
  plantId?: string | null;
  areaId?: string | null;
}

export interface CreateUserRequest {
  companyId: string;
  workerId?: string | null;
  username: string;
  password: string;
  roleCodes: string[];
  status?: 'ACTIVE' | 'INACTIVE' | 'SUSPENDED';
  scopes?: ScopeAssignmentItem[];
}

export const adminApi = {
  getRoles: (): Promise<RoleCatalogItem[]> =>
    apiClient.get<RoleCatalogItem[]>('/api/v1/roles'),

  createUser: (request: CreateUserRequest): Promise<UserDetail> =>
    apiClient.post<UserDetail>('/api/v1/users', request),

  updateUserRoles: (userId: string, roleCodes: string[]): Promise<UserDetail> =>
    apiClient.put<UserDetail>(`/api/v1/users/${userId}/roles`, { roleCodes }),

  updateUserStatus: (
    userId: string,
    status: 'ACTIVE' | 'INACTIVE' | 'SUSPENDED',
  ): Promise<UserDetail> =>
    apiClient.patch<UserDetail>(`/api/v1/users/${userId}/status`, { status }),

  assignUserScopes: (
    userId: string,
    scopes: ScopeAssignmentItem[],
  ): Promise<UserDetail> =>
    apiClient.post<UserDetail>(`/api/v1/users/${userId}/scopes`, { scopes }),

  getAuditLogs: (filters: AuditLogFilters = {}): Promise<AuditLogEntry[]> => {
    const params = new URLSearchParams();
    if (filters.companyId) params.set('companyId', filters.companyId);
    if (filters.plantId) params.set('plantId', filters.plantId);
    if (filters.action) params.set('action', filters.action);
    if (filters.entityType) params.set('entityType', filters.entityType);
    if (filters.from) params.set('from', filters.from);
    if (filters.to) params.set('to', filters.to);
    if (typeof filters.limit === 'number') {
      params.set('limit', String(filters.limit));
    }
    const qs = params.toString();
    return apiClient.get<AuditLogEntry[]>(
      `/api/v1/audit-logs${qs ? `?${qs}` : ''}`,
    );
  },

  getShifts: (companyId?: string): Promise<ShiftCatalogItem[]> =>
    apiClient.get<ShiftCatalogItem[]>(
      `/api/v1/shifts${companyId ? `?companyId=${encodeURIComponent(companyId)}` : ''}`,
    ),

  createShift: (request: CreateShiftRequest): Promise<ShiftCatalogItem> =>
    apiClient.post<ShiftCatalogItem>('/api/v1/shifts', request),

  updateShiftStatus: (
    shiftId: string,
    active: boolean,
  ): Promise<ShiftCatalogItem> =>
    apiClient.patch<ShiftCatalogItem>(`/api/v1/shifts/${shiftId}/status`, {
      active,
    }),

  getAdminCapabilities: (): Promise<CapabilityCatalogItem[]> =>
    apiClient.get<CapabilityCatalogItem[]>('/api/v1/admin/capabilities'),

  assignMachineCapabilities: (
    machineId: string,
    capabilityCodes: string[],
  ): Promise<ResourceCapabilities> =>
    apiClient.put<ResourceCapabilities>(
      `/api/v1/machines/${machineId}/capabilities`,
      { capabilityCodes },
    ),

  getWorkstationCapabilities: (
    workstationId: string,
  ): Promise<ResourceCapabilities> =>
    apiClient.get<ResourceCapabilities>(
      `/api/v1/workstations/${workstationId}/capabilities`,
    ),

  assignWorkstationCapabilities: (
    workstationId: string,
    capabilityCodes: string[],
  ): Promise<ResourceCapabilities> =>
    apiClient.put<ResourceCapabilities>(
      `/api/v1/workstations/${workstationId}/capabilities`,
      { capabilityCodes },
    ),

  createPlant: (request: CreatePlantRequest): Promise<Plant> =>
    apiClient.post<Plant>('/api/v1/plants', request),

  createArea: (plantId: string, request: CreateAreaRequest): Promise<Area> =>
    apiClient.post<Area>(`/api/v1/plants/${plantId}/areas`, request),

  createWorkstation: (
    request: CreateWorkstationRequest,
  ): Promise<Workstation> =>
    apiClient.post<Workstation>('/api/v1/workstations', request),

  createMachine: (request: CreateMachineRequest): Promise<Machine> =>
    apiClient.post<Machine>('/api/v1/machines', request),
};
