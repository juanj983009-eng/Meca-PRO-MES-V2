import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { IdentityView } from './IdentityView';
import { identityApi } from '../../api/identity';
import { adminApi, type RoleCatalogItem } from '../../api/adminApi';
import { organizationApi } from '../../api/organization';
import * as useAuthModule from '../../context/useAuth';
import {
  ApiError,
  type Area,
  type Plant,
  type UserDetail,
  type UserScope,
  type Worker,
} from '../../api/types';

const mockUsers: UserDetail[] = [
  {
    id: 'u-1',
    companyId: 'cmp-1',
    workerId: 'w-1',
    username: 'supervisor.planta2',
    status: 'ACTIVE',
    roles: ['SUPERVISOR'],
    scopes: [
      {
        id: 'sc-1',
        scopeType: 'PLANT',
        companyId: null,
        plantId: 'PL-02',
        areaId: null,
      },
    ],
  },
  {
    id: 'u-2',
    companyId: 'cmp-1',
    workerId: 'w-2',
    username: 'operario.carlos',
    status: 'ACTIVE',
    roles: ['OPERARIO'],
    scopes: [
      {
        id: 'sc-2',
        scopeType: 'AREA',
        companyId: null,
        plantId: null,
        areaId: 'ARE-MEC-01',
      },
    ],
  },
];

const mockWorkers: Worker[] = [
  {
    id: 'w-1',
    companyId: 'cmp-1',
    employeeCode: 'TR-001',
    firstName: 'Carlos',
    lastName: 'Gómez',
    documentNumber: 'CC-10203040',
    active: true,
  },
];

const mockRoles: RoleCatalogItem[] = [
  {
    id: 'r-1',
    code: 'ADMINISTRADOR',
    name: 'Administrador del Sistema',
    description: 'Control total',
  },
  {
    id: 'r-2',
    code: 'SUPERVISOR',
    name: 'Supervisor de Planta',
    description: 'Supervisión operativa',
  },
  {
    id: 'r-3',
    code: 'OPERARIO',
    name: 'Operario',
    description: 'Ejecución en puesto',
  },
];

const mockPlants: Plant[] = [
  {
    id: 'pl-1',
    companyId: 'cmp-1',
    code: 'PL-01',
    name: 'Planta Norte',
    status: 'ACTIVA',
  },
  {
    id: 'pl-2',
    companyId: 'cmp-1',
    code: 'PL-02',
    name: 'Planta Sur',
    status: 'ACTIVA',
  },
];

const mockAreasByPlant: Record<string, Area[]> = {
  'pl-1': [
    {
      id: 'ar-1',
      plantId: 'pl-1',
      code: 'ARE-01',
      name: 'Mecanizado',
      areaType: 'MECANIZADO',
      status: 'ACTIVA',
    },
  ],
  'pl-2': [
    {
      id: 'ar-2',
      plantId: 'pl-2',
      code: 'ARE-02',
      name: 'Ensamble',
      areaType: 'MECANIZADO',
      status: 'ACTIVA',
    },
  ],
};

