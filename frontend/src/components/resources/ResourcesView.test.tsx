import { describe, it, expect, beforeEach, vi } from 'vitest';
import {
  render,
  screen,
  waitFor,
  fireEvent,
  within,
} from '@testing-library/react';
import { ResourcesView } from './ResourcesView';
import { resourcesApi } from '../../api/resources';
import { organizationApi } from '../../api/organization';
import { adminApi, type CapabilityCatalogItem } from '../../api/adminApi';
import * as useAuthModule from '../../context/useAuth';
import {
  ApiError,
  type Device,
  type Machine,
  type Plant,
  type Area,
  type Workstation,
  type UserScope,
} from '../../api/types';

const mockMachines: Machine[] = [
  {
    id: 'm-vf2',
    companyId: 'cmp-1',
    code: 'VF2YT-01',
    name: 'Haas VF-2YT',
    machineType: 'CENTRO_MECANIZADO',
    manufacturer: 'Haas Automation',
    model: 'VF-2YT',
    operationalStatus: 'EN_PRODUCCION',
    active: true,
    currentLocation: {
      workstationId: 'ws-14',
      workstationCode: 'EST-CNC-014',
      workstationName: 'Estación CNC 014',
      plantCode: 'PL-02',
      plantName: 'Planta 2',
      areaCode: 'ARE-MEC-01',
      areaName: 'Mecanizado',
    },
  },
];

const mockDevices: Device[] = [
  {
    id: 'd-tab017',
    companyId: 'cmp-1',
    code: 'TAB-017',
    name: 'Tablet Taller CNC',
    deviceType: 'TABLET',
    status: 'PROVISIONED',
    isProvisioned: true,
    currentWorkstation: {
      id: 'ws-14',
      code: 'EST-CNC-014',
      name: 'Estación CNC 014',
    },
  },
  {
    id: 'd-tab044',
    companyId: 'cmp-1',
    code: 'TAB-044',
    name: 'Tablet Reserva',
    deviceType: 'TABLET',
    status: 'UNPROVISIONED',
    isProvisioned: false,
    currentWorkstation: null,
  },
];

const mockPlants: Plant[] = [
  {
    id: 'pl-02',
    companyId: 'cmp-1',
    code: 'PL-02',
    name: 'Planta 2',
    status: 'ACTIVA',
  },
];

const mockAreas: Area[] = [
  {
    id: 'ar-mec',
    plantId: 'pl-02',
    code: 'ARE-MEC-01',
    name: 'Mecanizado',
    areaType: 'MECANIZADO',
    status: 'ACTIVA',
  },
];

const mockWorkstations: Workstation[] = [
  {
    id: 'ws-15',
    areaId: 'ar-mec',
    code: 'EST-CNC-015',
    name: 'Estación CNC 015',
    workstationType: 'MAQUINA',
    status: 'ACTIVA',
  },
  {
    id: 'ws-16',
    areaId: 'ar-mec',
    code: 'EST-CNC-016',
    name: 'Estación CNC 016',
    workstationType: 'MAQUINA',
    status: 'ACTIVA',
  },
];

const mockImpactWs15 = {
  machineId: 'm-vf2',
  machineCode: 'VF2YT-01',
  machineStatus: 'OPERATIVA' as const,
  expectUnassigned: false,
  expectedAssignmentId: 'assign-14',
  sourceWorkstation: {
    id: 'ws-14',
    code: 'EST-CNC-014',
    name: 'Estación CNC 014',
  },
  targetWorkstation: {
    id: 'ws-15',
    code: 'EST-CNC-015',
    name: 'Estación CNC 015',
  },
  deviceOnSource: {
    id: 'd-tab017',
    code: 'TAB-017',
    name: 'Tablet Taller CNC',
    note: 'El dispositivo permanece en la estación origen y no se traslada',
  },
  originScheduledOperations: [
    {
      scheduleId: 'sch-1',
      version: 0,
      operationId: 'op-1',
      operationCode: 'OP-10',
      operationType: 'FRESADO',
      workstationId: 'ws-14',
      scheduledDate: '2026-12-03',
      shiftId: 'sh-1',
      shiftCode: 'T1',
      queuePosition: 1,
    },
  ],
  targetScheduledOperations: [],
  impactDigest: 'v1:digest-ws15',
};

const mockImpactWs16 = {
  ...mockImpactWs15,
  targetWorkstation: {
    id: 'ws-16',
    code: 'EST-CNC-016',
    name: 'Estación CNC 016',
  },
  impactDigest: 'v1:digest-ws16',
};

