import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { ScopeSelector } from './ScopeSelector';
import * as useAuthModule from '../context/useAuth';
import type { UserScope } from '../api/types';

describe('ScopeSelector Component', () => {
  it('renders empty message when user has no scopes', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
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

    render(<ScopeSelector />);
    expect(screen.getByTestId('scope-selector-empty')).toBeInTheDocument();
    expect(screen.getByText('Sin scopes asignados')).toBeInTheDocument();
  });

  it('renders single scope label when exactly one scope is available', () => {
    const singleScope: UserScope = {
      id: 'sc-1',
      scopeType: 'PLANT',
      companyId: null,
      plantId: 'PL-02',
      areaId: null,
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: null,
      roles: [],
      permissions: [],
      scopes: [singleScope],
      activeScope: singleScope,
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

    render(<ScopeSelector />);
    expect(screen.getByTestId('scope-selector-single')).toBeInTheDocument();
    expect(
      screen.getByText(/Scope Activo: Planta \(PL-02\)/i),
    ).toBeInTheDocument();
  });

  it('renders select dropdown with all authorized scopes for multi-scope users and handles change', () => {
    const scope1: UserScope = {
      id: 'sc-co',
      scopeType: 'COMPANY',
      companyId: 'CMP-MECA-01',
      plantId: null,
      areaId: null,
    };
    const scope2: UserScope = {
      id: 'sc-pl2',
      scopeType: 'PLANT',
      companyId: null,
      plantId: 'PL-02',
      areaId: null,
    };

    const setActiveScopeMock = vi.fn();

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: null,
      roles: [],
      permissions: [],
      scopes: [scope1, scope2],
      activeScope: scope1,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: setActiveScopeMock,
      hasPermission: vi.fn(),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(<ScopeSelector />);
    expect(screen.getByTestId('scope-selector')).toBeInTheDocument();

    const select = screen.getByTestId(
      'active-scope-select',
    ) as HTMLSelectElement;
    expect(select).toBeInTheDocument();
    expect(select.children.length).toBe(3); // placeholder + 2 options

    fireEvent.change(select, { target: { value: 'sc-pl2' } });
    expect(setActiveScopeMock).toHaveBeenCalledWith(scope2);
  });
});