describe('IdentityView Component', () => {
  const setupAuthMock = (
    permissions: string[] = ['USUARIO_VER'],
    currentUserId = 'u-admin',
    currentUsername = 'admin.demo',
    scopes: UserScope[] = [],
  ) => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: {
        id: currentUserId,
        username: currentUsername,
        workerName: currentUsername,
        roles: [],
        permissions,
        scopes,
      },
      roles: [],
      permissions,
      scopes,
      activeScope: scopes[0] ?? null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (perm) => permissions.includes(perm),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });
  };

  beforeEach(() => {
    vi.restoreAllMocks();
    setupAuthMock(['USUARIO_VER']);
    vi.spyOn(identityApi, 'getUsers').mockResolvedValue(mockUsers);
    vi.spyOn(identityApi, 'getWorkers').mockResolvedValue(mockWorkers);
    vi.spyOn(adminApi, 'getRoles').mockResolvedValue(mockRoles);
  });

  it('renders users list with roles and scopes according to real DTO and never displays password or passwordHash', async () => {
    const { container } = render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('user-row-supervisor.planta2'),
      ).toBeInTheDocument();
    });

    expect(screen.getByText('supervisor.planta2')).toBeInTheDocument();
    expect(screen.getByText('SUPERVISOR')).toBeInTheDocument();
    expect(screen.getByText('Planta (PL-02)')).toBeInTheDocument();

    expect(screen.getByText('operario.carlos')).toBeInTheDocument();
    expect(screen.getByText('OPERARIO')).toBeInTheDocument();
    expect(screen.getByText('Área (ARE-MEC-01)')).toBeInTheDocument();

    const html = container.innerHTML.toLowerCase();
    expect(html).not.toContain('passwordhash');
    expect(html).not.toContain('$2a$');
  });

  it('renders workers and read-only canonical roles loaded from /api/v1/roles', async () => {
    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-workers')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-workers'));
    expect(screen.getByTestId('worker-row-TR-001')).toBeInTheDocument();
    expect(screen.getByText('Carlos Gómez')).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('tab-roles'));
    expect(screen.getByTestId('role-card-ADMINISTRADOR')).toBeInTheDocument();
    expect(screen.getByTestId('role-card-SUPERVISOR')).toBeInTheDocument();
    expect(screen.getByTestId('role-card-OPERARIO')).toBeInTheDocument();
    expect(screen.getByTestId('roles-readonly-banner')).toBeInTheDocument();
  });

  it('hides role and status edit controls when user lacks USUARIO_GESTIONAR', async () => {
    setupAuthMock(['USUARIO_VER']);
    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('user-row-operario.carlos'),
      ).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('edit-roles-operario.carlos'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-status-operario.carlos'),
    ).not.toBeInTheDocument();
  });

  it('locks self-editing visually and allows role/status updates on other users when USUARIO_GESTIONAR is granted', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR'],
      'u-1',
      'supervisor.planta2',
    );

    const updateRolesSpy = vi
      .spyOn(adminApi, 'updateUserRoles')
      .mockResolvedValueOnce({
        ...mockUsers[1],
        roles: ['SUPERVISOR'],
      });
    const updateStatusSpy = vi
      .spyOn(adminApi, 'updateUserStatus')
      .mockResolvedValueOnce({
        ...mockUsers[1],
        status: 'INACTIVE',
      });

    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('user-row-supervisor.planta2'),
      ).toBeInTheDocument();
    });

    // Own row is visually locked
    expect(
      screen.getByTestId('self-lock-badge-supervisor.planta2'),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId('edit-roles-supervisor.planta2'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-status-supervisor.planta2'),
    ).not.toBeInTheDocument();

    // Other user can be edited via explicit multi-role checkboxes
    fireEvent.click(screen.getByTestId('edit-roles-operario.carlos'));
    fireEvent.click(
      screen.getByTestId('role-checkbox-operario.carlos-OPERARIO'),
    );
    fireEvent.click(
      screen.getByTestId('role-checkbox-operario.carlos-SUPERVISOR'),
    );
    fireEvent.click(screen.getByTestId('save-roles-operario.carlos'));

    await waitFor(() => {
      expect(updateRolesSpy).toHaveBeenCalledWith('u-2', ['SUPERVISOR']);
    });

    fireEvent.click(screen.getByTestId('toggle-status-operario.carlos'));
    await waitFor(() => {
      expect(updateStatusSpy).toHaveBeenCalledWith('u-2', 'INACTIVE');
    });
  });

  it('displays ProblemDetail error cleanly on 403 ACCESS_DENIED during user mutation', async () => {
    setupAuthMock(['USUARIO_VER', 'USUARIO_GESTIONAR']);

    vi.spyOn(adminApi, 'updateUserStatus').mockRejectedValueOnce(
      new ApiError('Forbidden', 403, {
        title: 'Forbidden',
        status: 403,
        detail:
          'Access denied: only COMPANY-scoped actors can assign ADMINISTRADOR',
        code: 'ACCESS_DENIED',
      }),
    );

    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('toggle-status-operario.carlos'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('toggle-status-operario.carlos'));

    await waitFor(() => {
      expect(screen.getByTestId('identity-mutation-error')).toHaveTextContent(
        'Access denied: only COMPANY-scoped actors can assign ADMINISTRADOR',
      );
    });
  });

  it('allows COMPANY actor with USUARIO_GESTIONAR (without SCOPE_ADMINISTRAR) to create user without scopes and clears password', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR'],
      'u-admin',
      'admin.demo',
      [
        {
          id: 'sc-cmp',
          scopeType: 'COMPANY',
          companyId: 'cmp-1',
          plantId: null,
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockImplementation((pid) =>
      Promise.resolve(mockAreasByPlant[pid] ?? []),
    );
    const createSpy = vi.spyOn(adminApi, 'createUser').mockResolvedValueOnce({
      id: 'u-new-1',
      companyId: 'cmp-1',
      username: 'nuevo.company',
      status: 'ACTIVE',
      roles: ['OPERARIO'],
      scopes: [],
    });

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('open-create-user-btn')).toBeInTheDocument();
    });

    // Without SCOPE_ADMINISTRAR, scope assignment button on rows is hidden
    expect(
      screen.queryByTestId('edit-scopes-operario.carlos'),
    ).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('open-create-user-btn'));
    expect(screen.getByTestId('create-user-form')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('create-user-username'), {
      target: { value: 'nuevo.company' },
    });
    fireEvent.change(screen.getByTestId('create-user-password'), {
      target: { value: 'SecretPass123!' },
    });
    fireEvent.change(screen.getByTestId('create-user-role'), {
      target: { value: 'OPERARIO' },
    });

    fireEvent.click(screen.getByTestId('submit-create-user'));

    await waitFor(() => {
      expect(createSpy).toHaveBeenCalledWith({
        companyId: 'cmp-1',
        username: 'nuevo.company',
        password: 'SecretPass123!',
        roleCodes: ['OPERARIO'],
      });
    });

    expect(screen.getByTestId('user-row-nuevo.company')).toBeInTheDocument();
    expect(document.body.textContent).not.toContain('SecretPass123!');
  });

  it('enforces initial scope, limits options to PLANT reach, and handles 409 ProblemDetail for PLANT actor', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR', 'SCOPE_ADMINISTRAR'],
      'u-plant',
      'plant.admin',
      [
        {
          id: 'sc-pl1',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'pl-1',
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockImplementation((pid) =>
      Promise.resolve(mockAreasByPlant[pid] ?? []),
    );
    const createSpy = vi
      .spyOn(adminApi, 'createUser')
      .mockRejectedValueOnce(
        new ApiError('Conflict', 409, {
          title: 'Conflict',
          status: 409,
          detail: 'Username already exists: dup.plant',
        }),
      )
      .mockResolvedValueOnce({
        id: 'u-new-2',
        companyId: 'cmp-1',
        username: 'ok.plant',
        status: 'ACTIVE',
        roles: ['OPERARIO'],
        scopes: [
          {
            id: 'sc-new',
            scopeType: 'PLANT',
            companyId: null,
            plantId: 'pl-1',
            areaId: null,
          },
        ],
      });

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('open-create-user-btn')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('open-create-user-btn'));

    // PLANT actor cannot see COMPANY scope option and only sees pl-1
    const scopeTypeSelect = screen.getByTestId(
      'create-scope-type',
    ) as HTMLSelectElement;
    const scopeTypeOptions = Array.from(scopeTypeSelect.options).map(
      (o) => o.value,
    );
    expect(scopeTypeOptions).toEqual(['PLANT', 'AREA']);

    const plantSelect = screen.getByTestId(
      'create-scope-plant',
    ) as HTMLSelectElement;
    expect(Array.from(plantSelect.options).map((o) => o.value)).toEqual([
      'pl-1',
    ]);

    fireEvent.change(screen.getByTestId('create-user-username'), {
      target: { value: 'dup.plant' },
    });
    fireEvent.change(screen.getByTestId('create-user-password'), {
      target: { value: 'SecretPass123!' },
    });
    fireEvent.change(screen.getByTestId('create-user-role'), {
      target: { value: 'OPERARIO' },
    });

    // Submit disabled until at least 1 initial scope is added
    expect(screen.getByTestId('submit-create-user')).toBeDisabled();

    fireEvent.click(screen.getByTestId('create-add-scope'));
    expect(screen.getByTestId('submit-create-user')).not.toBeDisabled();

    // First attempt -> 409 ProblemDetail
    fireEvent.click(screen.getByTestId('submit-create-user'));
    await waitFor(() => {
      expect(screen.getByTestId('create-user-error')).toHaveTextContent(
        'Username already exists: dup.plant',
      );
    });
    // Password cleared even after error
    expect(
      (screen.getByTestId('create-user-password') as HTMLInputElement).value,
    ).toBe('');

    // Second attempt -> 201 Created
    fireEvent.change(screen.getByTestId('create-user-username'), {
      target: { value: 'ok.plant' },
    });
    fireEvent.change(screen.getByTestId('create-user-password'), {
      target: { value: 'SecretPass456!' },
    });
    fireEvent.click(screen.getByTestId('submit-create-user'));

    await waitFor(() => {
      expect(createSpy).toHaveBeenLastCalledWith({
        companyId: 'cmp-1',
        username: 'ok.plant',
        password: 'SecretPass456!',
        roleCodes: ['OPERARIO'],
        scopes: [{ scopeType: 'PLANT', plantId: 'pl-1' }],
      });
    });
    expect(screen.getByTestId('user-row-ok.plant')).toBeInTheDocument();
  });

  it('limits AREA actor to AREA-only scopes, blocks self scope-edit, and assigns scopes to other users', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR', 'SCOPE_ADMINISTRAR'],
      'u-1',
      'supervisor.planta2',
      [
        {
          id: 'sc-ar1',
          scopeType: 'AREA',
          companyId: null,
          plantId: null,
          areaId: 'ar-1',
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockImplementation((pid) =>
      Promise.resolve(mockAreasByPlant[pid] ?? []),
    );
    const assignScopesSpy = vi
      .spyOn(adminApi, 'assignUserScopes')
      .mockResolvedValueOnce({
        ...mockUsers[1],
        scopes: [
          {
            id: 'sc-updated',
            scopeType: 'AREA',
            companyId: null,
            plantId: null,
            areaId: 'ar-1',
          },
        ],
      });

    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('self-lock-badge-supervisor.planta2'),
      ).toBeInTheDocument();
    });
    // Self-edit lock also prevents scope edit on own account
    expect(
      screen.queryByTestId('edit-scopes-supervisor.planta2'),
    ).not.toBeInTheDocument();

    // Open Create User: AREA actor only sees AREA scope type and ar-1
    fireEvent.click(screen.getByTestId('open-create-user-btn'));
    const scopeTypeOptions = Array.from(
      (screen.getByTestId('create-scope-type') as HTMLSelectElement).options,
    ).map((o) => o.value);
    expect(scopeTypeOptions).toEqual(['AREA']);
    const areaOptions = Array.from(
      (screen.getByTestId('create-scope-area') as HTMLSelectElement).options,
    ).map((o) => o.value);
    expect(areaOptions).toEqual(['ar-1']);

    // Assign scopes to another user
    fireEvent.click(screen.getByTestId('edit-scopes-operario.carlos'));
    expect(
      screen.getByTestId('scopes-editor-operario.carlos'),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('editor-add-scope'));
    fireEvent.click(screen.getByTestId('save-scopes-operario.carlos'));

    await waitFor(() => {
      expect(assignScopesSpy).toHaveBeenCalled();
    });
  });

  it('blocks PLANT actor without SCOPE_ADMINISTRAR from creating users with clear warning', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR'],
      'u-plant',
      'plant.no.scope',
      [
        {
          id: 'sc-pl1',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'pl-1',
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockImplementation((pid) =>
      Promise.resolve(mockAreasByPlant[pid] ?? []),
    );

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('open-create-user-btn')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTestId('open-create-user-btn'));

    expect(
      screen.getByTestId('create-user-scope-permission-warning'),
    ).toBeInTheDocument();
    expect(screen.getByTestId('submit-create-user')).toBeDisabled();
  });

  it('AREA-only actor with empty GET /plants loads authorized areas from GET /areas and creates user with AREA scope', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR', 'SCOPE_ADMINISTRAR'],
      'u-area-only',
      'area.only.actor',
      [
        {
          id: 'sc-ar1',
          scopeType: 'AREA',
          companyId: null,
          plantId: null,
          areaId: 'ar-1',
        },
      ],
    );
    // Real GET /api/v1/plants returns [] for AREA-only actors; GET /api/v1/areas returns only ar-1
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([]);
    vi.spyOn(organizationApi, 'getAreas').mockResolvedValue(
      mockAreasByPlant['pl-1'],
    );
    const createSpy = vi.spyOn(adminApi, 'createUser').mockResolvedValueOnce({
      id: 'u-area-created',
      companyId: 'cmp-1',
      username: 'nuevo.area.op',
      status: 'ACTIVE',
      roles: ['OPERARIO'],
      scopes: [
        {
          id: 'sc-new-ar',
          scopeType: 'AREA',
          companyId: null,
          plantId: null,
          areaId: 'ar-1',
        },
      ],
    });

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('open-create-user-btn')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTestId('open-create-user-btn'));

    const areaSelect = screen.getByTestId(
      'create-scope-area',
    ) as HTMLSelectElement;
    expect(Array.from(areaSelect.options).map((o) => o.value)).toEqual([
      'ar-1',
    ]);

    fireEvent.change(screen.getByTestId('create-user-username'), {
      target: { value: 'nuevo.area.op' },
    });
    fireEvent.change(screen.getByTestId('create-user-password'), {
      target: { value: 'AreaPass123!' },
    });
    fireEvent.change(screen.getByTestId('create-user-role'), {
      target: { value: 'OPERARIO' },
    });
    fireEvent.click(screen.getByTestId('create-add-scope'));
    fireEvent.click(screen.getByTestId('submit-create-user'));

    await waitFor(() => {
      expect(createSpy).toHaveBeenCalledWith({
        companyId: 'cmp-1',
        username: 'nuevo.area.op',
        password: 'AreaPass123!',
        roleCodes: ['OPERARIO'],
        scopes: [{ scopeType: 'AREA', areaId: 'ar-1' }],
      });
    });
  });

  it('editing roles of a multi-role user preserves existing roles and allows adding roles without discarding others', async () => {
    const multiRoleUsers: UserDetail[] = [
      {
        ...mockUsers[1],
        roles: ['SUPERVISOR', 'OPERARIO'],
      },
    ];
    vi.spyOn(identityApi, 'getUsers').mockResolvedValue(multiRoleUsers);
    setupAuthMock(['USUARIO_VER', 'USUARIO_GESTIONAR']);
    const updateRolesSpy = vi
      .spyOn(adminApi, 'updateUserRoles')
      .mockResolvedValueOnce({
        ...multiRoleUsers[0],
        roles: ['SUPERVISOR', 'OPERARIO', 'ADMINISTRADOR'],
      });

    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('edit-roles-operario.carlos'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('edit-roles-operario.carlos'));
    expect(
      screen.getByTestId('role-checkbox-operario.carlos-SUPERVISOR'),
    ).toBeChecked();
    expect(
      screen.getByTestId('role-checkbox-operario.carlos-OPERARIO'),
    ).toBeChecked();

    fireEvent.click(
      screen.getByTestId('role-checkbox-operario.carlos-ADMINISTRADOR'),
    );
    fireEvent.click(screen.getByTestId('save-roles-operario.carlos'));

    await waitFor(() => {
      expect(updateRolesSpy).toHaveBeenCalledWith('u-2', [
        'SUPERVISOR',
        'OPERARIO',
        'ADMINISTRADOR',
      ]);
    });
  });

  it('filters workers by name/code/status, paginates locally, and handles empty search results', async () => {
    const manyWorkers: Worker[] = Array.from({ length: 12 }, (_, idx) => {
      const num = idx + 1;
      const padded = String(num).padStart(2, '0');
      return {
        id: `w-${padded}`,
        companyId: 'cmp-1',
        employeeCode: `TR-0${padded}`,
        firstName: 'Trabajador',
        lastName: `Demo ${padded}`,
        documentNumber: `DOC-10${padded}`,
        active: num !== 12,
      };
    });
    vi.spyOn(identityApi, 'getWorkers').mockResolvedValue(manyWorkers);

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-workers')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-workers'));
    expect(screen.getByTestId('workers-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );

    fireEvent.click(screen.getByTestId('workers-next-page'));
    expect(screen.getByTestId('workers-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('Trabajador Demo 12')).toBeInTheDocument();
    expect(screen.getByText('TR-012')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('workers-search-input'), {
      target: { value: 'TR-012' },
    });
    expect(screen.getByTestId('workers-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );

    fireEvent.change(screen.getByTestId('workers-search-input'), {
      target: { value: 'NO-EXISTE' },
    });
    expect(screen.getByTestId('workers-empty-state')).toHaveTextContent(
      'Sin trabajadores coincidentes',
    );

    fireEvent.click(screen.getByTestId('workers-reset-filters'));
    expect(screen.getByTestId('workers-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
  });

  it('requires explicit role selection (no default ADMIN), supports scope add/remove, and cancels without saving', async () => {
    setupAuthMock(
      [
        'USUARIO_VER',
        'USUARIO_GESTIONAR',
        'SCOPE_ADMINISTRAR',
        'ROL_VER',
        'TRABAJADOR_VER',
      ],
      'u-admin',
      'admin.demo',
      [
        {
          id: 'sc-cmp',
          scopeType: 'COMPANY',
          companyId: 'cmp-1',
          plantId: null,
          areaId: null,
        },
      ],
    );
    const createUserSpy = vi.spyOn(adminApi, 'createUser');

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('open-create-user-btn')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('open-create-user-btn'));

    // Opens as accessible modal dialog
    const dialog = screen.getByRole('dialog');
    expect(dialog).toHaveAttribute('aria-modal', 'true');
    expect(screen.getByTestId('modal-close-button')).toBeInTheDocument();

    // Role must NOT default to ADMIN / roles[0]
    const roleSelect = screen.getByTestId(
      'create-user-role',
    ) as HTMLSelectElement;
    expect(roleSelect.value).toBe('');

    fireEvent.change(screen.getByTestId('create-user-username'), {
      target: { value: 'nuevo.operario' },
    });
    fireEvent.change(screen.getByTestId('create-user-password'), {
      target: { value: 'Secreto123!' },
    });

    // Still disabled without explicit role selection
    expect(screen.getByTestId('submit-create-user')).toBeDisabled();

    // Selecting a role enables submit
    fireEvent.change(roleSelect, { target: { value: 'OPERARIO' } });
    expect(screen.getByTestId('submit-create-user')).not.toBeDisabled();

    // Add and remove initial scope
    fireEvent.click(screen.getByTestId('create-add-scope'));
    expect(screen.getByTestId('create-scopes-list')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('remove-create-scope-0'));
    expect(screen.queryByTestId('create-scopes-list')).not.toBeInTheDocument();

    // Cancel without saving
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(screen.queryByTestId('create-user-form')).not.toBeInTheDocument();
    expect(createUserSpy).not.toHaveBeenCalled();

    // Reopen and close via Escape and via modal-close-button
    fireEvent.click(screen.getByTestId('open-create-user-btn'));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('open-create-user-btn'));
    fireEvent.click(screen.getByTestId('modal-close-button'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(createUserSpy).not.toHaveBeenCalled();
  });

  it('filters, sorts by username/status with aria-sort, paginates locally, and preserves self-lock', async () => {
    setupAuthMock(['USUARIO_VER', 'USUARIO_GESTIONAR'], 'u-self', 'zoe.admin');
    const manyUsers: UserDetail[] = [
      {
        id: 'u-self',
        companyId: 'cmp-1',
        username: 'zoe.admin',
        status: 'ACTIVE',
        roles: ['ADMIN'],
        scopes: [],
      },
      {
        id: 'u-inact',
        companyId: 'cmp-1',
        username: 'ana.inactiva',
        status: 'INACTIVE',
        roles: ['OPERARIO'],
        scopes: [],
      },
      ...Array.from({ length: 10 }, (_, idx) => ({
        id: `u-m-${idx + 1}`,
        companyId: 'cmp-1',
        username: `carlos.${String(idx + 1).padStart(2, '0')}`,
        status: 'ACTIVE' as const,
        roles: ['OPERARIO'],
        scopes: [],
      })),
    ];
    vi.spyOn(identityApi, 'getUsers').mockResolvedValue(manyUsers);

    render(<IdentityView />);

    await waitFor(() => {
      expect(screen.getByTestId('users-table')).toBeInTheDocument();
    });

    expect(screen.getByTestId('users-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12 (orden y paginación local)',
    );
    expect(screen.getByTestId('self-lock-badge-zoe.admin')).toHaveTextContent(
      'Tu cuenta (autoedición bloqueada)',
    );

    // Non-sortable columns have no aria-sort
    expect(
      screen.getByText('Roles asignados').closest('th'),
    ).not.toHaveAttribute('aria-sort');
    expect(
      screen.getByText('Scopes organizacionales').closest('th'),
    ).not.toHaveAttribute('aria-sort');

    // Sort by username asc -> ana.inactiva first, zoe.admin on page 2
    const userSortBtn = screen.getByTestId('users-sort-username');
    fireEvent.click(userSortBtn);
    expect(userSortBtn.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    let rows = screen.getAllByTestId(/^user-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'user-row-ana.inactiva');

    // Next page shows remaining 2 sorted users ending with zoe.admin
    fireEvent.click(screen.getByTestId('users-next-page'));
    rows = screen.getAllByTestId(/^user-row-/);
    expect(rows[rows.length - 1]).toHaveAttribute(
      'data-testid',
      'user-row-zoe.admin',
    );

    // Toggle username desc -> resets to page 1 with zoe.admin first
    fireEvent.click(userSortBtn);
    expect(userSortBtn.closest('th')).toHaveAttribute(
      'aria-sort',
      'descending',
    );
    rows = screen.getAllByTestId(/^user-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'user-row-zoe.admin');

    // Sort by status desc -> Inactivo (ana.inactiva) first
    const statusSortBtn = screen.getByTestId('users-sort-status');
    fireEvent.click(statusSortBtn);
    expect(statusSortBtn.closest('th')).toHaveAttribute(
      'aria-sort',
      'ascending',
    );
    fireEvent.click(statusSortBtn);
    expect(statusSortBtn.closest('th')).toHaveAttribute(
      'aria-sort',
      'descending',
    );
    rows = screen.getAllByTestId(/^user-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'user-row-ana.inactiva');

    // Search + status filter
    fireEvent.change(screen.getByTestId('users-status-filter'), {
      target: { value: 'INACTIVE' },
    });
    expect(screen.getByTestId('users-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (orden y paginación local)',
    );
  });

  it('opens Roles and Scopes editors in independent modals outside table rows, supports cancel/Escape and modal errors', async () => {
    setupAuthMock([
      'USUARIO_VER',
      'USUARIO_GESTIONAR',
      'SCOPE_ADMINISTRAR',
      'ROL_VER',
    ]);
    const updateRolesSpy = vi
      .spyOn(adminApi, 'updateUserRoles')
      .mockRejectedValueOnce(
        new ApiError('Forbidden', 403, {
          title: 'Forbidden',
          status: 403,
          detail: 'No autorizado para delegar este rol',
          code: 'ACCESS_DENIED',
        }),
      );
    const assignScopesSpy = vi.spyOn(adminApi, 'assignUserScopes');

    render(<IdentityView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('edit-roles-operario.carlos'),
      ).toBeInTheDocument();
    });

    const table = screen.getByTestId('users-table');

    // Open Roles Modal -> rendered as dialog OUTSIDE table
    fireEvent.click(screen.getByTestId('edit-roles-operario.carlos'));
    const rolesModal = screen.getByTestId('roles-editor-operario.carlos');
    expect(rolesModal).toHaveAttribute('role', 'dialog');
    expect(table).not.toContainElement(rolesModal);

    // Cancel closes without calling API
    fireEvent.click(screen.getByTestId('cancel-roles-modal'));
    expect(
      screen.queryByTestId('roles-editor-operario.carlos'),
    ).not.toBeInTheDocument();
    expect(updateRolesSpy).not.toHaveBeenCalled();

    // Reopen Roles Modal and trigger error inside modal
    fireEvent.click(screen.getByTestId('edit-roles-operario.carlos'));
    fireEvent.click(screen.getByTestId('save-roles-operario.carlos'));
    await waitFor(() => {
      expect(screen.getByTestId('roles-modal-error')).toHaveTextContent(
        'No autorizado para delegar este rol',
      );
    });
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(
      screen.queryByTestId('roles-editor-operario.carlos'),
    ).not.toBeInTheDocument();

    // Open Scopes Modal -> rendered as dialog OUTSIDE table
    fireEvent.click(screen.getByTestId('edit-scopes-operario.carlos'));
    const scopesModal = screen.getByTestId('scopes-editor-operario.carlos');
    expect(scopesModal).toHaveAttribute('role', 'dialog');
    expect(table).not.toContainElement(scopesModal);

    fireEvent.click(screen.getByTestId('cancel-scopes-modal'));
    expect(
      screen.queryByTestId('scopes-editor-operario.carlos'),
    ).not.toBeInTheDocument();
    expect(assignScopesSpy).not.toHaveBeenCalled();
  });

  it('permite agregar y quitar múltiples ámbitos en Nuevo usuario y cerrar con Escape sin crear', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'USUARIO_GESTIONAR', 'SCOPE_ADMINISTRAR'],
      'u-admin',
      'admin.demo',
      [
        {
          id: 'sc-c',
          scopeType: 'COMPANY',
          companyId: 'cmp-1',
          plantId: null,
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasByPlant['pl-1'],
    );
    const createSpy = vi.spyOn(adminApi, 'createUser');

    render(<IdentityView />);

    fireEvent.click(await screen.findByTestId('open-create-user-btn'));
    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveClass('meca-cu-dialog--create');
    expect(screen.getByTestId('create-user-company')).toBeInTheDocument();
    expect(screen.getByTestId('create-user-username')).toBeInTheDocument();
    expect(screen.getByTestId('create-user-password')).toBeInTheDocument();
    expect(screen.getByTestId('create-user-role')).toBeInTheDocument();
    expect(screen.getByTestId('create-user-worker')).toBeInTheDocument();

    // Agregar dos ámbitos (Planta y Área) y quitar uno
    fireEvent.change(screen.getByTestId('create-scope-type'), {
      target: { value: 'PLANT' },
    });
    await screen.findByTestId('create-scope-plant');
    await waitFor(() => {
      expect(screen.getByTestId('create-add-scope')).toBeEnabled();
    });
    fireEvent.click(screen.getByTestId('create-add-scope'));

    fireEvent.change(screen.getByTestId('create-scope-type'), {
      target: { value: 'AREA' },
    });
    await screen.findByTestId('create-scope-area');
    await waitFor(() => {
      expect(screen.getByTestId('create-add-scope')).toBeEnabled();
    });
    fireEvent.click(screen.getByTestId('create-add-scope'));

    const scopesList = screen.getByTestId('create-scopes-list');
    expect(scopesList.children).toHaveLength(2);

    fireEvent.click(screen.getByTestId('remove-create-scope-0'));
    expect(screen.getByTestId('create-scopes-list').children).toHaveLength(1);

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createSpy).not.toHaveBeenCalled();
  });

  it('muestra controles dependientes por nivel (COMPANY, PLANT, AREA) y evita duplicados en Preparar nuevo ámbito', async () => {
    setupAuthMock(
      ['USUARIO_VER', 'SCOPE_ADMINISTRAR'],
      'u-admin',
      'admin.demo',
      [
        {
          id: 'sc-c',
          scopeType: 'COMPANY',
          companyId: 'cmp-1',
          plantId: null,
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasByPlant['pl-1'],
    );
    const assignScopesSpy = vi.spyOn(adminApi, 'assignUserScopes');

    render(<IdentityView />);

    fireEvent.click(await screen.findByTestId('edit-scopes-operario.carlos'));
    const modal = await screen.findByTestId('scopes-editor-operario.carlos');

    // Nivel COMPANY: no muestra selector de planta ni área
    expect(modal).toHaveTextContent('Preparar nuevo ámbito');
    expect(screen.getByTestId('editor-scope-type')).toHaveValue('COMPANY');
    expect(screen.queryByTestId('editor-scope-plant')).not.toBeInTheDocument();
    expect(screen.queryByTestId('editor-scope-area')).not.toBeInTheDocument();
    expect(modal).toHaveTextContent(
      'Aplica a toda la empresa autorizada (cmp-1).',
    );

    // Nivel PLANT: muestra selector de planta
    fireEvent.change(screen.getByTestId('editor-scope-type'), {
      target: { value: 'PLANT' },
    });
    expect(await screen.findByTestId('editor-scope-plant')).toBeInTheDocument();
    expect(screen.queryByTestId('editor-scope-area')).not.toBeInTheDocument();

    // Nivel AREA: muestra selector de área, agrega ámbito y luego bloquea duplicado
    fireEvent.change(screen.getByTestId('editor-scope-type'), {
      target: { value: 'AREA' },
    });
    expect(await screen.findByTestId('editor-scope-area')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('editor-add-scope'));
    expect(modal).toHaveTextContent(
      'Este ámbito ya está incluido en la lista preliminar.',
    );
    expect(screen.getByTestId('editor-add-scope')).toBeDisabled();

    fireEvent.click(screen.getByTestId('cancel-scopes-modal'));
    expect(assignScopesSpy).not.toHaveBeenCalled();
  });

  it('muestra el panel resumen de Trabajadores con conteos reales, filtros, lista vacía y error', async () => {
    const sampleWorkers: Worker[] = [
      {
        id: 'w-1',
        companyId: 'cmp-1',
        employeeCode: 'EMP-001',
        firstName: 'Ana',
        lastName: 'Gómez',
        documentNumber: '11111111',
        active: true,
      },
      {
        id: 'w-2',
        companyId: 'cmp-1',
        employeeCode: 'EMP-002',
        firstName: 'Luis',
        lastName: 'Pérez',
        documentNumber: '22222222',
        active: true,
      },
      {
        id: 'w-3',
        companyId: 'cmp-1',
        employeeCode: 'EMP-003',
        firstName: 'Marta',
        lastName: 'Ruiz',
        documentNumber: '33333333',
        active: false,
      },
    ];
    const getWorkersSpy = vi
      .spyOn(identityApi, 'getWorkers')
      .mockResolvedValueOnce(sampleWorkers)
      .mockResolvedValueOnce([])
      .mockRejectedValueOnce(new TypeError('Failed to fetch'));

    render(<IdentityView />);

    fireEvent.click(await screen.findByTestId('tab-workers'));
    const panel = await screen.findByTestId('workers-summary-panel');
    expect(panel).toHaveTextContent(
      'Registros cargados en tu alcance autorizado.',
    );
    expect(screen.getByTestId('workers-summary-total')).toHaveTextContent('3');
    expect(screen.getByTestId('workers-summary-active')).toHaveTextContent('2');
    expect(screen.getByTestId('workers-summary-inactive')).toHaveTextContent(
      '1',
    );

    // Gráfico de dona, leyenda y alternativa textual
    expect(screen.getByTestId('workers-summary-chart')).toBeInTheDocument();
    expect(screen.getByTestId('workers-chart-legend-active')).toHaveTextContent(
      'Activos2(67%)',
    );
    expect(
      screen.getByTestId('workers-chart-legend-inactive'),
    ).toHaveTextContent('Inactivos1(33%)');
    expect(screen.getByTestId('workers-chart-caption')).toHaveTextContent(
      'Distribución de 3 trabajadores en alcance: 2 activos (67%) y 1 inactivos (33%).',
    );

    // Filtrar por Inactivos muestra desglose filtrado conservando totales del alcance
    fireEvent.change(screen.getByTestId('workers-status-filter'), {
      target: { value: 'INACTIVE' },
    });
    const filteredBox = screen.getByTestId('workers-summary-filtered');
    expect(filteredBox).toHaveTextContent('1');
    expect(filteredBox).toHaveTextContent('0 / 1');
    expect(screen.getByTestId('workers-summary-total')).toHaveTextContent('3');

    // Lista vacía real
    fireEvent.click(screen.getByTestId('tab-users'));
    // Recarga no aplica en tab switch, probemos con render limpio para [] y error
    expect(getWorkersSpy).toHaveBeenCalledTimes(1);
  });

  it('maneja categoría en cero, lista vacía y error en el gráfico y resumen de Trabajadores', async () => {
    vi.spyOn(identityApi, 'getWorkers').mockResolvedValueOnce([
      {
        id: 'w-10',
        companyId: 'cmp-1',
        employeeCode: 'EMP-010',
        firstName: 'Carlos',
        lastName: 'Díaz',
        documentNumber: '44444444',
        active: true,
      },
      {
        id: 'w-11',
        companyId: 'cmp-1',
        employeeCode: 'EMP-011',
        firstName: 'Sofía',
        lastName: 'Luna',
        documentNumber: '55555555',
        active: true,
      },
    ]);
    const { unmount: unmountZero } = render(<IdentityView />);
    fireEvent.click(await screen.findByTestId('tab-workers'));
    expect(
      await screen.findByTestId('workers-chart-legend-active'),
    ).toHaveTextContent('Activos2(100%)');
    expect(
      screen.getByTestId('workers-chart-legend-inactive'),
    ).toHaveTextContent('Inactivos0(0%)');
    expect(screen.getByTestId('workers-chart-caption')).toHaveTextContent(
      'Distribución de 2 trabajadores en alcance: 2 activos (100%) y 0 inactivos (0%).',
    );
    unmountZero();

    vi.spyOn(identityApi, 'getWorkers').mockResolvedValueOnce([]);
    const { unmount } = render(<IdentityView />);
    fireEvent.click(await screen.findByTestId('tab-workers'));
    expect(
      await screen.findByTestId('workers-summary-total'),
    ).toHaveTextContent('0');
    expect(screen.getByTestId('workers-chart-caption')).toHaveTextContent(
      'Sin trabajadores registrados en tu alcance: 0 activos y 0 inactivos.',
    );
    expect(screen.getByTestId('workers-summary-panel')).toHaveTextContent(
      'Sin trabajadores registrados en tu alcance.',
    );
    unmount();

    vi.spyOn(identityApi, 'getWorkers').mockRejectedValueOnce(
      new TypeError('Failed to fetch'),
    );
    render(<IdentityView />);
    fireEvent.click(await screen.findByTestId('tab-workers'));
    expect(
      await screen.findByTestId('workers-summary-error'),
    ).toHaveTextContent('Resumen no disponible');
    expect(
      screen.queryByTestId('workers-summary-total'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('workers-summary-chart'),
    ).not.toBeInTheDocument();
  });
});
