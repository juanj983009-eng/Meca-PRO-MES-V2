import { describe, it, expect, beforeEach, vi } from 'vitest';
import {
  render,
  screen,
  waitFor,
  fireEvent,
  within,
} from '@testing-library/react';
import { MaintenanceWorkspacePage } from '../pages/MaintenanceWorkspacePage';
import { maintenanceApi } from '../../../api/maintenanceApi';
import { resourcesApi } from '../../../api/resources';
import { identityApi } from '../../../api/identity';
import * as useAuthModule from '../../../context/useAuth';
import type { AuthContextType } from '../../../context/authContextDef';
import {
  ApiError,
  type FailureReport,
  type FailureReportDetail,
  type Machine,
  type MachineMaintenanceHistory,
  type User,
  type Worker,
} from '../../../api/types';

const mockMachines: Machine[] = [
  {
    id: 'mach-1',
    companyId: 'comp-1',
    code: 'CNC-01',
    name: 'Torno CNC Haas',
    machineType: 'TORNO_CNC',
    operationalStatus: 'DISPONIBLE',
    active: true,
  },
];

const mockWorkers: Worker[] = [
  {
    id: 'worker-tech-1',
    companyId: 'comp-1',
    employeeCode: 'MNT-01',
    firstName: 'Marcos',
    lastName: 'Ramos',
    documentNumber: '12345678',
    active: true,
  },
];

const mockReports: FailureReport[] = [
  {
    id: 'rep-1',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    workstationId: 'ws-1',
    machineId: 'mach-1',
    operationExecutionId: null,
    downtimeEventId: null,
    code: 'FALLA-2026-0001',
    symptomDescription: 'Ruido fuerte en cabezal principal',
    category: 'MECANICA',
    severity: 'HIGH',
    status: 'REPORTED',
    requiresMachineBlocking: true,
    reportedAt: '2026-10-22T09:00:00Z',
    reportedByUserId: 'user-1',
    reportedByWorkerId: null,
    acknowledgedAt: null,
    acknowledgedByUserId: null,
    assignedToWorkerId: null,
    assignedAt: null,
    assignedByUserId: null,
    resolvedAt: null,
    resolvedByUserId: null,
    closedAt: null,
    closedByUserId: null,
    cancellationReason: null,
    cancelledAt: null,
    cancelledByUserId: null,
  },
  {
    id: 'rep-2',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    workstationId: 'ws-1',
    machineId: 'mach-1',
    operationExecutionId: null,
    downtimeEventId: null,
    code: 'FALLA-2026-0002',
    symptomDescription: 'Alarma de servo eje X',
    category: 'CONTROL',
    severity: 'CRITICAL',
    status: 'IN_PROGRESS',
    requiresMachineBlocking: true,
    reportedAt: '2026-10-22T10:00:00Z',
    reportedByUserId: 'user-1',
    reportedByWorkerId: null,
    acknowledgedAt: null,
    acknowledgedByUserId: null,
    assignedToWorkerId: 'worker-tech-1',
    assignedAt: '2026-10-22T10:05:00Z',
    assignedByUserId: 'user-lead',
    resolvedAt: null,
    resolvedByUserId: null,
    closedAt: null,
    closedByUserId: null,
    cancellationReason: null,
    cancelledAt: null,
    cancelledByUserId: null,
  },
  {
    id: 'rep-3',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    workstationId: 'ws-1',
    machineId: 'mach-1',
    operationExecutionId: null,
    downtimeEventId: null,
    code: 'FALLA-2026-0003',
    symptomDescription: 'Fuga menor de refrigerante',
    category: 'REFRIGERACION',
    severity: 'MEDIUM',
    status: 'RESOLVED',
    requiresMachineBlocking: true,
    reportedAt: '2026-10-22T11:00:00Z',
    reportedByUserId: 'user-1',
    reportedByWorkerId: null,
    acknowledgedAt: null,
    acknowledgedByUserId: null,
    assignedToWorkerId: 'worker-tech-1',
    assignedAt: '2026-10-22T11:05:00Z',
    assignedByUserId: 'user-lead',
    resolvedAt: '2026-10-22T12:00:00Z',
    resolvedByUserId: 'user-tech',
    closedAt: null,
    closedByUserId: null,
    cancellationReason: null,
    cancelledAt: null,
    cancelledByUserId: null,
  },
];

