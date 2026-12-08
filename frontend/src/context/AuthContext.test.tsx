import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { renderHook, act, waitFor } from '@testing-library/react';
import { AuthProvider } from './AuthContext';
import { useAuth } from './useAuth';
import { authApi } from '../api/auth';
import { ApiError, type User } from '../api/types';

const mockUserWithSingleScope: User = {
  id: 'u-1',
  username: 'supervisor.planta2',
  workerName: 'Supervisor Planta 2',
  roles: ['SUPERVISOR'],
  permissions: ['PLANTA_VER', 'MAQUINA_VER', 'MAQUINA_TRASLADAR'],
  scopes: [
    {
      id: 'sc-1',
      scopeType: 'PLANT',
      companyId: null,
      plantId: 'plant-02-id',
      areaId: null,
    },
  ],
};

const mockUserWithMultipleScopes: User = {
  id: 'u-admin',
  username: 'admin.demo',
  workerName: 'Administrador General',
  roles: ['ADMINISTRADOR'],
  permissions: [
    'PLANTA_VER',
    'PLANTA_GESTIONAR',
    'MAQUINA_VER',
    'MAQUINA_TRASLADAR',
    'USUARIO_VER',
    'USUARIO_GESTIONAR',
  ],
  scopes: [
    {
      id: 'sc-co',
      scopeType: 'COMPANY',
      companyId: 'company-01-id',
      plantId: null,
      areaId: null,
    },
    {
      id: 'sc-pl2',
      scopeType: 'PLANT',
      companyId: null,
      plantId: 'plant-02-id',
      areaId: null,
    },
  ],
};

describe('AuthContext and AuthProvider', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  const wrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => (
    <AuthProvider>{children}</AuthProvider>
  );

  it('bootstrap queries CSRF and session /auth/me on mount', async () => {
    const getCsrfSpy = vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    const getMeSpy = vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUserWithSingleScope,
    });

    const { result } = renderHook(() => useAuth(), { wrapper });

    expect(result.current.loading).toBe(true);

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    expect(getCsrfSpy).toHaveBeenCalled();
    expect(getMeSpy).toHaveBeenCalled();
    expect(result.current.authenticated).toBe(true);
    expect(result.current.user?.username).toBe('supervisor.planta2');
  });

  it('user without existing session starts unauthenticated after bootstrap', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockRejectedValue(
      new ApiError('Unauthenticated', 401),
    );

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    expect(result.current.authenticated).toBe(false);
    expect(result.current.user).toBeNull();
    expect(result.current.activeScope).toBeNull();
  });

  it('valid login updates AuthContext with user, roles, permissions and scopes', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockRejectedValue(
      new ApiError('Unauthenticated', 401),
    );
    const loginSpy = vi.spyOn(authApi, 'login').mockResolvedValue({
      user: mockUserWithMultipleScopes,
    });

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    await act(async () => {
      await result.current.login({
        username: 'admin.demo',
        password: 'ValidPassword123!',
      });
    });

    expect(loginSpy).toHaveBeenCalledWith({
      username: 'admin.demo',
      password: 'ValidPassword123!',
    });
    expect(result.current.authenticated).toBe(true);
    expect(result.current.user?.username).toBe('admin.demo');
    expect(result.current.roles).toContain('ADMINISTRADOR');
    expect(result.current.permissions).toContain('MAQUINA_TRASLADAR');
    expect(result.current.scopes).toHaveLength(2);
    expect(result.current.error).toBeNull();
  });

  it('invalid login throws ApiError and records error message', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockRejectedValue(
      new ApiError('Unauthenticated', 401),
    );
    vi.spyOn(authApi, 'login').mockRejectedValue(
      new ApiError('Bad credentials', 401, {
        title: 'Unauthorized',
        status: 401,
        detail: 'Credenciales inválidas',
        code: 'UNAUTHENTICATED',
      }),
    );

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    let errorThrown: unknown;
    await act(async () => {
      try {
        await result.current.login({
          username: 'wrong.user',
          password: 'WrongPassword!',
        });
      } catch (err) {
        errorThrown = err;
      }
    });

    expect(errorThrown).toBeDefined();
    expect(result.current.authenticated).toBe(false);
    expect(result.current.user).toBeNull();
    expect(result.current.error).toBe('Credenciales inválidas');
  });

  it('logout invokes authApi.logout and cleans local session state', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUserWithSingleScope,
    });
    const logoutSpy = vi.spyOn(authApi, 'logout').mockResolvedValue();

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.authenticated).toBe(true);
    });

    await act(async () => {
      await result.current.logout();
    });

    expect(logoutSpy).toHaveBeenCalledTimes(1);
    expect(result.current.authenticated).toBe(false);
    expect(result.current.user).toBeNull();
    expect(result.current.activeScope).toBeNull();
  });

  it('auto-selects single scope on session load or login', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUserWithSingleScope,
    });

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.authenticated).toBe(true);
    });

    expect(result.current.activeScope).toEqual(
      mockUserWithSingleScope.scopes[0],
    );
  });

  it('allows switching active scope only among authorized user scopes', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUserWithMultipleScopes,
    });

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.authenticated).toBe(true);
    });

    // Switch to authorized scope
    const targetScope = mockUserWithMultipleScopes.scopes[1];
    act(() => {
      result.current.setActiveScope(targetScope);
    });
    expect(result.current.activeScope).toEqual(targetScope);

    // Attempt to set an unauthorized forged scope
    act(() => {
      result.current.setActiveScope({
        id: 'unauthorized-forged-scope',
        scopeType: 'PLANT',
        companyId: null,
        plantId: 'forged-plant-id',
        areaId: null,
      });
    });
    // Should NOT have changed to the forged scope
    expect(result.current.activeScope).toEqual(targetScope);
  });

  it('permission helper functions verify granted permissions accurately', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUserWithSingleScope,
    });

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.authenticated).toBe(true);
    });

    expect(result.current.hasPermission('PLANTA_VER')).toBe(true);
    expect(result.current.hasPermission('MAQUINA_TRASLADAR')).toBe(true);
    expect(result.current.hasPermission('USUARIO_GESTIONAR')).toBe(false);

    expect(
      result.current.hasAnyPermission([
        'USUARIO_GESTIONAR',
        'MAQUINA_TRASLADAR',
      ]),
    ).toBe(true);
    expect(
      result.current.hasAnyPermission([
        'USUARIO_GESTIONAR',
        'SCOPE_ADMINISTRAR',
      ]),
    ).toBe(false);

    expect(
      result.current.hasAllPermissions(['PLANTA_VER', 'MAQUINA_TRASLADAR']),
    ).toBe(true);
    expect(
      result.current.hasAllPermissions(['PLANTA_VER', 'USUARIO_GESTIONAR']),
    ).toBe(false);

    expect(result.current.hasRole('SUPERVISOR')).toBe(true);
    expect(result.current.hasRole('ADMINISTRADOR')).toBe(false);
  });
});
