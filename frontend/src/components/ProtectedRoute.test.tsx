import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { ProtectedRoute } from './ProtectedRoute';
import * as useAuthModule from '../context/useAuth';

describe('ProtectedRoute Component', () => {
  it('shows loading indicator when session is initializing', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: true,
      authenticated: false,
      user: null,
      roles: [],
      permissions: [],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: vi.fn(),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(
      <ProtectedRoute>
        <div>Contenido Secreto</div>
      </ProtectedRoute>,
    );

    expect(screen.getByTestId('protected-route-loading')).toBeInTheDocument();
    expect(screen.getByText('Cargando sesión...')).toBeInTheDocument();
    expect(screen.queryByText('Contenido Secreto')).not.toBeInTheDocument();
  });

  it('blocks anonymous users and displays unauthenticated fallback', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: false,
      user: null,
      roles: [],
      permissions: [],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: vi.fn(),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(
      <ProtectedRoute
        unauthenticatedFallback={<div>Por favor inicie sesión primero</div>}
      >
        <div>Contenido Secreto</div>
      </ProtectedRoute>,
    );

    expect(
      screen.getByText('Por favor inicie sesión primero'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Contenido Secreto')).not.toBeInTheDocument();
  });

  it('blocks authenticated user without required permission with access denied banner', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: null,
      roles: ['OPERARIO'],
      permissions: ['ORDEN_VER'],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (perm) => perm === 'ORDEN_VER',
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(
      <ProtectedRoute requiredPermission="MAQUINA_TRASLADAR">
        <div>Panel de Traslado</div>
      </ProtectedRoute>,
    );

    expect(screen.getByTestId('protected-route-denied')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(screen.getByText(/Acceso denegado/i)).toBeInTheDocument();
    expect(screen.queryByText('Panel de Traslado')).not.toBeInTheDocument();
  });

  it('renders children when authenticated and has required permission', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: null,
      roles: ['SUPERVISOR'],
      permissions: ['MAQUINA_TRASLADAR'],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (perm) => perm === 'MAQUINA_TRASLADAR',
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(
      <ProtectedRoute requiredPermission="MAQUINA_TRASLADAR">
        <div>Panel de Traslado</div>
      </ProtectedRoute>,
    );

    expect(screen.getByText('Panel de Traslado')).toBeInTheDocument();
    expect(
      screen.queryByTestId('protected-route-denied'),
    ).not.toBeInTheDocument();
  });
});