const mockDetailInProgress: FailureReportDetail = {
  report: mockReports[1],
  interventions: [
    {
      id: 'int-1',
      failureReportId: 'rep-2',
      machineId: 'mach-1',
      technicianWorkerId: 'worker-tech-1',
      technicianUserId: 'user-tech',
      startedAt: '2026-10-22T10:10:00Z',
      endedAt: null,
      diagnosis: null,
      actionsPerformed: null,
      observations: 'Inspección inicial',
      result: 'IN_PROGRESS',
    },
  ],
  release: null,
};

function setupAuth(
  permissions: string[],
  scopeType: 'COMPANY' | 'PLANT' = 'COMPANY',
) {
  const scope =
    scopeType === 'COMPANY'
      ? {
          id: 'scope-1',
          scopeType: 'COMPANY' as const,
          companyId: 'comp-1',
          plantId: null,
          areaId: null,
        }
      : {
          id: 'scope-2',
          scopeType: 'PLANT' as const,
          companyId: null,
          plantId: 'plant-1',
          areaId: null,
        };

  const user: User = {
    id: 'user-1',
    username: 'marcos.mantenimiento',
    workerName: 'Marcos Ramos',
    roles: ['MANTENIMIENTO_RESPONSABLE'],
    permissions,
    scopes: [scope],
  };

  vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
    user,
    loading: false,
    authenticated: true,
    roles: user.roles,
    permissions: user.permissions,
    scopes: user.scopes,
    activeScope: scope,
    error: null,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(),
    setActiveScope: vi.fn(),
    hasPermission: (p: string) => permissions.includes(p),
    hasAnyPermission: (ps: string[]) => ps.some((p) => permissions.includes(p)),
    hasAllPermissions: (ps: string[]) =>
      ps.every((p) => permissions.includes(p)),
    hasRole: vi.fn(),
  } as unknown as AuthContextType);
}