describe('ResourcesView Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(resourcesApi, 'getMachines').mockResolvedValue(mockMachines);
    vi.spyOn(resourcesApi, 'getDevices').mockResolvedValue(mockDevices);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(mockAreas);
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstations,
    );
  });

  const mockAdminCaps: CapabilityCatalogItem[] = [
    {
      id: 'cap-1',
      code: 'CNC_5_EJES',
      name: 'Mecanizado 5 Ejes',
      description: null,
    },
  ];

  const setupAuthMock = (
    permissions: string[] = [],
    scopes: UserScope[] = [
      {
        id: 'sc-1',
        scopeType: 'COMPANY',
        companyId: 'cmp-1',
        plantId: null,
        areaId: null,
      },
    ],
  ) => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: null,
      roles: [],
      permissions,
      scopes,
      activeScope: null,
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

  it('renders machines table and displays current workstation', async () => {
    setupAuthMock(['MAQUINA_VER']);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machine-row-VF2YT-01')).toBeInTheDocument();
    });

    const stationCell = screen.getByTestId('machine-station-VF2YT-01');
    expect(stationCell).toHaveTextContent('EST-CNC-014 - Estación CNC 014');
  });

  it('does NOT render Transfer button if user lacks MAQUINA_TRASLADAR permission', async () => {
    setupAuthMock(['MAQUINA_VER']); // lacks MAQUINA_TRASLADAR

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machine-row-VF2YT-01')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('transfer-machine-VF2YT-01'),
    ).not.toBeInTheDocument();
  });

  it('renders Transfer button when user has MAQUINA_TRASLADAR, previews impact, and executes valid transfer with preconditions', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_TRASLADAR']);

    const impactSpy = vi
      .spyOn(resourcesApi, 'getTransferImpact')
      .mockResolvedValueOnce(mockImpactWs15);

    const transferSpy = vi
      .spyOn(resourcesApi, 'transferMachine')
      .mockResolvedValueOnce({
        ...mockMachines[0],
        currentLocation: {
          workstationId: 'ws-15',
          workstationCode: 'EST-CNC-015',
          workstationName: 'Estación CNC 015',
          plantCode: 'PL-02',
          areaCode: 'ARE-MEC-01',
        },
      });

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('transfer-machine-VF2YT-01'),
      ).toBeInTheDocument();
    });

    // Open transfer modal
    fireEvent.click(screen.getByTestId('transfer-machine-VF2YT-01'));

    await waitFor(() => {
      expect(
        screen.getByTestId('target-workstation-select'),
      ).toBeInTheDocument();
    });

    // Select target workstation -> triggers getTransferImpact
    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-15' },
    });

    await waitFor(() => {
      expect(impactSpy).toHaveBeenCalledWith('m-vf2', 'ws-15');
      expect(screen.getByTestId('transfer-impact-warning')).toBeInTheDocument();
    });

    expect(screen.getByTestId('transfer-impact-panel')).toHaveTextContent(
      'TAB-017',
    );
    expect(screen.getByTestId('transfer-impact-panel')).toHaveTextContent(
      'OP-10',
    );

    fireEvent.change(screen.getByTestId('transfer-reason-input'), {
      target: { value: 'Reubicación por calibración anual' },
    });

    // Confirm
    fireEvent.click(screen.getByTestId('confirm-transfer-button'));

    await waitFor(() => {
      expect(transferSpy).toHaveBeenCalledWith('m-vf2', {
        targetWorkstationId: 'ws-15',
        reason: 'Reubicación por calibración anual',
        expectUnassigned: false,
        expectedAssignmentId: 'assign-14',
        expectedImpactDigest: 'v1:digest-ws15',
      });
    });
  });

  it('displays understandable conflict error on 409 response during transfer', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_TRASLADAR']);

    vi.spyOn(resourcesApi, 'getTransferImpact').mockResolvedValueOnce(
      mockImpactWs15,
    );
    vi.spyOn(resourcesApi, 'transferMachine').mockRejectedValueOnce(
      new ApiError('Conflict', 409, {
        title: 'Conflict',
        status: 409,
        detail: 'Workstation already has an active machine assigned',
        code: 'CONFLICT',
      }),
    );

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('transfer-machine-VF2YT-01'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('transfer-machine-VF2YT-01'));

    await waitFor(() => {
      expect(
        screen.getByTestId('target-workstation-select'),
      ).toBeInTheDocument();
    });

    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-15' },
    });

    await waitFor(() => {
      expect(screen.getByTestId('transfer-impact-panel')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByTestId('transfer-reason-input'), {
      target: { value: 'Intento de traslado a estación ocupada' },
    });

    fireEvent.click(screen.getByTestId('confirm-transfer-button'));

    await waitFor(() => {
      expect(screen.getByTestId('error-state')).toBeInTheDocument();
    });
    expect(
      screen.getByText('Workstation already has an active machine assigned'),
    ).toBeInTheDocument();
  });

  it('handles 409 IMPACT_CHANGED by refreshing impact preview and requiring explicit re-confirmation', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_TRASLADAR']);

    const refreshedImpact = {
      ...mockImpactWs15,
      impactDigest: 'v1:digest-refreshed',
    };
    const impactSpy = vi
      .spyOn(resourcesApi, 'getTransferImpact')
      .mockResolvedValueOnce(mockImpactWs15)
      .mockResolvedValueOnce(refreshedImpact);

    const transferSpy = vi
      .spyOn(resourcesApi, 'transferMachine')
      .mockRejectedValueOnce(
        new ApiError('Conflict', 409, {
          title: 'Conflict',
          status: 409,
          detail: 'Transfer impact changed',
          code: 'IMPACT_CHANGED',
        }),
      )
      .mockResolvedValueOnce(mockMachines[0]);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('transfer-machine-VF2YT-01'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('transfer-machine-VF2YT-01'));
    await waitFor(() => {
      expect(
        screen.getByTestId('target-workstation-select'),
      ).toBeInTheDocument();
    });

    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-15' },
    });
    await waitFor(() => {
      expect(screen.getByTestId('transfer-impact-panel')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByTestId('transfer-reason-input'), {
      target: { value: 'Traslado con cambio de impacto' },
    });
    fireEvent.click(screen.getByTestId('confirm-transfer-button'));

    await waitFor(() => {
      expect(impactSpy).toHaveBeenCalledTimes(2);
      expect(screen.getByTestId('error-state')).toHaveTextContent(
        /impacto|vista previa/i,
      );
    });

    // Must NOT auto-submit on IMPACT_CHANGED
    expect(transferSpy).toHaveBeenCalledTimes(1);

    // Explicit re-confirmation uses refreshed digest
    fireEvent.click(screen.getByTestId('confirm-transfer-button'));
    await waitFor(() => {
      expect(transferSpy).toHaveBeenLastCalledWith('m-vf2', {
        targetWorkstationId: 'ws-15',
        reason: 'Traslado con cambio de impacto',
        expectUnassigned: false,
        expectedAssignmentId: 'assign-14',
        expectedImpactDigest: 'v1:digest-refreshed',
      });
    });
  });

  it('ignores stale out-of-order impact responses when changing target workstation rapidly', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_TRASLADAR']);

    let resolveWs15!: (value: typeof mockImpactWs15) => void;
    let resolveWs16!: (value: typeof mockImpactWs16) => void;

    vi.spyOn(resourcesApi, 'getTransferImpact')
      .mockImplementationOnce(
        () =>
          new Promise((res) => {
            resolveWs15 = res;
          }),
      )
      .mockImplementationOnce(
        () =>
          new Promise((res) => {
            resolveWs16 = res;
          }),
      );

    const transferSpy = vi
      .spyOn(resourcesApi, 'transferMachine')
      .mockResolvedValueOnce(mockMachines[0]);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('transfer-machine-VF2YT-01'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('transfer-machine-VF2YT-01'));
    await waitFor(() => {
      expect(
        screen.getByTestId('target-workstation-select'),
      ).toBeInTheDocument();
    });

    // Select ws-15 then rapidly switch to ws-16
    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-15' },
    });
    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-16' },
    });

    // Resolve ws-16 first, then stale ws-15 late
    resolveWs16(mockImpactWs16);
    await waitFor(() => {
      expect(screen.getByTestId('transfer-impact-panel')).toHaveTextContent(
        'EST-CNC-016',
      );
    });

    resolveWs15(mockImpactWs15);

    fireEvent.change(screen.getByTestId('transfer-reason-input'), {
      target: { value: 'Cambio rápido de destino' },
    });
    fireEvent.click(screen.getByTestId('confirm-transfer-button'));

    await waitFor(() => {
      expect(transferSpy).toHaveBeenCalledWith('m-vf2', {
        targetWorkstationId: 'ws-16',
        reason: 'Cambio rápido de destino',
        expectUnassigned: false,
        expectedAssignmentId: 'assign-14',
        expectedImpactDigest: 'v1:digest-ws16',
      });
    });
  });

  it('opens MachineHistoryModal using existing machine detail endpoint', async () => {
    setupAuthMock(['MAQUINA_VER']);

    const getMachineSpy = vi
      .spyOn(resourcesApi, 'getMachine')
      .mockResolvedValueOnce({
        machine: mockMachines[0],
        history: [
          {
            id: 'hist-1',
            workstationId: 'ws-14',
            workstationCode: 'EST-CNC-014',
            workstationName: 'Estación CNC 014',
            validFrom: '2026-12-01T10:00:00Z',
            validTo: null,
            reason: 'Asignación inicial',
            assignedBy: 'admin.demo',
          },
        ],
      });

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('history-machine-VF2YT-01'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('history-machine-VF2YT-01'));

    await waitFor(() => {
      expect(getMachineSpy).toHaveBeenCalledWith('m-vf2');
      expect(screen.getByTestId('machine-history-modal')).toBeInTheDocument();
      expect(screen.getByTestId('machine-history-modal')).toHaveTextContent(
        'Asignación inicial',
      );
      expect(screen.getByTestId('machine-history-modal')).toHaveTextContent(
        'admin.demo',
      );
    });
  });

  it('renders devices and displays current workstation', async () => {
    setupAuthMock(['DISPOSITIVO_GESTIONAR']);

    render(<ResourcesView />);

    // Switch to devices tab
    fireEvent.click(screen.getByTestId('tab-devices'));

    await waitFor(() => {
      expect(screen.getByTestId('device-row-TAB-017')).toBeInTheDocument();
    });

    const stationCell = screen.getByTestId('device-workstation-TAB-017');
    expect(stationCell).toHaveTextContent('EST-CNC-014 - Estación CNC 014');

    const unassignedStationCell = screen.getByTestId(
      'device-workstation-TAB-044',
    );
    expect(unassignedStationCell).toHaveTextContent('Sin estación');
  });

  it('provisioning token shows secret once in modal and closing modal completely deletes it from UI state', async () => {
    setupAuthMock(['DISPOSITIVO_GESTIONAR']);

    const provisionSpy = vi
      .spyOn(resourcesApi, 'provisionDevice')
      .mockResolvedValueOnce({
        deviceId: 'd-tab044',
        code: 'TAB-044',
        deviceToken: 'raw_generated_secure_token_secret_xyz',
        warning: 'Guarde este token de inmediato.',
      });

    render(<ResourcesView />);

    fireEvent.click(screen.getByTestId('tab-devices'));

    await waitFor(() => {
      expect(
        screen.getByTestId('provision-device-TAB-044'),
      ).toBeInTheDocument();
    });

    // Click provision button
    fireEvent.click(screen.getByTestId('provision-device-TAB-044'));

    await waitFor(() => {
      expect(provisionSpy).toHaveBeenCalledWith('d-tab044');
      expect(screen.getByTestId('device-token-display')).toBeInTheDocument();
    });

    // Confirm secret token is visible
    expect(screen.getByTestId('raw-device-token-value')).toHaveTextContent(
      'raw_generated_secure_token_secret_xyz',
    );

    // Close token modal
    const closeBtn = screen.getByTestId('close-token-modal-button');
    fireEvent.click(closeBtn);

    // Confirm modal is closed and raw token is gone from DOM/state
    await waitFor(() => {
      expect(
        screen.queryByTestId('device-token-display'),
      ).not.toBeInTheDocument();
    });
    expect(
      screen.queryByText('raw_generated_secure_token_secret_xyz'),
    ).not.toBeInTheDocument();
  });

  it('hides machine creation and capability actions when lacking MAQUINA_GESTIONAR or COMPANY scope', async () => {
    setupAuthMock(['MAQUINA_VER'], []);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machine-row-VF2YT-01')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('toggle-create-machine-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('machine-capabilities-btn-VF2YT-01'),
    ).not.toBeInTheDocument();
  });

  it('creates a Machine and assigns capabilities via adminApi when authorized', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_GESTIONAR']);
    vi.spyOn(adminApi, 'getAdminCapabilities').mockResolvedValue(mockAdminCaps);
    const createMachineSpy = vi
      .spyOn(adminApi, 'createMachine')
      .mockResolvedValue({
        ...mockMachines[0],
        id: 'm-new',
        code: 'CNC-NEW-01',
        name: 'Torno CNC Nuevo',
        currentLocation: null,
      });
    const assignCapSpy = vi
      .spyOn(adminApi, 'assignMachineCapabilities')
      .mockResolvedValue({
        resourceId: 'm-vf2',
        resourceCode: 'VF2YT-01',
        capabilityCodes: ['CNC_5_EJES'],
      });

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machine-row-VF2YT-01')).toBeInTheDocument();
    });

    // Create machine
    fireEvent.click(screen.getByTestId('toggle-create-machine-btn'));
    fireEvent.change(screen.getByTestId('machine-code-input'), {
      target: { value: 'CNC-NEW-01' },
    });
    fireEvent.change(screen.getByTestId('machine-name-input'), {
      target: { value: 'Torno CNC Nuevo' },
    });
    fireEvent.change(screen.getByTestId('machine-type-input'), {
      target: { value: 'TORNO_CNC' },
    });
    fireEvent.click(screen.getByTestId('submit-create-machine-btn'));

    await waitFor(() => {
      expect(createMachineSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          companyId: 'cmp-1',
          code: 'CNC-NEW-01',
          name: 'Torno CNC Nuevo',
          machineType: 'TORNO_CNC',
        }),
      );
    });

    // Assign capabilities to machine
    fireEvent.click(screen.getByTestId('machine-capabilities-btn-VF2YT-01'));
    await waitFor(() => {
      expect(
        screen.getByTestId('machine-cap-checkbox-CNC_5_EJES'),
      ).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTestId('machine-cap-checkbox-CNC_5_EJES'));
    fireEvent.click(screen.getByTestId('save-machine-capabilities-btn'));

    await waitFor(() => {
      expect(assignCapSpy).toHaveBeenCalledWith('m-vf2', ['CNC_5_EJES']);
      expect(
        screen.getByTestId('machine-capabilities-success'),
      ).toBeInTheDocument();
    });
  });

  it('displays ProblemDetail error when machine creation is rejected by backend', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_GESTIONAR']);
    vi.spyOn(adminApi, 'createMachine').mockRejectedValue(
      new ApiError('Forbidden', 403, {
        status: 403,
        title: 'Forbidden',
        detail: 'Acceso denegado a empresa destino',
        code: 'ACCESS_DENIED',
      }),
    );

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machine-row-VF2YT-01')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('toggle-create-machine-btn'));
    fireEvent.change(screen.getByTestId('machine-code-input'), {
      target: { value: 'CNC-ERR' },
    });
    fireEvent.change(screen.getByTestId('machine-name-input'), {
      target: { value: 'Máquina Error' },
    });
    fireEvent.change(screen.getByTestId('machine-type-input'), {
      target: { value: 'FRESADORA' },
    });
    fireEvent.click(screen.getByTestId('submit-create-machine-btn'));

    await waitFor(() => {
      expect(screen.getByTestId('resources-mutation-error')).toHaveTextContent(
        'Acceso denegado a empresa destino',
      );
    });
  });

  it('hides transfer and capabilities actions on unassigned machines for PLANT-scoped actors', async () => {
    setupAuthMock(
      ['MAQUINA_VER', 'MAQUINA_GESTIONAR', 'MAQUINA_TRASLADAR'],
      [
        {
          id: 'sc-plant',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'pl-02',
          areaId: null,
        },
      ],
    );
    vi.spyOn(resourcesApi, 'getMachines').mockResolvedValue([
      ...mockMachines,
      {
        id: 'm-unassigned',
        companyId: 'cmp-1',
        code: 'UNASSIGNED-01',
        name: 'Torno Sin Asignar',
        machineType: 'TORNO_CNC',
        manufacturer: 'Mazak',
        model: 'QT-200',
        operationalStatus: 'OPERATIVA',
        active: true,
        currentLocation: null,
      },
    ]);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(
        screen.getByTestId('machine-row-UNASSIGNED-01'),
      ).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('toggle-create-machine-btn'),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId('transfer-machine-VF2YT-01')).toBeInTheDocument();
    expect(
      screen.getByTestId('machine-capabilities-btn-VF2YT-01'),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId('transfer-machine-UNASSIGNED-01'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('machine-capabilities-btn-UNASSIGNED-01'),
    ).not.toBeInTheDocument();
  });

  it('filters and paginates machines and devices locally', async () => {
    const manyMachines: Machine[] = Array.from({ length: 12 }, (_, idx) => {
      const num = idx + 1;
      const padded = String(num).padStart(2, '0');
      return {
        ...mockMachines[0],
        id: `m-${padded}`,
        code: `MAQ-${padded}`,
        name: `Máquina Demo ${padded}`,
        operationalStatus: num === 12 ? 'MANTENIMIENTO' : 'OPERATIVA',
      };
    });
    const manyDevices: Device[] = Array.from({ length: 12 }, (_, idx) => {
      const num = idx + 1;
      const padded = String(num).padStart(2, '0');
      return {
        ...mockDevices[0],
        id: `d-${padded}`,
        code: `TAB-${padded}`,
        name: `Tablet Demo ${padded}`,
        status: num === 12 ? 'REVOKED' : 'PROVISIONED',
      };
    });

    vi.spyOn(resourcesApi, 'getMachines').mockResolvedValue(manyMachines);
    vi.spyOn(resourcesApi, 'getDevices').mockResolvedValue(manyDevices);
    setupAuthMock(['MAQUINA_VER']);

    render(<ResourcesView />);

    await waitFor(() => {
      expect(screen.getByTestId('machines-summary')).toHaveTextContent(
        'Mostrando 1–10 de 12',
      );
    });

    fireEvent.click(screen.getByTestId('machines-next-page'));
    expect(screen.getByTestId('machines-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );

    fireEvent.change(screen.getByTestId('machines-status-filter'), {
      target: { value: 'MANTENIMIENTO' },
    });
    expect(screen.getByTestId('machines-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );

    fireEvent.change(screen.getByTestId('machines-search-input'), {
      target: { value: 'SIN-RESULTADOS' },
    });
    expect(screen.getByTestId('machines-empty-state')).toHaveTextContent(
      'Sin máquinas coincidentes',
    );

    fireEvent.click(screen.getByTestId('tab-devices'));
    expect(screen.getByTestId('devices-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    fireEvent.click(screen.getByTestId('devices-next-page'));
    expect(screen.getByTestId('devices-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    fireEvent.change(screen.getByTestId('devices-search-input'), {
      target: { value: 'TAB-12' },
    });
    expect(screen.getByTestId('devices-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );
  });

  it('shows Spanish device statuses and enforces permission & provisioned-state action visibility', async () => {
    const statusDevices: Device[] = [
      {
        ...mockDevices[0],
        id: 'd-prov',
        code: 'TAB-PROV',
        name: 'Tablet Aprovisionada',
        status: 'PROVISIONED',
        isProvisioned: true,
      },
      {
        ...mockDevices[1],
        id: 'd-unprov',
        code: 'TAB-UNPROV',
        name: 'Tablet Sin Aprovisionar',
        status: 'UNPROVISIONED',
        isProvisioned: false,
      },
      {
        ...mockDevices[1],
        id: 'd-rev',
        code: 'TAB-REV',
        name: 'Tablet Revocada',
        status: 'REVOKED',
        isProvisioned: false,
      },
    ];
    vi.spyOn(resourcesApi, 'getDevices').mockResolvedValue(statusDevices);
    setupAuthMock(['DISPOSITIVO_ASIGNAR_ESTACION', 'DISPOSITIVO_GESTIONAR']);

    render(<ResourcesView />);
    fireEvent.click(screen.getByTestId('tab-devices'));

    const table = await screen.findByTestId('devices-table');
    expect(within(table).getByText('Aprovisionado')).toBeInTheDocument();
    expect(within(table).getByText('Sin aprovisionar')).toBeInTheDocument();
    expect(within(table).getByText('Revocado')).toBeInTheDocument();

    expect(screen.getByTestId('assign-station-TAB-PROV')).toBeInTheDocument();
    expect(screen.getByTestId('rotate-device-TAB-PROV')).toBeInTheDocument();
    expect(screen.getByTestId('revoke-device-TAB-PROV')).toBeInTheDocument();
    expect(
      screen.queryByTestId('provision-device-TAB-PROV'),
    ).not.toBeInTheDocument();

    expect(
      screen.getByTestId('provision-device-TAB-UNPROV'),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId('rotate-device-TAB-UNPROV'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('revoke-device-TAB-UNPROV'),
    ).not.toBeInTheDocument();
  });

  it('muestra Vigente, paginación local y cierra con Escape en MachineHistoryModal', async () => {
    const manyHistoryItems = Array.from({ length: 10 }, (_, idx) => ({
      id: `h-${idx + 1}`,
      workstationId: `ws-${idx + 1}`,
      workstationCode: `EST-0${idx + 1}`,
      workstationName: `Estación ${idx + 1}`,
      validFrom: '2026-01-01T08:00:00Z',
      validTo: idx === 0 ? null : '2026-01-02T08:00:00Z',
      reason: `Motivo traslado ${idx + 1}`,
      assignedBy: 'supervisor.demo',
    }));

    vi.spyOn(resourcesApi, 'getMachine').mockResolvedValue({
      machine: mockMachines[0],
      history: manyHistoryItems,
    });
    setupAuthMock(['RECURSO_VER', 'MAQUINA_HISTORIAL_VER']);

    render(<ResourcesView />);

    const historyBtn = await screen.findByTestId('history-machine-VF2YT-01');
    fireEvent.click(historyBtn);

    const modal = await screen.findByTestId('machine-history-modal');
    expect(
      within(modal).getByText('Historial de traslados'),
    ).toBeInTheDocument();
    expect(within(modal).getByText('VF2YT-01')).toBeInTheDocument();
    expect(within(modal).getByText('Vigente')).toBeInTheDocument();
    expect(
      within(modal).getByText('Mostrando 1-8 de 10 registros'),
    ).toBeInTheDocument();

    fireEvent.click(within(modal).getByRole('button', { name: /Siguiente/i }));
    expect(
      within(modal).getByText('Mostrando 9-10 de 10 registros'),
    ).toBeInTheDocument();
    expect(within(modal).getByText('Motivo traslado 10')).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(
        screen.queryByTestId('machine-history-modal'),
      ).not.toBeInTheDocument();
    });
  });

  it('muestra estado vacío y estado de error en MachineHistoryModal', async () => {
    const getMachineSpy = vi
      .spyOn(resourcesApi, 'getMachine')
      .mockResolvedValueOnce({
        machine: mockMachines[0],
        history: [],
      })
      .mockRejectedValueOnce(new Error('Fallo de red'));

    setupAuthMock(['RECURSO_VER', 'MAQUINA_HISTORIAL_VER']);

    render(<ResourcesView />);

    fireEvent.click(await screen.findByTestId('history-machine-VF2YT-01'));
    const emptyModal = await screen.findByTestId('machine-history-modal');
    expect(
      within(emptyModal).getByText('Sin traslados registrados'),
    ).toBeInTheDocument();
    fireEvent.click(
      within(emptyModal).getByTestId('close-history-modal-button'),
    );
    await waitFor(() => {
      expect(
        screen.queryByTestId('machine-history-modal'),
      ).not.toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('history-machine-VF2YT-01'));
    const errorModal = await screen.findByTestId('machine-history-modal');
    expect(
      await within(errorModal).findByText('No se pudo cargar el historial'),
    ).toBeInTheDocument();
    expect(getMachineSpy).toHaveBeenCalledTimes(2);
  });

  it('valida campos obligatorios y permite cancelar o cerrar con Escape sin trasladar', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_TRASLADAR']);

    vi.spyOn(resourcesApi, 'getTransferImpact').mockResolvedValue(
      mockImpactWs15,
    );
    const transferSpy = vi.spyOn(resourcesApi, 'transferMachine');

    render(<ResourcesView />);

    fireEvent.click(await screen.findByTestId('transfer-machine-VF2YT-01'));

    const confirmBtn = await screen.findByTestId('confirm-transfer-button');
    expect(confirmBtn).toBeDisabled();

    fireEvent.change(screen.getByTestId('target-workstation-select'), {
      target: { value: 'ws-15' },
    });
    await screen.findByTestId('transfer-impact-panel');

    // Motivo en blanco sigue deshabilitando confirmación
    fireEvent.change(screen.getByTestId('transfer-reason-input'), {
      target: { value: '   ' },
    });
    expect(confirmBtn).toBeDisabled();

    // Cancelar cierra sin trasladar
    fireEvent.click(screen.getByTestId('cancel-transfer-button'));
    await waitFor(() => {
      expect(
        screen.queryByTestId('transfer-machine-form'),
      ).not.toBeInTheDocument();
    });
    expect(transferSpy).not.toHaveBeenCalled();

    // Reabrir debe limpiar estado previo y permitir cerrar con Escape
    fireEvent.click(screen.getByTestId('transfer-machine-VF2YT-01'));
    const selectAfterReopen = (await screen.findByTestId(
      'target-workstation-select',
    )) as HTMLSelectElement;
    expect(selectAfterReopen.value).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(
        screen.queryByTestId('transfer-machine-form'),
      ).not.toBeInTheDocument();
    });
    expect(transferSpy).not.toHaveBeenCalled();
  });

  it('abre el modal Capacidades para la máquina seleccionada y maneja catálogo real, vacío y error', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_GESTIONAR']);

    const getCapsSpy = vi
      .spyOn(adminApi, 'getAdminCapabilities')
      .mockResolvedValueOnce(mockAdminCaps)
      .mockResolvedValueOnce([])
      .mockRejectedValueOnce(new Error('Error al consultar catálogo'));
    const assignSpy = vi.spyOn(adminApi, 'assignMachineCapabilities');

    render(<ResourcesView />);

    const capsBtn = await screen.findByTestId(
      'machine-capabilities-btn-VF2YT-01',
    );
    fireEvent.click(capsBtn);

    const dialog = await screen.findByRole('dialog');
    expect(
      within(dialog).getByText('Capacidades de máquina'),
    ).toBeInTheDocument();
    expect(within(dialog).getAllByText('VF2YT-01').length).toBeGreaterThan(0);
    expect(within(dialog).getByText('Haas VF-2YT')).toBeInTheDocument();
    expect(
      await within(dialog).findByText('Mecanizado 5 Ejes'),
    ).toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: 'Cancelar' }));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(assignSpy).not.toHaveBeenCalled();

    // Respuesta vacía del catálogo
    fireEvent.click(screen.getByTestId('machine-capabilities-btn-VF2YT-01'));
    const emptyDialog = await screen.findByRole('dialog');
    expect(
      await within(emptyDialog).findByTestId('machine-capabilities-empty'),
    ).toHaveTextContent('No hay capacidades registradas en el catálogo.');
    expect(
      within(emptyDialog).getByTestId('save-machine-capabilities-btn'),
    ).toBeDisabled();
    fireEvent.click(
      within(emptyDialog).getByRole('button', { name: 'Cancelar' }),
    );
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    // Error de carga
    fireEvent.click(screen.getByTestId('machine-capabilities-btn-VF2YT-01'));
    const errorDialog = await screen.findByRole('dialog');
    expect(
      await within(errorDialog).findByTestId('machine-capabilities-error'),
    ).toHaveTextContent('No se pudo cargar el catálogo de capacidades');
    expect(getCapsSpy).toHaveBeenCalledTimes(3);
  });

  it('abre Nueva máquina en modal, valida campos y permite cancelar o cerrar con Escape sin crear', async () => {
    setupAuthMock(['MAQUINA_VER', 'MAQUINA_GESTIONAR']);
    const createSpy = vi.spyOn(adminApi, 'createMachine');

    render(<ResourcesView />);

    const openBtn = await screen.findByTestId('toggle-create-machine-btn');
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(
      within(dialog).getByTestId('create-machine-form'),
    ).toBeInTheDocument();
    expect(within(dialog).getByText('Nueva máquina')).toBeInTheDocument();

    // Enviar con espacios en blanco muestra validación y no llama al API
    fireEvent.change(within(dialog).getByTestId('machine-code-input'), {
      target: { value: '   ' },
    });
    fireEvent.submit(within(dialog).getByTestId('create-machine-form'));
    expect(
      await within(dialog).findByTestId('resources-mutation-error'),
    ).toHaveTextContent('Completa los campos obligatorios');
    expect(createSpy).not.toHaveBeenCalled();

    // Cancelar cierra el modal sin crear
    fireEvent.click(within(dialog).getByTestId('cancel-create-machine-btn'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createSpy).not.toHaveBeenCalled();

    // Reabrir debe limpiar los campos y permitir cerrar con Escape
    fireEvent.click(openBtn);
    const reopenedDialog = await screen.findByRole('dialog');
    expect(
      (
        within(reopenedDialog).getByTestId(
          'machine-code-input',
        ) as HTMLInputElement
      ).value,
    ).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createSpy).not.toHaveBeenCalled();
  });

  it('valida AssignDeviceModal, muestra conflicto de ejecución activa y cancela sin asignar', async () => {
    setupAuthMock(['DISPOSITIVO_VER', 'DISPOSITIVO_ASIGNAR_ESTACION']);
    const assignSpy = vi
      .spyOn(resourcesApi, 'assignDeviceWorkstation')
      .mockRejectedValueOnce(
        new ApiError('Conflict', 409, {
          title: 'Conflict',
          status: 409,
          detail:
            'Device TAB-017 is currently in active execution and cannot be reassigned',
          code: 'CONFLICT',
        }),
      );

    render(<ResourcesView />);
    fireEvent.click(await screen.findByTestId('tab-devices'));

    fireEvent.click(await screen.findByTestId('assign-station-TAB-017'));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Asignar estación')).toBeInTheDocument();
    expect(within(dialog).getByText('TAB-017')).toBeInTheDocument();

    const confirmBtn = within(dialog).getByTestId(
      'confirm-assign-device-button',
    );
    expect(confirmBtn).toBeDisabled();

    // Seleccionar estación y escribir motivo en blanco mantiene deshabilitado
    await waitFor(() => {
      expect(
        within(dialog).getByTestId('device-workstation-select'),
      ).toBeEnabled();
    });
    fireEvent.change(within(dialog).getByTestId('device-workstation-select'), {
      target: { value: 'ws-15' },
    });
    fireEvent.change(within(dialog).getByTestId('assign-device-reason-input'), {
      target: { value: '   ' },
    });
    expect(confirmBtn).toBeDisabled();

    // Motivo válido + conflicto 409 del backend
    fireEvent.change(within(dialog).getByTestId('assign-device-reason-input'), {
      target: { value: 'Reasignación por mantenimiento' },
    });
    expect(confirmBtn).toBeEnabled();
    fireEvent.click(confirmBtn);

    expect(await within(dialog).findByTestId('error-state')).toHaveTextContent(
      'Device TAB-017 is currently in active execution and cannot be reassigned',
    );
    expect(assignSpy).toHaveBeenCalledTimes(1);

    // Cancelar cierra sin reintentar
    fireEvent.click(within(dialog).getByTestId('cancel-assign-device-button'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
  });

  it('permite copiar token ficticio en DeviceTokenModal sin exponerlo en la confirmación y limpia al cerrar con Escape', async () => {
    setupAuthMock(['DISPOSITIVO_GESTIONAR']);
    const writeTextMock = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText: writeTextMock },
      configurable: true,
    });

    vi.spyOn(resourcesApi, 'provisionDevice').mockResolvedValueOnce({
      deviceId: 'd-tab044',
      code: 'TAB-044',
      deviceToken: 'dummy_test_token_only_for_unit_test_123',
      warning: 'Guarde este token de inmediato.',
    });

    render(<ResourcesView />);
    fireEvent.click(await screen.findByTestId('tab-devices'));
    fireEvent.click(await screen.findByTestId('provision-device-TAB-044'));

    await screen.findByTestId('device-token-display');
    expect(screen.getByText('Token aprovisionado')).toBeInTheDocument();

    const copyBtn = screen.getByTestId('copy-token-button');
    fireEvent.click(copyBtn);

    await waitFor(() => {
      expect(writeTextMock).toHaveBeenCalledWith(
        'dummy_test_token_only_for_unit_test_123',
      );
      expect(copyBtn).toHaveTextContent('Copiado al portapapeles');
    });
    expect(copyBtn).not.toHaveTextContent(
      'dummy_test_token_only_for_unit_test_123',
    );

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(
        screen.queryByTestId('device-token-display'),
      ).not.toBeInTheDocument();
    });
    expect(
      screen.queryByText('dummy_test_token_only_for_unit_test_123'),
    ).not.toBeInTheDocument();
  });
});
