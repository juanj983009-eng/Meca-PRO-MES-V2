import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { PlanningBoardPage } from './pages/PlanningBoardPage';
import { getTomorrowDateString } from './planning.types';
import { organizationApi } from '../../api/organization';
import { planningApi } from '../../api/planningApi';
import * as useAuthModule from '../../context/useAuth';
import type {
  Area,
  OperationScheduleHistoryDto,
  OperationScheduleResponse,
  PlanningQueueItemDto,
  Plant,
  ReadyOperationDto,
  ShiftDto,
  User,
  Workstation,
} from '../../api/types';
import { ApiError } from '../../api/types';

const mockPlant: Plant = {
  id: 'plant-2',
  companyId: 'comp-1',
  code: 'PL-02',
  name: 'Planta Principal',
  status: 'ACTIVA',
};

const mockArea: Area = {
  id: 'area-1',
  plantId: 'plant-2',
  code: 'AREA-CNC',
  name: 'Mecanizado CNC',
  areaType: 'MECANIZADO',
  status: 'ACTIVA',
};

const mockWorkstation14: Workstation = {
  id: 'ws-14',
  areaId: 'area-1',
  code: 'EST-CNC-014',
  name: 'Torno CNC 01',
  workstationType: 'MAQUINA',
  status: 'ACTIVA',
};

const mockWorkstation15: Workstation = {
  id: 'ws-15',
  areaId: 'area-1',
  code: 'EST-CNC-015',
  name: 'Centro de Mecanizado 5 Ejes',
  workstationType: 'MAQUINA',
  status: 'ACTIVA',
};

const mockShift: ShiftDto = {
  id: 'shift-1',
  code: 'TURNO-1',
  name: 'Turno Mañana',
  startTime: '06:00:00',
  endTime: '14:00:00',
  active: true,
};

const mockReadyOp: ReadyOperationDto = {
  operationId: 'op-ready-1',
  operationCode: 'OP-10',
  operationType: 'TORNEADO',
  description: 'Desbaste y acabado',
  estimatedDurationMinutes: 40,
  requiredCapabilities: [
    { id: 'cap-1', code: 'TORNEADO_CNC', name: 'Torneado CNC' },
  ],
  hpId: 'hp-2',
  hpCode: 'HP-002',
  hpPriority: 'NORMAL',
  workOrderId: 'wo-1',
  workOrderCode: 'OT-DEMO-001',
  requiredDate: '2026-09-25',
};

const mockQueueItem1: PlanningQueueItemDto = {
  scheduleId: 'sched-1',
  queuePosition: 1,
  operationId: 'op-q-1',
  operationCode: 'OP-10',
  operationType: 'TORNEADO',
  estimatedDurationMinutes: 45,
  hpId: 'hp-1',
  hpCode: 'HP-001',
  hpPriority: 'HIGH',
  workOrderId: 'wo-1',
  workOrderCode: 'OT-DEMO-001',
  workstationId: 'ws-14',
  workstationCode: 'EST-CNC-014',
  workstationName: 'Torno CNC 01',
  shiftId: 'shift-1',
  shiftCode: 'TURNO-1',
  shiftName: 'Turno Mañana',
  scheduledDate: '2026-09-19',
};

const mockQueueItem2: PlanningQueueItemDto = {
  scheduleId: 'sched-2',
  queuePosition: 2,
  operationId: 'op-q-2',
  operationCode: 'OP-20',
  operationType: 'FRESADO',
  estimatedDurationMinutes: 60,
  hpId: 'hp-3',
  hpCode: 'HP-003',
  hpPriority: 'NORMAL',
  workOrderId: 'wo-2',
  workOrderCode: 'OT-DEMO-002',
  workstationId: 'ws-14',
  workstationCode: 'EST-CNC-014',
  workstationName: 'Torno CNC 01',
  shiftId: 'shift-1',
  shiftCode: 'TURNO-1',
  shiftName: 'Turno Mañana',
  scheduledDate: '2026-09-19',
};

function setupAuth(permissions: string[]) {
  const user: User = {
    id: 'u-1',
    username: 'supervisor.planta2',
    workerName: 'Supervisor Planta 2',
    roles: ['SUPERVISOR'],
    permissions,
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

  vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
    user,
    loading: false,
    authenticated: true,
    roles: user.roles,
    permissions: user.permissions,
    scopes: user.scopes,
    activeScope: user.scopes[0],
    error: null,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(),
    setActiveScope: vi.fn(),
    hasPermission: (p: string) => permissions.includes(p),
    hasAnyPermission: vi.fn(),
    hasAllPermissions: vi.fn(),
    hasRole: vi.fn(),
  });
}

