import { describe, it, expect, beforeEach, vi } from 'vitest';
import {
  render,
  screen,
  waitFor,
  fireEvent,
  within,
} from '@testing-library/react';
import { OrganizationView } from './OrganizationView';
import { organizationApi } from '../../api/organization';
import {
  adminApi,
  type CapabilityCatalogItem,
  type ShiftCatalogItem,
} from '../../api/adminApi';
import * as useAuthModule from '../../context/useAuth';
import {
  ApiError,
  type Plant,
  type Area,
  type Workstation,
  type UserScope,
} from '../../api/types';

const mockPlants: Plant[] = [
  {
    id: 'pl-02',
    companyId: 'cmp-1',
    code: 'PL-02',
    name: 'Planta 2 - Mecanizado CNC',
    location: 'Sede Industrial Norte',
    status: 'ACTIVA',
  },
  {
    id: 'pl-04',
    companyId: 'cmp-1',
    code: 'PL-04',
    name: 'Planta 4 - Ensamble Hidráulico',
    location: 'Sede Industrial Sur',
    status: 'ACTIVA',
  },
];

const mockAreasPlanta2: Area[] = [
  {
    id: 'ar-mec',
    plantId: 'pl-02',
    code: 'ARE-MEC-01',
    name: 'Área Torneado y Fresado CNC',
    areaType: 'MECANIZADO',
    status: 'ACTIVA',
  },
];

const mockWorkstationsAreaMec: Workstation[] = [
  {
    id: 'ws-14',
    areaId: 'ar-mec',
    code: 'EST-CNC-014',
    name: 'Estación Centro Mecanizado 5 Ejes',
    workstationType: 'MAQUINA',
    status: 'ACTIVA',
  },
];

const mockShifts: ShiftCatalogItem[] = [
  {
    id: 'sh-1',
    companyId: 'cmp-1',
    code: 'T1',
    name: 'Turno Mañana',
    startTime: '06:00',
    endTime: '14:00',
    active: true,
  },
];

const mockCapabilities: CapabilityCatalogItem[] = [
  {
    id: 'cap-1',
    code: 'CNC_5_EJES',
    name: 'Mecanizado 5 Ejes',
    description: 'Centro CNC 5 ejes',
  },
];

const mockAuthWith = (
  perms: string[],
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
    user: {
      id: 'u-1',
      username: 'admin.demo',
      workerName: 'Admin Demo',
      roles: ['ADMIN'],
      permissions: perms,
      scopes,
    },
    roles: ['ADMIN'],
    permissions: perms,
    scopes,
    activeScope: null,
    error: null,
    login: vi.fn(),
    logout: vi.fn(),
    hasPermission: (p: string) => perms.includes(p),
    hasAnyPermission: (ps: string[]) => ps.some((p) => perms.includes(p)),
    hasAllPermissions: (ps: string[]) => ps.every((p) => perms.includes(p)),
    hasRole: (r: string) => r === 'ADMIN',
    setActiveScope: vi.fn(),
    refreshSession: vi.fn(),
  });
};

