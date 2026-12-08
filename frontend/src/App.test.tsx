import { describe, it, expect, beforeEach, vi } from 'vitest';
import { act, render, screen, waitFor } from '@testing-library/react';
import App from './App';
import { authApi } from './api/auth';
import { ApiError, type User } from './api/types';

const mockUser: User = {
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
      plantId: 'PL-02',
      areaId: null,
    },
  ],
};

describe('App Root Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('explica la espera cuando el servidor tarda en iniciar', () => {
    vi.useFakeTimers();
    vi.spyOn(authApi, 'getCsrf').mockReturnValue(new Promise(() => {}));
    const view = render(<App />);
    act(() => vi.advanceTimersByTime(12000));
    expect(screen.getByText(/servidor.*iniciar/i)).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: /reintentar/i }),
    ).toBeInTheDocument();
    view.unmount();
    vi.useRealTimers();
  });

  it('renders login form when user is not authenticated', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockRejectedValue(
      new ApiError('Unauthenticated', 401),
    );

    render(<App />);

    expect(screen.getByTestId('app-loading')).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByTestId('login-form')).toBeInTheDocument();
    });

    expect(
      screen.getByRole('heading', { name: /Iniciar Sesión — MES/i }),
    ).toBeInTheDocument();
  });

  it('renders authenticated dashboard and navbar when user is authenticated', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: mockUser,
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('navbar')).toBeInTheDocument();
    });

    expect(
      screen.getByRole('heading', {
        name: /Resumen de operaciones/i,
      }),
    ).toBeInTheDocument();
    expect(screen.getByTestId('active-scope-banner')).toBeInTheDocument();
    expect(
      screen.getByText(/Bienvenido, Supervisor Planta 2/i),
    ).toBeInTheDocument();
    expect(screen.getByTestId('logout-button')).toBeInTheDocument();
  });

  it('renders Almacén nav button when user has ALMACEN_VER', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: {
        ...mockUser,
        roles: ['ALMACEN'],
        permissions: ['ALMACEN_VER'],
      },
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('nav-warehouse')).toBeInTheDocument();
    });
    expect(screen.getByTestId('nav-warehouse')).toHaveTextContent('Almacén');
  });

  it('does NOT render Almacén nav button when user lacks ALMACEN_VER (e.g. OPERARIO)', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: {
        ...mockUser,
        roles: ['OPERARIO'],
        permissions: ['EJECUCION_VER'],
      },
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('nav-operator')).toBeInTheDocument();
    });
    expect(screen.queryByTestId('nav-warehouse')).not.toBeInTheDocument();
  });

  it('does NOT render Almacén nav button for ADMINISTRADOR when lacking warehouse permissions (no role bypass)', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: {
        ...mockUser,
        roles: ['ADMINISTRADOR'],
        permissions: ['USUARIO_VER', 'PLANTA_VER'],
      },
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('navbar')).toBeInTheDocument();
    });
    expect(screen.queryByTestId('nav-warehouse')).not.toBeInTheDocument();
  });

  it('does NOT render Almacén nav button for ADMINISTRADOR with warehouse permissions when scope is AREA-only', async () => {
    vi.spyOn(authApi, 'getCsrf').mockResolvedValue({
      token: 'csrf-123',
      headerName: 'X-XSRF-TOKEN',
      parameterName: '_csrf',
    });
    vi.spyOn(authApi, 'getMe').mockResolvedValue({
      user: {
        ...mockUser,
        roles: ['ADMINISTRADOR'],
        permissions: ['ALMACEN_VER', 'ITEM_GESTIONAR', 'ALMACEN_GESTIONAR'],
        scopes: [
          {
            id: 'sc-area-only',
            scopeType: 'AREA',
            companyId: null,
            plantId: 'PL-02',
            areaId: 'area-1',
          },
        ],
      },
    });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByTestId('navbar')).toBeInTheDocument();
    });
    expect(screen.queryByTestId('nav-warehouse')).not.toBeInTheDocument();
  });
});