describe('PlanningBoardPage Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlant]);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue([mockArea]);
    vi.spyOn(organizationApi, 'getAreaWorkstations').mockResolvedValue([
      mockWorkstation14,
      mockWorkstation15,
    ]);
    vi.spyOn(planningApi, 'getActiveShifts').mockResolvedValue([mockShift]);
    vi.spyOn(planningApi, 'getReadyOperations').mockResolvedValue([
      mockReadyOp,
    ]);
    vi.spyOn(planningApi, 'getAdministrativeQueue').mockResolvedValue([
      mockQueueItem1,
      mockQueueItem2,
    ]);
  });

  it('1. renders board header with plant, date, and shift selectors', async () => {
    setupAuth([
      'PROGRAMACION_VER',
      'PROGRAMACION_CREAR',
      'PROGRAMACION_REPROGRAMAR',
      'PROGRAMACION_CANCELAR',
      'COLA_PRIORIZAR',
    ]);

    render(<PlanningBoardPage />);

    expect(screen.getByTestId('planning-title')).toHaveTextContent(
      'Planificación',
    );

    await waitFor(() => {
      expect(screen.getByTestId('planning-plant-select')).toBeInTheDocument();
      expect(screen.getByTestId('planning-date-input')).toBeInTheDocument();
      expect(
        (screen.getByTestId('planning-date-input') as HTMLInputElement).value,
      ).toBe(getTomorrowDateString());
      expect(screen.getByTestId('planning-shift-select')).toBeInTheDocument();
    });
  });

  it('2. renders ready backlog with priority NORMAL, duration, and required capabilities', async () => {
    setupAuth(['PROGRAMACION_VER']);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('backlog-title')).toBeInTheDocument();
      expect(screen.getByTestId('ready-op-card-OP-10')).toBeInTheDocument();
      expect(screen.getByTestId('ready-op-duration-OP-10')).toHaveTextContent(
        '40 min',
      );
      expect(
        screen.getByTestId('ready-op-capabilities-OP-10'),
      ).toHaveTextContent('TORNEADO_CNC');
    });
  });

  it('3. renders workstation queue ordered by queuePosition ASC', async () => {
    setupAuth(['PROGRAMACION_VER', 'COLA_PRIORIZAR']);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('queue-title')).toBeInTheDocument();
      expect(screen.getByTestId('queue-pos-badge-OP-10')).toHaveTextContent(
        '#1',
      );
      expect(screen.getByTestId('queue-pos-badge-OP-20')).toHaveTextContent(
        '#2',
      );
    });
  });

  it('4. displays empty state when active queue has no items', async () => {
    vi.spyOn(planningApi, 'getAdministrativeQueue').mockResolvedValue([]);
    setupAuth(['PROGRAMACION_VER']);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('empty-state')).toBeInTheDocument();
      expect(
        screen.getByText(
          /No hay operaciones programadas para esta estación, fecha y turno/i,
        ),
      ).toBeInTheDocument();
    });
  });

  it('5. permission enforcement: only PROGRAMACION_VER hides all mutation buttons', async () => {
    setupAuth(['PROGRAMACION_VER']);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('ready-op-card-OP-10')).toBeInTheDocument();
      expect(screen.getByTestId('queue-item-OP-10')).toBeInTheDocument();
    });

    // Programar button hidden
    expect(screen.queryByTestId('schedule-btn-OP-10')).not.toBeInTheDocument();
    // Reprogramar button hidden
    expect(
      screen.queryByTestId('reschedule-btn-OP-10'),
    ).not.toBeInTheDocument();
    // Cancelar schedule button hidden
    expect(
      screen.queryByTestId('cancel-schedule-btn-OP-10'),
    ).not.toBeInTheDocument();
    // Move up/down buttons hidden
    expect(screen.queryByTestId('move-up-btn-OP-10')).not.toBeInTheDocument();
    expect(screen.queryByTestId('move-down-btn-OP-10')).not.toBeInTheDocument();
  });

  it('6. schedule modal opens, validates, and submits without sending machine or actor', async () => {
    setupAuth(['PROGRAMACION_VER', 'PROGRAMACION_CREAR']);
    const scheduleSpy = vi
      .spyOn(planningApi, 'scheduleOperation')
      .mockResolvedValue({
        id: 'new-sched-1',
      } as unknown as OperationScheduleResponse);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('schedule-btn-OP-10')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('schedule-btn-OP-10'));

    expect(screen.getByTestId('modal-content')).toBeInTheDocument();
    expect(
      screen.getByText(
        /La compatibilidad técnica será validada por el sistema/i,
      ),
    ).toBeInTheDocument();

    // Submit schedule form
    fireEvent.click(screen.getByTestId('submit-schedule-btn'));

    await waitFor(() => {
      expect(scheduleSpy).toHaveBeenCalled();
      const payload = scheduleSpy.mock.calls[0][1];
      expect(payload.workstationId).toBe('ws-14');
      expect(payload.shiftId).toBe('shift-1');
      expect(payload.queuePosition).toBeNull();
      expect(payload).not.toHaveProperty('machine');
      expect(payload).not.toHaveProperty('actor');
    });
  });

  it('7. schedule modal displays sanitized humanized message on INCOMPATIBLE_WORKSTATION', async () => {
    setupAuth(['PROGRAMACION_VER', 'PROGRAMACION_CREAR']);
    vi.spyOn(planningApi, 'scheduleOperation').mockRejectedValue(
      new ApiError('Incompatible workstation', 422, {
        code: 'INCOMPATIBLE_WORKSTATION',
        detail: 'Workstation lacks required capabilities',
      }),
    );

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('schedule-btn-OP-10')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('schedule-btn-OP-10'));
    fireEvent.click(screen.getByTestId('submit-schedule-btn'));

    await waitFor(() => {
      expect(screen.getByTestId('schedule-error-message')).toHaveTextContent(
        'La estación seleccionada no cumple los requisitos técnicos de la operación.',
      );
    });
  });

  it('8. reschedule modal preloads values, enforces reason, and submits request', async () => {
    setupAuth(['PROGRAMACION_VER', 'PROGRAMACION_REPROGRAMAR']);
    const rescheduleSpy = vi
      .spyOn(planningApi, 'rescheduleOperation')
      .mockResolvedValue({
        id: 'sched-1',
      } as unknown as OperationScheduleResponse);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('reschedule-btn-OP-10')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('reschedule-btn-OP-10'));
    expect(screen.getByTestId('reschedule-reason-input')).toBeInTheDocument();

    // Fill required reason
    fireEvent.change(screen.getByTestId('reschedule-reason-input'), {
      target: { value: 'Mantenimiento preventivo de torno' },
    });

    fireEvent.click(screen.getByTestId('submit-reschedule-btn'));

    await waitFor(() => {
      expect(rescheduleSpy).toHaveBeenCalledWith(
        'sched-1',
        expect.objectContaining({
          targetWorkstationId: 'ws-14',
          targetShiftId: 'shift-1',
          reason: 'Mantenimiento preventivo de torno',
        }),
      );
    });
  });

  it('9. cancel schedule modal explains return to READY, requires reason, and calls cancel', async () => {
    setupAuth(['PROGRAMACION_VER', 'PROGRAMACION_CANCELAR']);
    const cancelSpy = vi
      .spyOn(planningApi, 'cancelSchedule')
      .mockResolvedValue(undefined);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(
        screen.getByTestId('cancel-schedule-btn-OP-10'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('cancel-schedule-btn-OP-10'));
    expect(
      screen.getByText(/La operación volverá al backlog READY/i),
    ).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('cancel-schedule-reason-input'), {
      target: { value: 'Cancelación operacional por falta de material' },
    });

    fireEvent.click(screen.getByTestId('confirm-cancel-schedule-btn'));

    await waitFor(() => {
      expect(cancelSpy).toHaveBeenCalledWith('sched-1', {
        reason: 'Cancelación operacional por falta de material',
      });
    });
  });

  it('10. reorder queue: disables first item Subir, last item Bajar, and sends complete permutation list', async () => {
    setupAuth(['PROGRAMACION_VER', 'COLA_PRIORIZAR']);
    const reorderSpy = vi
      .spyOn(planningApi, 'reorderQueue')
      .mockResolvedValue(undefined);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('move-up-btn-OP-10')).toBeDisabled();
      expect(screen.getByTestId('move-down-btn-OP-10')).not.toBeDisabled();
      expect(screen.getByTestId('move-down-btn-OP-20')).toBeDisabled();
    });

    // Move first item down
    fireEvent.click(screen.getByTestId('move-down-btn-OP-10'));

    await waitFor(() => {
      expect(reorderSpy).toHaveBeenCalledWith('ws-14', {
        scheduledDate: expect.any(String),
        shiftId: 'shift-1',
        orderedScheduleIds: ['sched-2', 'sched-1'],
      });
    });
  });

  it('11. history modal displays timeline events without technical internal UUIDs', async () => {
    setupAuth(['PROGRAMACION_VER']);
    const mockHistory: OperationScheduleHistoryDto[] = [
      {
        scheduleId: 'sched-1',
        status: 'SCHEDULED',
        workstationId: 'ws-14',
        workstationCode: 'EST-CNC-014',
        workstationName: 'Torno CNC 01',
        shiftId: 'shift-1',
        shiftCode: 'TURNO-1',
        shiftName: 'Turno Mañana',
        scheduledDate: '2026-09-19',
        queuePosition: 1,
        previousScheduleId: '00000000-0000-0000-0000-000000000000',
        scheduledAt: '2026-09-18T10:00:00Z',
        scheduledByUserId: 'u-1',
        scheduledByUsername: 'supervisor.planta2',
      },
      {
        scheduleId: 'sched-old',
        status: 'RESCHEDULED',
        workstationId: 'ws-14',
        workstationCode: 'EST-CNC-014',
        workstationName: 'Torno CNC 01',
        shiftId: 'shift-1',
        shiftCode: 'TURNO-1',
        shiftName: 'Turno Mañana',
        scheduledDate: '2026-09-18',
        queuePosition: 2,
        scheduledAt: '2026-09-17T10:00:00Z',
        scheduledByUserId: 'u-1',
        scheduledByUsername: 'supervisor.planta2',
        rescheduledAt: '2026-09-18T09:30:00Z',
        rescheduledByUserId: 'u-1',
        rescheduledByUsername: 'supervisor.planta2',
        rescheduleReason: 'Retraso de materia prima',
      },
    ];

    vi.spyOn(planningApi, 'getOperationScheduleHistory').mockResolvedValue(
      mockHistory,
    );

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('history-btn-OP-10')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('history-btn-OP-10'));

    await waitFor(() => {
      expect(screen.getByTestId('history-timeline')).toBeInTheDocument();
      expect(screen.getByText(/Retraso de materia prima/i)).toBeInTheDocument();
      expect(
        screen.queryByText('00000000-0000-0000-0000-000000000000'),
      ).not.toBeInTheDocument();
    });
  });

  it('12. getTomorrowDateString handles calendar rollover, year boundary, and leap years', () => {
    // Normal day in month
    expect(getTomorrowDateString(new Date(2026, 8, 18))).toBe('2026-09-19');
    // Month rollover (Sept 30 -> Oct 1)
    expect(getTomorrowDateString(new Date(2026, 8, 30))).toBe('2026-10-01');
    // Year rollover (Dec 31 -> Jan 1)
    expect(getTomorrowDateString(new Date(2026, 11, 31))).toBe('2027-01-01');
    // Leap year (Feb 28, 2028 -> Feb 29, 2028)
    expect(getTomorrowDateString(new Date(2028, 1, 28))).toBe('2028-02-29');
    // Non-leap year (Feb 28, 2026 -> Mar 01, 2026)
    expect(getTomorrowDateString(new Date(2026, 1, 28))).toBe('2026-03-01');
  });

  it('13. workstation selector supports search, no-results state, keyboard navigation, and selection', async () => {
    setupAuth(['PROGRAMACION_VER']);
    const queueSpy = vi
      .spyOn(planningApi, 'getAdministrativeQueue')
      .mockResolvedValue([mockQueueItem1, mockQueueItem2]);

    render(<PlanningBoardPage />);

    await waitFor(() => {
      expect(screen.getByTestId('queue-workstation-select')).not.toBeDisabled();
    });

    // Open searchable dropdown
    fireEvent.click(screen.getByTestId('queue-workstation-select'));
    expect(
      screen.getByTestId('queue-workstation-dropdown'),
    ).toBeInTheDocument();

    // Search with no results
    fireEvent.change(screen.getByTestId('queue-workstation-search'), {
      target: { value: 'INEXISTENTE' },
    });
    expect(
      screen.getByTestId('queue-workstation-no-results'),
    ).toBeInTheDocument();

    // Search by name for second workstation and select via Enter
    fireEvent.change(screen.getByTestId('queue-workstation-search'), {
      target: { value: 'Centro' },
    });
    expect(
      screen.getByTestId('queue-workstation-option-EST-CNC-015'),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId('queue-workstation-option-EST-CNC-014'),
    ).not.toBeInTheDocument();

    fireEvent.keyDown(screen.getByTestId('queue-workstation-search'), {
      key: 'Enter',
    });

    await waitFor(() => {
      expect(
        screen.queryByTestId('queue-workstation-dropdown'),
      ).not.toBeInTheDocument();
      expect(queueSpy).toHaveBeenCalledWith(
        'ws-15',
        expect.any(String),
        'shift-1',
      );
    });

    // Reopen and close with Escape
    fireEvent.click(screen.getByTestId('queue-workstation-select'));
    expect(
      screen.getByTestId('queue-workstation-dropdown'),
    ).toBeInTheDocument();
    fireEvent.keyDown(screen.getByTestId('queue-workstation-search'), {
      key: 'Escape',
    });
    expect(
      screen.queryByTestId('queue-workstation-dropdown'),
    ).not.toBeInTheDocument();

    // Reopen and close on click outside
    fireEvent.click(screen.getByTestId('queue-workstation-select'));
    expect(
      screen.getByTestId('queue-workstation-dropdown'),
    ).toBeInTheDocument();
    fireEvent.mouseDown(document.body);
    expect(
      screen.queryByTestId('queue-workstation-dropdown'),
    ).not.toBeInTheDocument();
  });
});
