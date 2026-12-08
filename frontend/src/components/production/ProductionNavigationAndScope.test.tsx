import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import App from '../../App';
import { ProductionView } from './ProductionView';
import { authApi } from '../../api/auth';
import { organizationApi } from '../../api/organization';
import { productionApi } from '../../api/productionApi';
import { apiClient } from '../../api/client';
import * as useAuthModule from '../../context/useAuth';
import type { User } from '../../api/types';

const supervisorUser: User = {
  id: 'u-sup',
  username: 'supervisor.planta1',
  workerName: 'Supervisor Fabril',
  roles: ['SUPERVISOR'],
  permissions: [
    'PLANTA_VER',
    'MAQUINA_VER',
    'ORDEN_TRABAJO_VER',
    'ORDEN_TRABAJO_CREAR',
  ],
  scopes: [
    {
      id: 'sc-1',
      scopeType: 'PLANT',
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: null,
    },
  ],
};

const areaOperatorUser: User = {
  id: 'u-op',
  username: 'operario.torno',
  workerName: 'Operario Torno 1',
  roles: ['OPERARIO'],
  permissions: ['ORDEN_TRABAJO_VER'],
  scopes: [
    {
      id: 'sc-2',
      scopeType: 'AREA',
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: 'area-1',
    },
  ],
};

const adminWithoutProdUser: User = {
  id: 'u-admin-no-prod',
  username: 'admin.sin.prod',
  workerName: 'Admin Sin Produccion',
  roles: ['ADMINISTRADOR'],
  permissions: ['PLANTA_VER', 'USUARIO_VER'],
  scopes: [
    {
      id: 'sc-adm',
      scopeType: 'COMPANY',
      companyId: 'comp-1',
      plantId: null,
      areaId: null,
    },
  ],
};

const userWithoutProdPerm: User = {
  id: 'u-no-prod',
  username: 'user.no.prod',
  workerName: 'Usuario General',
  roles: ['OPERARIO'],
  permissions: ['PLANTA_VER'],
  scopes: [
    {
      id: 'sc-gen',
      scopeType: 'PLANT',
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: null,
    },
  ],
};

describe('Production Navigation, Scopes, CSRF and Phase 2 Non-Regression', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('31. AREA-only user viewing production sees Access Denied state', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: areaOperatorUser,
      loading: false,
      authenticated: true,
      roles: ['OPERARIO'],
      permissions: ['ORDEN_TRABAJO_VER'],
      scopes: areaOperatorUser.scopes,
      activeScope: areaOperatorUser.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: () => true,
      hasAnyPermission: () => true,
      hasAllPermissions: () => true,
      hasRole: () => false,
    });

    render(<ProductionView />);

    expect(screen.getByTestId('production-area-denied')).toBeInTheDocument();
    expect(
      screen.getByText(/Acceso Restringido en Scope de Área/i),
    ).toBeInTheDocument();
    expect(screen.getByTestId('production-area-denied')).toHaveTextContent(
      /En Fase 3, la administración de Órdenes de Trabajo y HPs requiere un scope fabril de nivel PLANTA o EMPRESA/i,
    );
  });

  it('32. CSRF client continues to automatically set X-XSRF-TOKEN on mutative calls', async () => {
    // Set document cookie
    document.cookie = 'XSRF-TOKEN=test-csrf-token-12345; path=/';

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ status: 'ok' }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }),
    );

    await apiClient.post('/api/v1/test-endpoint', { foo: 'bar' });

    expect(fetchSpy).toHaveBeenCalled();
    const requestHeaders = fetchSpy.mock.calls[0][1]?.headers as Headers;
    expect(requestHeaders.get('X-XSRF-TOKEN')).toBe('test-csrf-token-12345');
  });

  it('33. main navigation allows navigating between Dashboard, Phase 2 sections and Production', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({ user: supervisorUser });
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([]);
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue([]);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('nav-production')).toBeInTheDocument();
    });

    // Verify Phase 2 sections are present
    expect(screen.getByTestId('nav-organization')).toBeInTheDocument();
    expect(screen.getByTestId('nav-resources')).toBeInTheDocument();
    expect(screen.getByTestId('nav-dashboard')).toBeInTheDocument();

    // Click Producción tab
    fireEvent.click(screen.getByTestId('nav-production'));

    // Production view is mounted
    await waitFor(() => {
      expect(screen.getByTestId('production-view')).toBeInTheDocument();
      expect(screen.getByTestId('work-order-list-page')).toBeInTheDocument();
    });
  });

  it('35. Phase 2 organization and resources views remain functional without regression', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({ user: supervisorUser });
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([
      {
        id: 'p-1',
        companyId: 'c-1',
        code: 'PL-01',
        name: 'Planta Principal',
        status: 'ACTIVA',
      },
    ]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue([]);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('nav-organization')).toBeInTheDocument();
    });

    // Click Organización
    fireEvent.click(screen.getByTestId('nav-organization'));

    await waitFor(() => {
      expect(screen.getByTestId('organization-view')).toBeInTheDocument();
    });

    expect(screen.getByText('Planta Principal')).toBeInTheDocument();
  });

  it('shows production navigation when user has ORDEN_TRABAJO_VER permission', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({ user: supervisorUser });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('nav-production')).toBeInTheDocument();
    });
  });

  it('hides production navigation when user lacks ORDEN_TRABAJO_VER permission', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({ user: userWithoutProdPerm });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('main-navigation')).toBeInTheDocument();
    });

    expect(screen.queryByTestId('nav-production')).not.toBeInTheDocument();
  });

  it('hides production navigation when user has role ADMINISTRADOR but lacks ORDEN_TRABAJO_VER (no role bypass)', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: adminWithoutProdUser,
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('main-navigation')).toBeInTheDocument();
    });

    // Production tab is hidden because user lacks ORDEN_TRABAJO_VER
    expect(screen.queryByTestId('nav-production')).not.toBeInTheDocument();
    // But other admin-permitted sections do render
    expect(screen.getByTestId('nav-organization')).toBeInTheDocument();
  });
});