describe('OrganizationView Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    mockAuthWith(['PLANTA_VER', 'ESTACION_VER', 'MAQUINA_VER']);
    vi.spyOn(adminApi, 'getShifts').mockResolvedValue(mockShifts);
    vi.spyOn(adminApi, 'getAdminCapabilities').mockResolvedValue(
      mockCapabilities,
    );
    vi.spyOn(adminApi, 'getWorkstationCapabilities').mockResolvedValue({
      resourceId: 'ws-14',
      resourceCode: 'EST-CNC-014',
      capabilityCodes: [],
    });
  });

  it('renders loading state initially', () => {
    vi.spyOn(organizationApi, 'getPlants').mockReturnValue(
      new Promise(() => {}),
    );

    render(<OrganizationView />);
    expect(screen.getByTestId('loading-state')).toBeInTheDocument();
    expect(screen.getByText('Cargando plantas...')).toBeInTheDocument();
  });

  it('renders error state on API failure and supports retry', async () => {
    const getPlantsSpy = vi
      .spyOn(organizationApi, 'getPlants')
      .mockRejectedValueOnce(new Error('Fallo de conexión'))
      .mockResolvedValueOnce(mockPlants);

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('error-state')).toBeInTheDocument();
    });
    expect(screen.getByText('Fallo de conexión')).toBeInTheDocument();

    const retryBtn = screen.getByTestId('error-retry-button');
    fireEvent.click(retryBtn);

    await waitFor(() => {
      expect(screen.getByTestId('plants-table')).toBeInTheDocument();
    });
    expect(getPlantsSpy).toHaveBeenCalledTimes(2);
  });

  it('renders empty state when user scope contains no plants', async () => {
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([]);

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('empty-state')).toBeInTheDocument();
    });
    expect(screen.getByText('No hay plantas disponibles')).toBeInTheDocument();
  });

  it('renders plants restricted by scope, loads areas on plant selection, and workstations on area click', async () => {
    // Only Planta 2 returned by backend scope filter
    const singleScopedPlants = [mockPlants[0]];
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(
      singleScopedPlants,
    );
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('plant-row-PL-02')).toBeInTheDocument();
    });

    // Verify PL-04 is NOT displayed because scope restricted it
    expect(screen.queryByTestId('plant-row-PL-04')).not.toBeInTheDocument();

    // Verify Area is loaded automatically for selected plant
    await waitFor(() => {
      expect(screen.getByTestId('area-card-ARE-MEC-01')).toBeInTheDocument();
    });

    // Verify Workstation is loaded automatically for selected area
    await waitFor(() => {
      expect(
        screen.getByTestId('workstation-card-EST-CNC-014'),
      ).toBeInTheDocument();
    });

    // Without manage permissions, creation/mutation controls must not appear
    expect(
      screen.queryByTestId('toggle-create-plant-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-create-area-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-create-workstation-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-create-shift-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-create-capability-btn'),
    ).not.toBeInTheDocument();
    expect(screen.queryByTestId('toggle-shift-T1')).not.toBeInTheDocument();
  });

  it('hides company-scoped creation actions (plant & shifts) when actor only has PLANT scope', async () => {
    mockAuthWith(
      ['PLANTA_VER', 'PLANTA_GESTIONAR', 'ESTACION_VER', 'ESTACION_GESTIONAR'],
      [
        {
          id: 'sc-pl',
          scopeType: 'PLANT',
          companyId: 'cmp-1',
          plantId: 'pl-02',
          areaId: null,
        },
      ],
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('plant-row-PL-02')).toBeInTheDocument();
    });

    // Plant & Shift creation/status require COMPANY scope on backend
    expect(
      screen.queryByTestId('toggle-create-plant-btn'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('toggle-create-shift-btn'),
    ).not.toBeInTheDocument();
    expect(screen.queryByTestId('toggle-shift-T1')).not.toBeInTheDocument();

    // Area & Workstation creation in scoped plant ARE allowed
    expect(screen.getByTestId('toggle-create-area-btn')).toBeInTheDocument();
    await waitFor(() => {
      expect(
        screen.getByTestId('toggle-create-workstation-btn'),
      ).toBeInTheDocument();
    });
  });

  it('allows creating Plant, Area, and Workstation when authorized with COMPANY scope', async () => {
    mockAuthWith([
      'PLANTA_VER',
      'PLANTA_GESTIONAR',
      'ESTACION_VER',
      'ESTACION_GESTIONAR',
    ]);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );
    const createPlantSpy = vi.spyOn(adminApi, 'createPlant').mockResolvedValue({
      id: 'pl-05',
      companyId: 'cmp-1',
      code: 'PL-05',
      name: 'Planta 5',
      status: 'ACTIVA',
    });
    const createAreaSpy = vi.spyOn(adminApi, 'createArea').mockResolvedValue({
      id: 'ar-new',
      plantId: 'pl-02',
      code: 'ARE-NEW',
      name: 'Área Nueva',
      areaType: 'CALIDAD',
      status: 'ACTIVA',
    });
    const createWsSpy = vi
      .spyOn(adminApi, 'createWorkstation')
      .mockResolvedValue({
        id: 'ws-new',
        areaId: 'ar-mec',
        code: 'EST-NEW',
        name: 'Estación Nueva',
        workstationType: 'INSPECCION',
        status: 'ACTIVA',
      });

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('plant-row-PL-02')).toBeInTheDocument();
    });

    // Create Plant
    fireEvent.click(screen.getByTestId('toggle-create-plant-btn'));
    fireEvent.change(screen.getByTestId('plant-code-input'), {
      target: { value: 'PL-05' },
    });
    fireEvent.change(screen.getByTestId('plant-name-input'), {
      target: { value: 'Planta 5' },
    });
    fireEvent.click(screen.getByTestId('submit-create-plant-btn'));

    await waitFor(() => {
      expect(createPlantSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          companyId: 'cmp-1',
          code: 'PL-05',
          name: 'Planta 5',
        }),
      );
    });

    // Create Area
    fireEvent.click(screen.getByTestId('toggle-create-area-btn'));
    fireEvent.change(screen.getByTestId('area-code-input'), {
      target: { value: 'ARE-NEW' },
    });
    fireEvent.change(screen.getByTestId('area-name-input'), {
      target: { value: 'Área Nueva' },
    });
    fireEvent.change(screen.getByTestId('area-type-select'), {
      target: { value: 'CALIDAD' },
    });
    fireEvent.click(screen.getByTestId('submit-create-area-btn'));

    await waitFor(() => {
      expect(createAreaSpy).toHaveBeenCalledWith('pl-05', {
        code: 'ARE-NEW',
        name: 'Área Nueva',
        areaType: 'CALIDAD',
      });
    });

    // Create Workstation
    fireEvent.click(screen.getByTestId('toggle-create-workstation-btn'));
    fireEvent.change(screen.getByTestId('workstation-code-input'), {
      target: { value: 'EST-NEW' },
    });
    fireEvent.change(screen.getByTestId('workstation-name-input'), {
      target: { value: 'Estación Nueva' },
    });
    fireEvent.change(screen.getByTestId('workstation-type-select'), {
      target: { value: 'INSPECCION' },
    });
    fireEvent.click(screen.getByTestId('submit-create-workstation-btn'));

    await waitFor(() => {
      expect(createWsSpy).toHaveBeenCalledWith({
        areaId: 'ar-mec',
        code: 'EST-NEW',
        name: 'Estación Nueva',
        workstationType: 'INSPECCION',
      });
    });
  });

  it('manages Shifts (create and toggle status) and Capabilities (create and assign to workstation)', async () => {
    mockAuthWith([
      'PLANTA_VER',
      'PLANTA_GESTIONAR',
      'ESTACION_VER',
      'ESTACION_GESTIONAR',
    ]);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );
    const createShiftSpy = vi.spyOn(adminApi, 'createShift').mockResolvedValue({
      id: 'sh-2',
      companyId: 'cmp-1',
      code: 'T2',
      name: 'Turno Tarde',
      startTime: '14:00',
      endTime: '22:00',
      active: true,
    });
    const toggleShiftSpy = vi
      .spyOn(adminApi, 'updateShiftStatus')
      .mockResolvedValue({ ...mockShifts[0], active: false });
    const assignWsCapSpy = vi
      .spyOn(adminApi, 'assignWorkstationCapabilities')
      .mockResolvedValue({
        resourceId: 'ws-14',
        resourceCode: 'EST-CNC-014',
        capabilityCodes: ['CNC_5_EJES'],
      });

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('shift-row-T1')).toBeInTheDocument();
      expect(
        screen.getByTestId('capability-row-CNC_5_EJES'),
      ).toBeInTheDocument();
    });

    // Toggle Shift status
    fireEvent.click(screen.getByTestId('toggle-shift-T1'));
    await waitFor(() => {
      expect(toggleShiftSpy).toHaveBeenCalledWith('sh-1', false);
    });

    // Create Shift
    fireEvent.click(screen.getByTestId('toggle-create-shift-btn'));
    fireEvent.change(screen.getByTestId('shift-code-input'), {
      target: { value: 'T2' },
    });
    fireEvent.change(screen.getByTestId('shift-name-input'), {
      target: { value: 'Turno Tarde' },
    });
    fireEvent.change(screen.getByTestId('shift-start-input'), {
      target: { value: '14:00' },
    });
    fireEvent.change(screen.getByTestId('shift-end-input'), {
      target: { value: '22:00' },
    });
    fireEvent.click(screen.getByTestId('submit-create-shift-btn'));
    await waitFor(() => {
      expect(createShiftSpy).toHaveBeenCalledWith({
        companyId: 'cmp-1',
        code: 'T2',
        name: 'Turno Tarde',
        startTime: '14:00',
        endTime: '22:00',
      });
    });

    // Global Capabilities catalog is read-only from UI (no runtime creation button)
    expect(
      screen.queryByTestId('toggle-create-capability-btn'),
    ).not.toBeInTheDocument();

    // Assign capability to workstation
    fireEvent.click(screen.getByTestId('ws-capabilities-btn-EST-CNC-014'));
    fireEvent.click(await screen.findByTestId('ws-cap-checkbox-CNC_5_EJES'));
    fireEvent.click(screen.getByTestId('save-ws-capabilities-btn'));
    await waitFor(() => {
      expect(assignWsCapSpy).toHaveBeenCalledWith('ws-14', ['CNC_5_EJES']);
      expect(screen.getByTestId('ws-capabilities-success')).toBeInTheDocument();
    });
  });

  it('displays ProblemDetail error when backend rejects a mutation with 403', async () => {
    mockAuthWith(['PLANTA_VER', 'PLANTA_GESTIONAR']);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );
    vi.spyOn(adminApi, 'createPlant').mockRejectedValue(
      new ApiError('Forbidden', 403, {
        status: 403,
        title: 'Forbidden',
        detail: 'No tiene permisos sobre la empresa destino',
        code: 'ACCESS_DENIED',
      }),
    );

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('plant-row-PL-02')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('toggle-create-plant-btn'));
    fireEvent.change(screen.getByTestId('plant-code-input'), {
      target: { value: 'PL-99' },
    });
    fireEvent.change(screen.getByTestId('plant-name-input'), {
      target: { value: 'Planta Bloqueada' },
    });
    fireEvent.click(screen.getByTestId('submit-create-plant-btn'));

    await waitFor(() => {
      expect(screen.getByTestId('org-mutation-error')).toHaveTextContent(
        'No tiene permisos sobre la empresa destino',
      );
    });
  });

  it('navigates plant -> area -> workstation hierarchy, distinguishes empty states, and opens forms without submitting', async () => {
    mockAuthWith(['PLANTA_VER', 'PLANTA_GESTIONAR', 'ESTACION_GESTIONAR']);
    const areaSinEstaciones: Area = {
      id: 'ar-vacia',
      plantId: 'pl-02',
      code: 'ARE-VAC-02',
      name: 'Área Inspección',
      areaType: 'CALIDAD',
      status: 'ACTIVA',
    };

    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockImplementation(
      async (plantId: string) =>
        plantId === 'pl-02' ? [mockAreasPlanta2[0], areaSinEstaciones] : [],
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockImplementation(
      async (areaId: string) =>
        areaId === 'ar-mec' ? mockWorkstationsAreaMec : [],
    );

    const createPlantSpy = vi.spyOn(adminApi, 'createPlant');
    const createAreaSpy = vi.spyOn(adminApi, 'createArea');
    const createWsSpy = vi.spyOn(adminApi, 'createWorkstation');

    render(<OrganizationView />);

    await waitFor(() => {
      expect(screen.getByTestId('org-hierarchy-breadcrumb')).toHaveTextContent(
        'Planta 2 - Mecanizado CNC',
      );
    });

    // Area 1 has workstations
    await waitFor(() => {
      expect(
        screen.getByTestId('workstation-card-EST-CNC-014'),
      ).toBeInTheDocument();
    });

    // Open and close creation forms without submitting
    fireEvent.click(screen.getByTestId('toggle-create-plant-btn'));
    expect(screen.getByTestId('create-plant-form')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('cancel-create-plant-btn'));
    expect(screen.queryByTestId('create-plant-form')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('toggle-create-area-btn'));
    expect(screen.getByTestId('create-area-form')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('cancel-create-area-btn'));
    expect(screen.queryByTestId('create-area-form')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('toggle-create-workstation-btn'));
    expect(screen.getByTestId('create-workstation-form')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('cancel-create-workstation-btn'));
    expect(
      screen.queryByTestId('create-workstation-form'),
    ).not.toBeInTheDocument();

    // Select area without workstations -> workstations-empty-state
    fireEvent.click(screen.getByTestId('area-card-ARE-VAC-02'));
    await waitFor(() => {
      expect(
        screen.getByTestId('workstations-empty-state'),
      ).toBeInTheDocument();
    });

    // Seleccionada es estado no clicable para PL-02 y botón Ver Áreas para PL-04
    const selectedBadge = screen.getByTestId('selected-plant-badge-PL-02');
    expect(selectedBadge.tagName).toBe('SPAN');
    expect(selectedBadge).toHaveTextContent('Seleccionada');
    expect(screen.getByTestId('plant-row-PL-02')).toHaveAttribute(
      'aria-current',
      'true',
    );
    expect(screen.getByTestId('select-plant-PL-04')).toHaveTextContent(
      'Ver Áreas',
    );

    // Select plant without areas -> areas-empty-state, workstations-no-area-state & coherent breadcrumb
    fireEvent.click(screen.getByTestId('select-plant-PL-04'));
    await waitFor(() => {
      expect(screen.getByTestId('areas-empty-state')).toBeInTheDocument();
      expect(
        screen.getByTestId('workstations-no-area-state'),
      ).toBeInTheDocument();
    });
    expect(screen.getByTestId('selected-plant-badge-PL-04')).toHaveTextContent(
      'Seleccionada',
    );
    expect(screen.getByTestId('select-plant-PL-02')).toHaveTextContent(
      'Ver Áreas',
    );
    const breadcrumbAfterEmpty = screen.getByTestId('org-hierarchy-breadcrumb');
    expect(breadcrumbAfterEmpty).toHaveTextContent('PL-04');
    expect(breadcrumbAfterEmpty).toHaveTextContent('Sin áreas registradas');
    expect(breadcrumbAfterEmpty).toHaveTextContent('Estaciones:—');

    expect(createPlantSpy).not.toHaveBeenCalled();
    expect(createAreaSpy).not.toHaveBeenCalled();
    expect(createWsSpy).not.toHaveBeenCalled();
  });

  it('abre Nueva planta en modal, valida campos, enfoca código y cierra con Cancelar o Escape sin crear', async () => {
    mockAuthWith(['PLANTA_VER', 'PLANTA_GESTIONAR']);
    const createPlantSpy = vi.spyOn(adminApi, 'createPlant');

    render(<OrganizationView />);

    const openBtn = await screen.findByTestId('toggle-create-plant-btn');
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByTestId('create-plant-form')).toBeInTheDocument();
    expect(within(dialog).getByText('Nueva planta')).toBeInTheDocument();
    expect(within(dialog).getByTestId('plant-code-input')).toHaveFocus();

    // Enviar con espacios en blanco muestra validación y no llama al API
    fireEvent.change(within(dialog).getByTestId('plant-code-input'), {
      target: { value: '   ' },
    });
    fireEvent.submit(within(dialog).getByTestId('create-plant-form'));
    expect(
      await within(dialog).findByTestId('org-mutation-error'),
    ).toHaveTextContent('Completa los campos obligatorios');
    expect(createPlantSpy).not.toHaveBeenCalled();

    // Cancelar cierra el modal y devuelve el foco al botón que lo abrió
    fireEvent.click(within(dialog).getByTestId('cancel-create-plant-btn'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createPlantSpy).not.toHaveBeenCalled();

    // Reabrir limpia campos previos y permite cerrar con Escape
    fireEvent.click(openBtn);
    const reopenedDialog = await screen.findByRole('dialog');
    expect(
      (
        within(reopenedDialog).getByTestId(
          'plant-code-input',
        ) as HTMLInputElement
      ).value,
    ).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createPlantSpy).not.toHaveBeenCalled();
  });

  it('organiza Turnos operativos y Capacidades en grid, diferenciando Desactivar y conservando columnas y estados', async () => {
    mockAuthWith([
      'PLANTA_VER',
      'PLANTA_GESTIONAR',
      'ESTACION_VER',
      'ESTACION_GESTIONAR',
    ]);
    vi.spyOn(adminApi, 'getShifts').mockResolvedValue([
      ...mockShifts,
      {
        id: 'sh-2',
        companyId: 'cmp-1',
        code: 'T2',
        name: 'Turno Noche',
        startTime: '22:00',
        endTime: '06:00',
        active: false,
      },
    ]);

    render(<OrganizationView />);

    const catalogGrid = await screen.findByTestId('org-catalog-grid');
    const shiftsSection = within(catalogGrid).getByTestId('shifts-section');
    const capSection = within(catalogGrid).getByTestId('capabilities-section');

    // Columnas de Turnos operativos y diferenciación de acción sensible
    const shiftsTable = within(shiftsSection).getByRole('table', {
      name: 'Turnos operativos',
    });
    expect(
      within(shiftsTable)
        .getAllByRole('columnheader')
        .map((th) => th.textContent?.trim()),
    ).toEqual(['Código', 'Nombre', 'Horario', 'Estado', 'Acción']);

    const deactivateBtn = within(shiftsSection).getByTestId('toggle-shift-T1');
    expect(deactivateBtn).toHaveTextContent('Desactivar');
    expect(deactivateBtn).toHaveClass('meca-org-btn--danger');

    const activateBtn = within(shiftsSection).getByTestId('toggle-shift-T2');
    expect(activateBtn).toHaveTextContent('Activar');
    expect(activateBtn).toHaveClass('meca-org-btn--ok');

    // Catálogo de capacidades de solo lectura con columnas completas
    expect(capSection).toHaveTextContent('Catálogo global · Solo lectura');
    const capTable = within(capSection).getByRole('table', {
      name: 'Catálogo global de capacidades',
    });
    expect(
      within(capTable)
        .getAllByRole('columnheader')
        .map((th) => th.textContent?.trim()),
    ).toEqual(['Código', 'Nombre', 'Descripción']);
  });

  it('abre Nueva área en modal, muestra planta seleccionada, valida campos, enfoca código y cierra con Cancelar o Escape sin crear', async () => {
    mockAuthWith(['PLANTA_VER', 'PLANTA_GESTIONAR']);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    const createAreaSpy = vi.spyOn(adminApi, 'createArea');

    render(<OrganizationView />);

    const openBtn = await screen.findByTestId('toggle-create-area-btn');
    openBtn.focus();
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveAttribute('aria-modal', 'true');
    expect(within(dialog).getByText('Nueva área')).toBeInTheDocument();
    expect(within(dialog).getByTestId('area-plant-context')).toHaveTextContent(
      `${mockPlants[0].name} (${mockPlants[0].code})`,
    );
    expect(within(dialog).getByTestId('area-code-input')).toHaveFocus();

    // Enviar con espacios en blanco muestra validación y no llama al API
    fireEvent.change(within(dialog).getByTestId('area-code-input'), {
      target: { value: '   ' },
    });
    fireEvent.submit(within(dialog).getByTestId('create-area-form'));
    expect(
      await within(dialog).findByTestId('org-mutation-error'),
    ).toHaveTextContent('Completa los campos obligatorios');
    expect(createAreaSpy).not.toHaveBeenCalled();

    // Cancelar cierra el modal y devuelve el foco al botón que lo abrió
    fireEvent.click(within(dialog).getByTestId('cancel-create-area-btn'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    await waitFor(() => {
      expect(openBtn).toHaveFocus();
    });
    expect(createAreaSpy).not.toHaveBeenCalled();

    // Reabrir limpia campos previos y permite cerrar con Escape
    fireEvent.click(openBtn);
    const reopenedDialog = await screen.findByRole('dialog');
    expect(
      (
        within(reopenedDialog).getByTestId(
          'area-code-input',
        ) as HTMLInputElement
      ).value,
    ).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createAreaSpy).not.toHaveBeenCalled();
  });

  it('abre Nuevo turno en modal, conserva horarios por defecto, valida campos y cierra con Cancelar o Escape sin crear', async () => {
    mockAuthWith(['PLANTA_VER', 'PLANTA_GESTIONAR']);
    const createShiftSpy = vi.spyOn(adminApi, 'createShift');

    render(<OrganizationView />);

    const openBtn = await screen.findByTestId('toggle-create-shift-btn');
    openBtn.focus();
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveAttribute('aria-modal', 'true');
    expect(within(dialog).getByText('Nuevo turno')).toBeInTheDocument();
    expect(within(dialog).getByTestId('shift-code-input')).toHaveFocus();
    expect(
      (within(dialog).getByTestId('shift-start-input') as HTMLInputElement)
        .value,
    ).toBe('06:00');
    expect(
      (within(dialog).getByTestId('shift-end-input') as HTMLInputElement).value,
    ).toBe('14:00');

    // Enviar con espacios en blanco muestra validación y no llama al API
    fireEvent.change(within(dialog).getByTestId('shift-code-input'), {
      target: { value: '   ' },
    });
    fireEvent.submit(within(dialog).getByTestId('create-shift-form'));
    expect(
      await within(dialog).findByTestId('org-mutation-error'),
    ).toHaveTextContent('Completa los campos obligatorios');
    expect(createShiftSpy).not.toHaveBeenCalled();

    // Cancelar cierra el modal y devuelve el foco al botón que lo abrió
    fireEvent.click(within(dialog).getByTestId('cancel-create-shift-btn'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    await waitFor(() => {
      expect(openBtn).toHaveFocus();
    });
    expect(createShiftSpy).not.toHaveBeenCalled();

    // Reabrir limpia campos previos y permite cerrar con Escape
    fireEvent.click(openBtn);
    const reopenedDialog = await screen.findByRole('dialog');
    expect(
      (
        within(reopenedDialog).getByTestId(
          'shift-code-input',
        ) as HTMLInputElement
      ).value,
    ).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createShiftSpy).not.toHaveBeenCalled();
  });

  it('abre Nueva estación en modal, muestra planta y área destino, valida campos y cierra con Cancelar o Escape sin crear', async () => {
    mockAuthWith(['PLANTA_VER', 'ESTACION_VER', 'ESTACION_GESTIONAR']);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    const createWsSpy = vi.spyOn(adminApi, 'createWorkstation');

    render(<OrganizationView />);

    const openBtn = await screen.findByTestId('toggle-create-workstation-btn');
    openBtn.focus();
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveAttribute('aria-modal', 'true');
    expect(within(dialog).getByText('Nueva estación')).toBeInTheDocument();
    expect(
      within(dialog).getByTestId('workstation-target-context'),
    ).toHaveTextContent(mockPlants[0].name);
    expect(
      within(dialog).getByTestId('workstation-target-context'),
    ).toHaveTextContent(mockAreasPlanta2[0].name);
    expect(within(dialog).getByTestId('workstation-code-input')).toHaveFocus();

    // Enviar con espacios en blanco muestra validación y no llama al API
    fireEvent.change(within(dialog).getByTestId('workstation-code-input'), {
      target: { value: '   ' },
    });
    fireEvent.submit(within(dialog).getByTestId('create-workstation-form'));
    expect(
      await within(dialog).findByTestId('org-mutation-error'),
    ).toHaveTextContent('Completa los campos obligatorios');
    expect(createWsSpy).not.toHaveBeenCalled();

    // Cancelar cierra el modal y devuelve el foco al botón que lo abrió
    fireEvent.click(
      within(dialog).getByTestId('cancel-create-workstation-btn'),
    );
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    await waitFor(() => {
      expect(openBtn).toHaveFocus();
    });
    expect(createWsSpy).not.toHaveBeenCalled();

    // Reabrir limpia campos previos y permite cerrar con Escape
    fireEvent.click(openBtn);
    const reopenedDialog = await screen.findByRole('dialog');
    expect(
      (
        within(reopenedDialog).getByTestId(
          'workstation-code-input',
        ) as HTMLInputElement
      ).value,
    ).toBe('');

    fireEvent.keyDown(window, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    expect(createWsSpy).not.toHaveBeenCalled();
  });

  it('pagina localmente estaciones de 5 en 5, filtra por búsqueda, cambia de área y abre Capacidades', async () => {
    mockAuthWith(['PLANTA_VER', 'ESTACION_VER', 'ESTACION_GESTIONAR']);
    const sevenWorkstations = Array.from({ length: 7 }, (_, idx) => {
      const n = String(idx + 1).padStart(2, '0');
      return {
        id: `ws-${n}`,
        areaId: 'ar-mec',
        code: `EST-${n}`,
        name: idx < 5 ? `Torno CNC ${n}` : `Fresadora CNC ${n}`,
        workstationType: 'MAQUINA' as const,
        status: 'ACTIVA' as const,
      };
    });
    const secondArea = {
      id: 'ar-vac',
      plantId: 'pl-02',
      code: 'ARE-VAC',
      name: 'Área Vacía',
      areaType: 'CALIDAD' as const,
      status: 'ACTIVA' as const,
    };

    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue([
      mockAreasPlanta2[0],
      secondArea,
    ]);
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockImplementation(
      async (areaId: string) => (areaId === 'ar-mec' ? sevenWorkstations : []),
    );

    render(<OrganizationView />);

    // Página 1 muestra 5 estaciones de 7
    expect(
      await screen.findByTestId('workstation-card-EST-01'),
    ).toBeInTheDocument();
    expect(screen.getByTestId('workstation-card-EST-05')).toBeInTheDocument();
    expect(
      screen.queryByTestId('workstation-card-EST-06'),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId('workstations-range-summary')).toHaveTextContent(
      'Mostrando 1–5 de 7 estaciones',
    );
    expect(screen.getByTestId('workstations-pagination')).toHaveTextContent(
      'Página 1 de 2 (paginación local)',
    );

    // Siguiente página muestra 6–7
    fireEvent.click(screen.getByTestId('workstations-next-page'));
    expect(screen.getByTestId('workstation-card-EST-06')).toBeInTheDocument();
    expect(screen.getByTestId('workstation-card-EST-07')).toBeInTheDocument();
    expect(
      screen.queryByTestId('workstation-card-EST-01'),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId('workstations-range-summary')).toHaveTextContent(
      'Mostrando 6–7 de 7 estaciones',
    );

    // Buscar vuelve a página 1 y filtra antes de paginar
    const searchInput = screen.getByTestId('workstations-search-input');
    fireEvent.change(searchInput, { target: { value: 'Fresadora' } });
    expect(screen.getByTestId('workstations-range-summary')).toHaveTextContent(
      'Mostrando 1–2 de 2 estaciones (de 7 en el área)',
    );
    expect(screen.getByTestId('workstation-card-EST-06')).toBeInTheDocument();
    expect(
      screen.queryByTestId('workstations-pagination'),
    ).not.toBeInTheDocument();

    // Búsqueda sin resultados y botón Limpiar búsqueda
    fireEvent.change(searchInput, { target: { value: 'INEXISTENTE' } });
    expect(screen.getByTestId('workstations-search-empty')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('workstations-clear-search-btn'));
    expect(screen.getByTestId('workstation-card-EST-01')).toBeInTheDocument();

    // Abrir Capacidades desde una estación
    fireEvent.click(screen.getByTestId('ws-capabilities-btn-EST-01'));
    expect(screen.getByTestId('ws-capabilities-panel')).toHaveTextContent(
      'Asignar capacidades a Torno CNC 01 (EST-01)',
    );
    fireEvent.click(screen.getByTestId('cancel-ws-capabilities-btn'));

    // Cambiar de área a una sin estaciones muestra estado vacío
    fireEvent.click(screen.getByTestId('area-card-ARE-VAC'));
    expect(
      await screen.findByTestId('workstations-empty-state'),
    ).toBeInTheDocument();
  });

  it('abre Capacidades de estación en modal con búsqueda, selección accesible, cancelación sin guardar y guardado al confirmar', async () => {
    mockAuthWith(['PLANTA_VER', 'ESTACION_VER', 'ESTACION_GESTIONAR']);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      mockWorkstationsAreaMec,
    );
    const assignSpy = vi
      .spyOn(adminApi, 'assignWorkstationCapabilities')
      .mockResolvedValue({
        resourceId: 'ws-14',
        resourceCode: 'EST-CNC-014',
        capabilityCodes: ['CNC_5_EJES'],
      });

    render(<OrganizationView />);

    const openBtn = await screen.findByTestId(
      'ws-capabilities-btn-EST-CNC-014',
    );
    openBtn.focus();
    fireEvent.click(openBtn);

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveAttribute('aria-modal', 'true');
    expect(
      within(dialog).getByText('Capacidades de estación'),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByTestId('ws-caps-target-context'),
    ).toHaveTextContent('EST-CNC-014');
    expect(
      within(dialog).getByTestId('ws-caps-target-context'),
    ).toHaveTextContent('Los cambios se guardan al confirmar');

    const checkbox = (await within(dialog).findByTestId(
      'ws-cap-checkbox-CNC_5_EJES',
    )) as HTMLInputElement;
    expect(checkbox.checked).toBe(false);

    // Búsqueda por nombre/código y estado sin resultados
    const searchInput = within(dialog).getByTestId('ws-caps-search-input');
    fireEvent.change(searchInput, { target: { value: 'INEXISTENTE' } });
    expect(
      within(dialog).getByTestId('ws-caps-search-empty'),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByTestId('ws-caps-search-clear'));
    expect(
      within(dialog).getByTestId('ws-cap-checkbox-CNC_5_EJES'),
    ).toBeInTheDocument();

    // Seleccionar capacidad y cancelar no debe guardar
    fireEvent.click(within(dialog).getByTestId('ws-cap-checkbox-CNC_5_EJES'));
    expect(within(dialog).getByText('Seleccionada')).toBeInTheDocument();
    fireEvent.click(within(dialog).getByTestId('cancel-ws-capabilities-btn'));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    await waitFor(() => {
      expect(openBtn).toHaveFocus();
    });
    expect(assignSpy).not.toHaveBeenCalled();

    // Reabrir, seleccionar y guardar al confirmar
    fireEvent.click(openBtn);
    const reopened = await screen.findByRole('dialog');
    const reopenedCheckbox = (await within(reopened).findByTestId(
      'ws-cap-checkbox-CNC_5_EJES',
    )) as HTMLInputElement;
    expect(reopenedCheckbox.checked).toBe(false);
    fireEvent.click(reopenedCheckbox);
    fireEvent.click(within(reopened).getByTestId('save-ws-capabilities-btn'));

    await waitFor(() => {
      expect(assignSpy).toHaveBeenCalledWith('ws-14', ['CNC_5_EJES']);
    });
    expect(
      await screen.findByTestId('ws-capabilities-success'),
    ).toHaveTextContent('EST-CNC-014: CNC_5_EJES');
  });

  it('precarga capacidades existentes, guarda sin perder las previas, bloquea guardado si falla la carga y recarga al cambiar de estación', async () => {
    mockAuthWith(['PLANTA_VER', 'ESTACION_VER', 'ESTACION_GESTIONAR']);
    const twoCaps: CapabilityCatalogItem[] = [
      ...mockCapabilities,
      {
        id: 'cap-2',
        code: 'TORNO_CNC',
        name: 'Torneado CNC',
        description: 'Torneado de precisión',
      },
    ];
    const twoStations = [
      ...mockWorkstationsAreaMec,
      {
        id: 'ws-15',
        areaId: 'ar-mec',
        code: 'EST-TOR-015',
        name: 'Torno CNC 015',
        workstationType: 'MAQUINA' as const,
        status: 'ACTIVA' as const,
      },
    ];

    vi.spyOn(adminApi, 'getAdminCapabilities').mockResolvedValue(twoCaps);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlants[0]]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(
      mockAreasPlanta2,
    );
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue(
      twoStations,
    );

    const getWsCapsSpy = vi
      .spyOn(adminApi, 'getWorkstationCapabilities')
      .mockResolvedValueOnce({
        resourceId: 'ws-14',
        resourceCode: 'EST-CNC-014',
        capabilityCodes: ['TORNO_CNC'],
      })
      .mockRejectedValueOnce(new Error('Error al consultar estación'))
      .mockResolvedValueOnce({
        resourceId: 'ws-15',
        resourceCode: 'EST-TOR-015',
        capabilityCodes: ['CNC_5_EJES'],
      });

    const assignSpy = vi
      .spyOn(adminApi, 'assignWorkstationCapabilities')
      .mockResolvedValue({
        resourceId: 'ws-14',
        resourceCode: 'EST-CNC-014',
        capabilityCodes: ['TORNO_CNC', 'CNC_5_EJES'],
      });

    render(<OrganizationView />);

    // 1. Abrir ws-14 -> debe precargar TORNO_CNC y conservarla al añadir CNC_5_EJES
    fireEvent.click(
      await screen.findByTestId('ws-capabilities-btn-EST-CNC-014'),
    );
    const dialog1 = await screen.findByRole('dialog');
    const cbTorno = (await within(dialog1).findByTestId(
      'ws-cap-checkbox-TORNO_CNC',
    )) as HTMLInputElement;
    const cbCnc = within(dialog1).getByTestId(
      'ws-cap-checkbox-CNC_5_EJES',
    ) as HTMLInputElement;
    expect(cbTorno.checked).toBe(true);
    expect(cbCnc.checked).toBe(false);

    fireEvent.click(cbCnc);
    fireEvent.click(within(dialog1).getByTestId('save-ws-capabilities-btn'));

    await waitFor(() => {
      expect(assignSpy).toHaveBeenCalledWith('ws-14', [
        'TORNO_CNC',
        'CNC_5_EJES',
      ]);
    });

    // 2. Cambiar a ws-15 con error de carga -> debe mostrar error y deshabilitar Guardar
    fireEvent.click(
      await screen.findByTestId('ws-capabilities-btn-EST-TOR-015'),
    );
    const dialog2 = await screen.findByRole('dialog');
    expect(
      await within(dialog2).findByTestId('ws-caps-load-error'),
    ).toHaveTextContent('Error al consultar estación');
    expect(
      within(dialog2).getByTestId('save-ws-capabilities-btn'),
    ).toBeDisabled();

    // 3. Reintentar en ws-15 -> carga sus capacidades propias sin arrastrar selección de ws-14
    fireEvent.click(within(dialog2).getByTestId('ws-caps-retry-btn'));
    const cbCncWs15 = (await within(dialog2).findByTestId(
      'ws-cap-checkbox-CNC_5_EJES',
    )) as HTMLInputElement;
    const cbTornoWs15 = within(dialog2).getByTestId(
      'ws-cap-checkbox-TORNO_CNC',
    ) as HTMLInputElement;
    expect(cbCncWs15.checked).toBe(true);
    expect(cbTornoWs15.checked).toBe(false);
    expect(getWsCapsSpy).toHaveBeenCalledTimes(3);
  });
});
