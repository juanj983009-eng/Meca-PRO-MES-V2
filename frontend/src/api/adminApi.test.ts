import { describe, it, expect, beforeEach, vi } from 'vitest';
import { adminApi } from './adminApi';
import { apiClient } from './client';

describe('adminApi', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('calls GET /api/v1/roles for canonical read-only roles', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValueOnce([]);
    await adminApi.getRoles();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/roles');
  });

  it('calls PUT /api/v1/users/{id}/roles and PATCH /api/v1/users/{id}/status', async () => {
    const putSpy = vi.spyOn(apiClient, 'put').mockResolvedValueOnce({});
    const patchSpy = vi.spyOn(apiClient, 'patch').mockResolvedValueOnce({});

    await adminApi.updateUserRoles('u-1', ['CALIDAD']);
    expect(putSpy).toHaveBeenCalledWith('/api/v1/users/u-1/roles', {
      roleCodes: ['CALIDAD'],
    });

    await adminApi.updateUserStatus('u-1', 'INACTIVE');
    expect(patchSpy).toHaveBeenCalledWith('/api/v1/users/u-1/status', {
      status: 'INACTIVE',
    });
  });

  it('calls GET /api/v1/audit-logs with query filters and bounded limit', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValueOnce([]);
    await adminApi.getAuditLogs({
      plantId: 'pl-1',
      action: 'MACHINE_TRANSFERRED',
      limit: 50,
    });
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/audit-logs?plantId=pl-1&action=MACHINE_TRANSFERRED&limit=50',
    );
  });

  it('calls /api/v1/admin/capabilities without colliding with /api/v1/capabilities', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValueOnce([]);
    const putSpy = vi.spyOn(apiClient, 'put').mockResolvedValueOnce({});

    await adminApi.getAdminCapabilities();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/admin/capabilities');

    await adminApi.assignMachineCapabilities('m-1', ['TORNEADO_CNC']);
    expect(putSpy).toHaveBeenCalledWith('/api/v1/machines/m-1/capabilities', {
      capabilityCodes: ['TORNEADO_CNC'],
    });
  });

  it('calls POST /api/v1/users with optional initial scopes and POST /api/v1/users/{id}/scopes', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});

    await adminApi.createUser({
      companyId: 'cmp-1',
      username: 'nuevo.op',
      password: 'Password123!',
      roleCodes: ['OPERARIO'],
      scopes: [{ scopeType: 'PLANT', plantId: 'pl-1' }],
    });
    expect(postSpy).toHaveBeenCalledWith('/api/v1/users', {
      companyId: 'cmp-1',
      username: 'nuevo.op',
      password: 'Password123!',
      roleCodes: ['OPERARIO'],
      scopes: [{ scopeType: 'PLANT', plantId: 'pl-1' }],
    });

    await adminApi.assignUserScopes('u-2', [
      { scopeType: 'AREA', areaId: 'ar-1' },
    ]);
    expect(postSpy).toHaveBeenCalledWith('/api/v1/users/u-2/scopes', {
      scopes: [{ scopeType: 'AREA', areaId: 'ar-1' }],
    });
  });
});
