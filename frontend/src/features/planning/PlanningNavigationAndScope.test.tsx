import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import App from '../../App';
import * as useAuthModule from '../../context/useAuth';
import type { User } from '../../api/types';

const supervisorPlantaUser: User = {
  id: 'u-sup',
  username: 'supervisor.planta2',
  workerName: 'Supervisor Planta 2',
  roles: ['SUPERVISOR'],
  permissions: ['PLANTA_VER', 'PROGRAMACION_VER', 'PROGRAMACION_CREAR'],
  scopes: [
    {
      id: 'sc-p2',
      scopeType: 'PLANT',
      companyId: 'comp-1',
      plantId: 'plant-2',
      areaId: null,
    },
  ],
};

const companyPlanningUser: User = {
  id: 'u-comp',
  username: 'planificador.central',
  workerName: 'Planificador Central',
  roles: ['PLANIFICADOR'],
  permissions: ['PLANTA_VER', 'PROGRAMACION_VER'],
  scopes: [
    {
      id: 'sc-comp',
      scopeType: 'COMPANY',
      companyId: 'comp-1',
      plantId: null,
      areaId: null,
    },
  ],
};

const areaOperatorUser: User = {
  id: 'u-carlos',
  username: 'operario.carlos',
  workerName: 'Carlos Operario',
  roles: ['OPERARIO'],
  permissions: ['PROGRAMACION_VER'],
  scopes: [
    {
      id: 'sc-area',
      scopeType: 'AREA',
      companyId: 'comp-1',
      plantId: 'plant-2',
      areaId: 'area-cnc',
    },
  ],
};

const plantUserWithoutPerm: User = {
  id: 'u-plant-no-perm',
  username: 'usuario.planta',
  workerName: 'Usuario Sin Permiso',
  roles: ['OPERARIO'],
  permissions: ['PLANTA_VER'],
  scopes: [
    {
      id: 'sc-p1',
      scopeType: 'PLANT',
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: null,
    },
  ],
};

const adminWithoutPlanningPerm: User = {
  id: 'u-admin-no-plan',
  username: 'admin.general',
  workerName: 'Administrador General',
  roles: ['ADMINISTRADOR'],
  permissions: ['PLANTA_VER', 'USUARIO_VER'],
  scopes: [
    {
      id: 'sc-admin',
      scopeType: 'COMPANY',
      companyId: 'comp-1',
      plantId: null,
      areaId: null,
    },
  ],
};

describe('Planning Navigation and Scope Authorization', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('1. PROGRAMACION_VER + PLANT scope shows Planificación navigation entry', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: supervisorPlantaUser,
      loading: false,
      authenticated: true,
      roles: ['SUPERVISOR'],
      permissions: supervisorPlantaUser.permissions,
      scopes: supervisorPlantaUser.scopes,
      activeScope: supervisorPlantaUser.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) =>
        supervisorPlantaUser.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => supervisorPlantaUser.roles.includes(r),
    });

    render(<App />);
    expect(screen.getByTestId('nav-planning')).toBeInTheDocument();
    expect(screen.getByTestId('nav-planning')).toHaveTextContent(
      'Planificación',
    );
  });

  it('2. PROGRAMACION_VER + COMPANY scope shows Planificación navigation entry', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: companyPlanningUser,
      loading: false,
      authenticated: true,
      roles: ['PLANIFICADOR'],
      permissions: companyPlanningUser.permissions,
      scopes: companyPlanningUser.scopes,
      activeScope: companyPlanningUser.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) => companyPlanningUser.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => companyPlanningUser.roles.includes(r),
    });

    render(<App />);
    expect(screen.getByTestId('nav-planning')).toBeInTheDocument();
  });

  it('3. PROGRAMACION_VER + AREA-only scope does NOT show Planificación navigation entry', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: areaOperatorUser,
      loading: false,
      authenticated: true,
      roles: ['OPERARIO'],
      permissions: areaOperatorUser.permissions,
      scopes: areaOperatorUser.scopes,
      activeScope: areaOperatorUser.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) => areaOperatorUser.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => areaOperatorUser.roles.includes(r),
    });

    render(<App />);
    expect(screen.queryByTestId('nav-planning')).not.toBeInTheDocument();
  });

  it('4. PLANT scope without PROGRAMACION_VER does NOT show Planificación navigation entry', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: plantUserWithoutPerm,
      loading: false,
      authenticated: true,
      roles: ['OPERARIO'],
      permissions: plantUserWithoutPerm.permissions,
      scopes: plantUserWithoutPerm.scopes,
      activeScope: plantUserWithoutPerm.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) =>
        plantUserWithoutPerm.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => plantUserWithoutPerm.roles.includes(r),
    });

    render(<App />);
    expect(screen.queryByTestId('nav-planning')).not.toBeInTheDocument();
  });

  it('5. ADMINISTRADOR role without PROGRAMACION_VER does NOT show Planificación (no role bypass)', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: adminWithoutPlanningPerm,
      loading: false,
      authenticated: true,
      roles: ['ADMINISTRADOR'],
      permissions: adminWithoutPlanningPerm.permissions,
      scopes: adminWithoutPlanningPerm.scopes,
      activeScope: adminWithoutPlanningPerm.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) =>
        adminWithoutPlanningPerm.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => adminWithoutPlanningPerm.roles.includes(r),
    });

    render(<App />);
    expect(screen.queryByTestId('nav-planning')).not.toBeInTheDocument();
  });

  it('6. Direct navigation to /planning with AREA-only shows local explanatory state', () => {
    window.history.pushState({}, '', '/planning');

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: areaOperatorUser,
      loading: false,
      authenticated: true,
      roles: ['OPERARIO'],
      permissions: areaOperatorUser.permissions,
      scopes: areaOperatorUser.scopes,
      activeScope: areaOperatorUser.scopes[0],
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) => areaOperatorUser.permissions.includes(p),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: (r: string) => areaOperatorUser.roles.includes(r),
    });

    render(<App />);
    expect(screen.getByTestId('planning-area-denied')).toBeInTheDocument();
    expect(
      screen.getByText(
        /La planificación administrativa requiere alcance de compañía o planta/i,
      ),
    ).toBeInTheDocument();
    expect(screen.queryByTestId('planning-board-page')).not.toBeInTheDocument();
  });
});