describe('MaintenanceWorkspacePage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    window.history.pushState({}, '', '/maintenance');
    vi.spyOn(maintenanceApi, 'listFailureReports').mockResolvedValue(
      mockReports,
    );
    vi.spyOn(maintenanceApi, 'getFailureReportDetail').mockResolvedValue(
      mockDetailInProgress,
    );
    vi.spyOn(resourcesApi, 'getMachines').mockResolvedValue(mockMachines);
    vi.spyOn(maintenanceApi, 'listTechnicians').mockResolvedValue(mockWorkers);
  });

  it('denies access when user lacks MANTENIMIENTO_VER and MANTENIMIENTO_REPORTAR', () => {
    setupAuth([]);
    render(<MaintenanceWorkspacePage />);
    expect(screen.getByTestId('maintenance-access-denied')).toBeInTheDocument();
  });

  it('renders queue, KPIs, and enforces RBAC button visibility (technician cannot assign or release)', async () => {
    setupAuth([
      'MANTENIMIENTO_VER',
      'MANTENIMIENTO_REPORTAR',
      'MANTENIMIENTO_INTERVENIR',
    ]);
    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('failure-reports-table')).toBeInTheDocument();
    });

    expect(screen.getByTestId('kpi-open-reports')).toHaveTextContent('1');
    expect(screen.getByTestId('kpi-in-progress-reports')).toHaveTextContent(
      '1',
    );
    expect(screen.getByTestId('kpi-pending-release')).toHaveTextContent('1');

    // Technician can start intervention on REPORTED, finish IN_PROGRESS, but CANNOT assign or release
    expect(screen.getByTestId('btn-start-int-rep-1')).toBeInTheDocument();
    expect(screen.getByTestId('btn-finish-int-rep-2')).toBeInTheDocument();
    expect(screen.queryByTestId('btn-assign-rep-1')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-release-rep-3')).not.toBeInTheDocument();
  });

  it('opens ReportFailureModal, submits report, and displays ProblemDetail errors cleanly', async () => {
    setupAuth(['MANTENIMIENTO_VER', 'MANTENIMIENTO_REPORTAR']);
    const reportSpy = vi
      .spyOn(maintenanceApi, 'reportFailure')
      .mockRejectedValueOnce(
        new ApiError('Conflict', 409, {
          status: 409,
          code: 'MACHINE_ALREADY_HAS_ACTIVE_FAILURE',
          detail: 'La máquina ya tiene una falla bloqueante activa.',
        }),
      )
      .mockResolvedValueOnce({
        ...mockReports[0],
        id: 'rep-new',
        code: 'FALLA-2026-0099',
      });

    render(<MaintenanceWorkspacePage />);
    await waitFor(() => {
      expect(screen.getByTestId('btn-open-report-failure')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-report-failure'));
    fireEvent.change(screen.getByTestId('report-failure-symptom-input'), {
      target: { value: 'Fuga de aceite hidráulico' },
    });
    fireEvent.click(screen.getByTestId('submit-report-failure'));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        /falla bloqueante activ/i,
      );
    });

    fireEvent.click(screen.getByTestId('submit-report-failure'));
    await waitFor(() => {
      expect(reportSpy).toHaveBeenCalledTimes(2);
      expect(
        screen.getByTestId('maintenance-feedback-banner'),
      ).toHaveTextContent('FALLA-2026-0099');
    });
  });

  it('allows authorized responsible to release a RESOLVED machine via ReleaseMachineModal', async () => {
    setupAuth([
      'MANTENIMIENTO_VER',
      'MANTENIMIENTO_ASIGNAR',
      'MANTENIMIENTO_INTERVENIR',
      'MANTENIMIENTO_CERRAR',
      'MANTENIMIENTO_LIBERAR',
    ]);
    const releaseSpy = vi
      .spyOn(maintenanceApi, 'releaseMachine')
      .mockResolvedValue({
        id: 'rel-1',
        failureReportId: 'rep-3',
        machineId: 'mach-1',
        releasedByUserId: 'user-1',
        releasedAt: '2026-10-22T12:30:00Z',
        verificationNotes: 'Pruebas en vacío conformes y guardas instaladas',
        observations: null,
      });

    render(<MaintenanceWorkspacePage />);
    await waitFor(() => {
      expect(screen.getByTestId('btn-release-rep-3')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-release-rep-3'));
    fireEvent.change(screen.getByTestId('release-machine-notes-input'), {
      target: { value: 'Pruebas en vacío conformes y guardas instaladas' },
    });
    fireEvent.click(screen.getByTestId('submit-release-machine'));

    await waitFor(() => {
      expect(releaseSpy).toHaveBeenCalledWith('rep-3', {
        verificationNotes: 'Pruebas en vacío conformes y guardas instaladas',
        observations: undefined,
      });
    });
  });

  it('loads MachineHistoryTab when selecting a machine', async () => {
    setupAuth(['MANTENIMIENTO_VER'], 'PLANT');
    const mockHistory: MachineMaintenanceHistory = {
      machineId: 'mach-1',
      reports: [mockDetailInProgress],
    };
    const historySpy = vi
      .spyOn(maintenanceApi, 'getMachineHistory')
      .mockResolvedValue(mockHistory);

    render(<MaintenanceWorkspacePage />);
    await waitFor(() => {
      expect(screen.getByTestId('tab-maintenance-history')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-maintenance-history'));
    fireEvent.change(screen.getByTestId('history-machine-select'), {
      target: { value: 'mach-1' },
    });

    await waitFor(() => {
      expect(historySpy).toHaveBeenCalledWith('mach-1');
      expect(
        screen.getByTestId('machine-history-timeline'),
      ).toBeInTheDocument();
      expect(screen.getByText('FALLA-2026-0002')).toBeInTheDocument();
    });
  });

  it('allows MANTENIMIENTO_REPORTAR-only users to load machines and open ReportFailureModal without calling listFailureReports', async () => {
    setupAuth(['MANTENIMIENTO_REPORTAR']);
    const listSpy = vi.spyOn(maintenanceApi, 'listFailureReports');
    const machinesSpy = vi.spyOn(resourcesApi, 'getMachines');

    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-report-failure')).toBeInTheDocument();
    });

    expect(listSpy).not.toHaveBeenCalled();
    expect(machinesSpy).toHaveBeenCalledTimes(1);
    expect(
      screen.queryByTestId('failure-reports-table'),
    ).not.toBeInTheDocument();
  });

  it('queries technicians per selected report area under PLANT filter, switches reports without stale candidates, and shows errors explicitly', async () => {
    const identityWorkersSpy = vi.spyOn(identityApi, 'getWorkers');
    const techSpy = vi
      .spyOn(maintenanceApi, 'listTechnicians')
      .mockResolvedValueOnce([
        {
          id: 'w-cmp-1',
          employeeCode: 'W-MNT-001',
          firstName: 'Marcos',
          lastName: 'Corporativo',
          active: true,
        },
        {
          id: 'w-area-a',
          employeeCode: 'W-ARE-A',
          firstName: 'Elena',
          lastName: 'AreaA',
          active: true,
        },
      ])
      .mockResolvedValueOnce([
        {
          id: 'w-cmp-1',
          employeeCode: 'W-MNT-001',
          firstName: 'Marcos',
          lastName: 'Corporativo',
          active: true,
        },
        {
          id: 'w-area-b',
          employeeCode: 'W-ARE-B',
          firstName: 'Diego',
          lastName: 'AreaB',
          active: true,
        },
      ])
      .mockRejectedValueOnce(new Error('Fallo de red al consultar técnicos'));

    vi.spyOn(maintenanceApi, 'listFailureReports').mockResolvedValue([
      {
        ...mockReports[0],
        id: 'rep-area-a',
        code: 'FR-AREA-A',
        companyId: 'cmp-1',
        plantId: 'pl-02',
        areaId: 'area-a',
        assignedToWorkerId: 'w-hist-inactive',
        assignedToWorkerDisplay: 'W-HIST-99 — Julio Histórico',
      },
      {
        ...mockReports[0],
        id: 'rep-area-b',
        code: 'FR-AREA-B',
        companyId: 'cmp-1',
        plantId: 'pl-02',
        areaId: 'area-b',
        assignedToWorkerId: null,
        assignedToWorkerDisplay: null,
      },
    ]);
    setupAuth(['MANTENIMIENTO_VER', 'MANTENIMIENTO_ASIGNAR']);
    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('failure-reports-table')).toBeInTheDocument();
    });

    expect(identityWorkersSpy).not.toHaveBeenCalled();
    expect(techSpy).not.toHaveBeenCalled();
    expect(screen.getByText('W-HIST-99 — Julio Histórico')).toBeInTheDocument();

    // 1. Open Area A report while general filter is PLANT-only -> queries area-a
    fireEvent.click(screen.getByTestId('btn-assign-rep-area-a'));
    const selectA = await screen.findByTestId(
      'assign-technician-worker-select',
    );
    expect(techSpy).toHaveBeenLastCalledWith({
      companyId: 'cmp-1',
      plantId: 'pl-02',
      areaId: 'area-a',
    });
    fireEvent.click(
      screen.getByRole('combobox', { name: /Técnico asignado/i }),
    );
    expect(
      screen.getByRole('option', { name: 'W-MNT-001 — Marcos Corporativo' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: 'W-ARE-A — Elena AreaA' }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('option', { name: 'W-ARE-B — Diego AreaB' }),
    ).not.toBeInTheDocument();
    expect(selectA).toBeInTheDocument();

    // Close and open Area B report -> queries area-b and does NOT reuse Area A candidates
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    fireEvent.click(screen.getByTestId('btn-assign-rep-area-b'));
    const selectB = await screen.findByTestId(
      'assign-technician-worker-select',
    );
    expect(techSpy).toHaveBeenLastCalledWith({
      companyId: 'cmp-1',
      plantId: 'pl-02',
      areaId: 'area-b',
    });
    expect(selectB).toBeInTheDocument();
    fireEvent.click(
      screen.getByRole('combobox', { name: /Técnico asignado/i }),
    );
    expect(
      screen.getByRole('option', { name: 'W-ARE-B — Diego AreaB' }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('option', { name: 'W-ARE-A — Elena AreaA' }),
    ).not.toBeInTheDocument();

    // 3. Query error renders explicit alert instead of silent "no candidates"
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    fireEvent.click(screen.getByTestId('btn-assign-rep-area-a'));
    expect(
      await screen.findByTestId('technicians-load-error'),
    ).toHaveTextContent('Fallo de red al consultar técnicos');
  });

  it('filtra, ordena por severidad y pagina localmente la bandeja de fallas', async () => {
    const manyReports: FailureReport[] = Array.from(
      { length: 12 },
      (_, idx) => {
        const num = idx + 1;
        const padded = String(num).padStart(2, '0');
        return {
          ...mockReports[0],
          id: `rep-pag-${padded}`,
          code: `FALLA-2026-00${padded}`,
          symptomDescription: `Síntoma de prueba ${padded}`,
          severity: num === 12 ? 'CRITICAL' : 'LOW',
          status: num === 12 ? 'IN_PROGRESS' : 'REPORTED',
          requiresMachineBlocking: num === 12,
        };
      },
    );

    vi.spyOn(maintenanceApi, 'listFailureReports').mockResolvedValue(
      manyReports,
    );
    setupAuth(['MANTENIMIENTO_VER']);
    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('queue-summary')).toHaveTextContent(
        'Mostrando 1–10 de 12',
      );
    });

    fireEvent.click(screen.getByTestId('queue-next-page'));
    expect(screen.getByTestId('queue-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('Bloqueante')).toBeInTheDocument();

    const table = screen.getByTestId('failure-reports-table');
    const sevHeader = within(table).getByRole('columnheader', {
      name: /Severidad/i,
    });
    expect(sevHeader).toHaveAttribute('aria-sort', 'none');
    fireEvent.click(within(sevHeader).getByRole('button'));
    expect(sevHeader).toHaveAttribute('aria-sort', 'descending');

    fireEvent.change(screen.getByTestId('queue-filter-severity'), {
      target: { value: 'CRITICAL' },
    });
    expect(screen.getByTestId('queue-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );

    fireEvent.click(screen.getByTestId('queue-clear-filters'));
    expect(screen.getByTestId('queue-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
  });

  it('muestra intervenciones activas con jerarquía, ordenamiento y paginación local', async () => {
    const activeReports: FailureReport[] = Array.from(
      { length: 12 },
      (_, idx) => {
        const num = idx + 1;
        const padded = String(num).padStart(2, '0');
        return {
          ...mockReports[1],
          id: `rep-act-${padded}`,
          code: `FALLA-2026-A0${padded}`,
          symptomDescription: `Intervención activa ${padded}`,
          severity: num === 12 ? 'CRITICAL' : 'HIGH',
          assignedToWorkerDisplay: 'W-MNT-001 — Marcos Mantenimiento',
        };
      },
    );

    vi.spyOn(maintenanceApi, 'listFailureReports').mockResolvedValue(
      activeReports,
    );
    vi.spyOn(maintenanceApi, 'getFailureReportDetail').mockImplementation(
      async (id) => ({
        report: activeReports.find((r) => r.id === id) || activeReports[0],
        interventions: [
          {
            ...mockDetailInProgress.interventions[0],
            id: `int-${id}`,
            failureReportId: id,
            technicianWorkerDisplay: 'W-MNT-001 — Marcos Mantenimiento',
          },
        ],
        release: null,
      }),
    );

    setupAuth(['MANTENIMIENTO_VER', 'MANTENIMIENTO_INTERVENIR']);
    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(
        screen.getByTestId('tab-maintenance-interventions'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-maintenance-interventions'));
    const table = await screen.findByTestId('active-interventions-table');
    expect(
      within(table).getByText('Intervención activa 01'),
    ).toBeInTheDocument();
    expect(within(table).getByText('FALLA-2026-A001')).toBeInTheDocument();
    expect(
      screen.getByTestId('interventions-pagination-info'),
    ).toHaveTextContent('Mostrando 1–10 de 12');

    fireEvent.click(screen.getByTestId('interventions-next-page'));
    expect(
      screen.getByTestId('interventions-pagination-info'),
    ).toHaveTextContent('Mostrando 11–12 de 12');

    const sevHeader = within(
      screen.getByTestId('active-interventions-table'),
    ).getByRole('columnheader', { name: /Severidad/i });
    expect(sevHeader).toHaveAttribute('aria-sort', 'none');
    fireEvent.click(within(sevHeader).getByRole('button'));
    expect(sevHeader).toHaveAttribute('aria-sort', 'descending');
  });

  it('cubre historial sin selección, sin datos y con datos (secuencia y paginación local)', async () => {
    const manyMachines: Machine[] = Array.from({ length: 10 }, (_, idx) => ({
      ...mockMachines[0],
      id: `mach-${idx + 1}`,
      code: `DEMO-MAQ-${String(idx + 1).padStart(2, '0')}`,
      name: `Máquina Demo ${idx + 1}`,
    }));

    const fullHistory: MachineMaintenanceHistory = {
      machineId: 'mach-1',
      reports: Array.from({ length: 11 }, (_, idx) => {
        const num = idx + 1;
        return {
          report: {
            ...mockReports[2],
            id: `hist-rep-${num}`,
            code: `FALLA-2026-H${String(num).padStart(2, '0')}`,
            symptomDescription: `Falla histórica ${num}`,
            status: 'CLOSED',
          },
          interventions: [
            {
              ...mockDetailInProgress.interventions[0],
              id: `hist-int-${num}`,
              result: 'SUCCESSFUL',
              diagnosis: 'Sello fatigado',
              actionsPerformed: 'Cambio de sello y prueba',
              endedAt: '2026-10-22T11:00:00Z',
            },
          ],
          release: {
            id: `hist-rel-${num}`,
            failureReportId: `hist-rep-${num}`,
            machineId: 'mach-1',
            releasedByUserId: 'user-1',
            releasedAt: '2026-10-22T12:00:00Z',
            verificationNotes: 'Verificación de estanqueidad conforme',
            observations: null,
          },
        };
      }),
    };

    vi.spyOn(resourcesApi, 'getMachines').mockResolvedValue(manyMachines);
    vi.spyOn(maintenanceApi, 'getMachineHistory')
      .mockResolvedValueOnce({ machineId: 'mach-2', reports: [] })
      .mockResolvedValueOnce(fullHistory);

    setupAuth(['MANTENIMIENTO_VER']);
    render(<MaintenanceWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-maintenance-history')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-maintenance-history'));
    expect(screen.getByTestId('history-no-selection-state')).toHaveTextContent(
      'Seleccione una máquina',
    );

    fireEvent.change(screen.getByTestId('history-machine-search'), {
      target: { value: 'DEMO-MAQ-02' },
    });
    fireEvent.click(screen.getByRole('combobox', { name: /Máquina/i }));
    expect(
      screen.getByRole('option', { name: /DEMO-MAQ-02/i }),
    ).toBeInTheDocument();
    fireEvent.keyDown(screen.getByRole('combobox', { name: /Máquina/i }), {
      key: 'Escape',
    });

    fireEvent.change(screen.getByTestId('history-machine-select'), {
      target: { value: 'mach-2' },
    });
    expect(await screen.findByTestId('history-empty-state')).toHaveTextContent(
      'Sin historial registrado',
    );

    fireEvent.change(screen.getByTestId('history-machine-search'), {
      target: { value: '' },
    });
    fireEvent.change(screen.getByTestId('history-machine-select'), {
      target: { value: 'mach-1' },
    });

    const timeline = await screen.findByTestId('machine-history-timeline');
    expect(within(timeline).getByText('Falla histórica 1')).toBeInTheDocument();
    expect(
      within(timeline).getAllByText('Liberación de máquina').length,
    ).toBeGreaterThan(0);
    expect(screen.getByTestId('history-pagination-info')).toHaveTextContent(
      'Mostrando 1–10 de 11',
    );

    fireEvent.click(screen.getByTestId('history-next-page'));
    expect(screen.getByTestId('history-pagination-info')).toHaveTextContent(
      'Mostrando 11–11 de 11',
    );
  });
});
