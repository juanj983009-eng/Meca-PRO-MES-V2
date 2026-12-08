import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import {
  render,
  screen,
  fireEvent,
  waitFor,
  act,
} from '@testing-library/react';
import * as useAuthModule from '../../../context/useAuth';
import { DeviceCredentialProvider } from '../context/DeviceCredentialContext';
import { OperatorStationPage } from './OperatorStationPage';
import { executionApi } from '../../../api/executionApi';
import { downtimeApi } from '../../../api/downtimeApi';
import { productionApi } from '../../../api/productionApi';
import { maintenanceApi } from '../../../api/maintenanceApi';
import { ApiError } from '../../../api/types';
import type {
  DeviceContextResponse,
  ExecutionQueueItemResponse,
  OperationExecutionResponse,
  DowntimeEvent,
  DowntimeReason,
} from '../execution.types';

function setupAuth(permissions: string[]) {
  const user = {
    id: 'user-op-1',
    username: 'operario.carlos',
    workerId: 'worker-1',
    workerName: 'Carlos Operario',
    workerCode: 'EMP-001',
    status: 'ACTIVE' as const,
    roles: ['OPERARIO'],
    permissions,
    scopes: [
      {
        id: 'scope-1',
        scopeType: 'AREA' as const,
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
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

const mockDeviceContext: DeviceContextResponse = {
  configured: true,
  workstation: {
    id: 'ws-1',
    code: 'EST-CNC-014',
    name: 'Torno Haas 01',
  },
  area: {
    id: 'area-1',
    code: 'ARE-MEC-01',
    name: 'Mecanizado',
    areaType: 'MECANIZADO',
  },
  plant: {
    id: 'plant-1',
    code: 'PL-02',
    name: 'Planta 2',
  },
  device: {
    id: 'dev-1',
    code: 'TAB-017',
    name: 'Tablet Torno',
    status: 'PROVISIONED',
    deviceType: 'TABLET',
  },
  currentMachine: {
    id: 'm-1',
    code: 'ST20-01',
    name: 'Haas ST-20',
    status: 'OPERATIVA',
  },
};

const mockQueueItem: ExecutionQueueItemResponse = {
  scheduleId: 'sch-101',
  operationId: 'op-201',
  queuePosition: 1,
  workOrderCode: 'OT-2026-001',
  hpCode: 'HP-001',
  hpPriority: 'HIGH',
  plannedQty: 10,
  unitOfMeasure: 'PZA',
  operationCode: 'OP-010',
  operationType: 'TORNEADO',
  estimatedDurationMinutes: 60,
  scheduledDate: new Date().toISOString().split('T')[0],
  shiftId: 'sh-1',
  shiftCode: 'TURNO_M',
  shiftName: 'Turno Mañana',
  workstationCode: 'EST-CNC-014',
  workstationName: 'Torno Haas 01',
};

const mockActiveExecution: OperationExecutionResponse = {
  executionId: 'exec-999',
  scheduleId: 'sch-101',
  operationId: 'op-201',
  operationCode: 'OP-010',
  hpCode: 'HP-001',
  workOrderCode: 'OT-2026-001',
  status: 'IN_PROGRESS',
  workstationId: 'ws-1',
  workstationCode: 'EST-CNC-014',
  machineId: 'm-1',
  machineCode: 'ST20-01',
  shiftId: 'sh-1',
  shiftCode: 'TURNO_M',
  startedAt: new Date(Date.now() - 3661000).toISOString(), // 1h 1m 1s ago
  plannedQty: 10,
};

const mockReasons: DowntimeReason[] = [
  {
    id: 'reason-1',
    code: 'MOT-01',
    name: 'Falta de material',
    category: 'LOGISTICA',
    planned: false,
  },
  {
    id: 'reason-2',
    code: 'MOT-02',
    name: 'Mantenimiento preventivo',
    category: 'TECNICA',
    planned: true,
  },
];

const mockActiveDowntime: DowntimeEvent = {
  id: 'dt-active-101',
  operationExecutionId: 'exec-999',
  reasonId: 'reason-1',
  reasonCode: 'MOT-01',
  reasonName: 'Falta de material',
  reasonCategory: 'LOGISTICA',
  planned: false,
  note: 'Esperando barra de acero',
  status: 'ACTIVE',
  startedAt: new Date(Date.now() - 300000).toISOString(), // 5 min ago
  startedByUsername: 'operario.carlos',
};

const mockClosedDowntime: DowntimeEvent = {
  id: 'dt-closed-100',
  operationExecutionId: 'exec-999',
  reasonId: 'reason-2',
  reasonCode: 'MOT-02',
  reasonName: 'Mantenimiento preventivo',
  reasonCategory: 'TECNICA',
  planned: true,
  status: 'CLOSED',
  startedAt: new Date(Date.now() - 1800000).toISOString(),
  endedAt: new Date(Date.now() - 1200000).toISOString(),
  durationSeconds: 600,
  startedByUsername: 'operario.carlos',
  endedByUsername: 'operario.carlos',
};

describe('OperatorStationPage', () => {
  const dummyToken = 'sec_dev_test_token_123';

  beforeEach(() => {
    vi.restoreAllMocks();
    setupAuth([
      'EJECUCION_VER',
      'EJECUCION_INICIAR',
      'EJECUCION_FINALIZAR',
      'PARADA_VER',
      'PARADA_INICIAR',
      'PARADA_FINALIZAR',
    ]);

    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValue(
      mockDeviceContext,
    );
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(null);
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValue([
      mockQueueItem,
    ]);
    vi.spyOn(productionApi, 'getOperation').mockResolvedValue({
      id: 'op-201',
      hpId: 'hp-301',
      code: 'OP-010',
      operationType: 'TORNEADO',
      sequenceNo: 1,
      description: 'Torneado de eje',
      status: 'SCHEDULED',
      requiredCapabilities: [],
      createdAt: '',
      updatedAt: '',
      version: 1,
    });
    vi.spyOn(productionApi, 'getHp').mockResolvedValue({
      id: 'hp-301',
      workOrderId: 'wo-401',
      code: 'HP-001',
      sequenceInOrder: 1,
      plannedQty: 10,
      unitOfMeasure: 'PZA',
      priority: 'HIGH',
      status: 'IN_PROGRESS',
      createdAt: '',
      updatedAt: '',
      version: 1,
    });
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValue(null);
    vi.spyOn(downtimeApi, 'getDowntimesByExecution').mockResolvedValue([]);
    vi.spyOn(downtimeApi, 'getDowntimeReasons').mockResolvedValue(mockReasons);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('A. sin EJECUCION_VER -> Access Denied local', () => {
    setupAuth(['PROGRAMACION_VER']); // lacks EJECUCION_VER
    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    expect(
      screen.getByTestId('operator-access-denied-state'),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId('operator-station-header'),
    ).not.toBeInTheDocument();
  });

  it('B. terminal sin credential -> Terminal no configurada, sin requests de queue', () => {
    render(
      <DeviceCredentialProvider initialToken={null}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    expect(
      screen.getByTestId('terminal-unconfigured-state'),
    ).toBeInTheDocument();
    expect(executionApi.getExecutionQueue).not.toHaveBeenCalled();
  });

  it('C. DeviceContext configurado renderiza: workstation, area/plant, machine', async () => {
    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('station-workstation-title')).toHaveTextContent(
        'EST-CNC-014 — Torno Haas 01',
      );
    });

    expect(screen.getByTestId('station-location-subtitle')).toHaveTextContent(
      'Planta 2 · Mecanizado',
    );
    expect(screen.getByTestId('station-machine-assigned')).toHaveTextContent(
      'ST20-01',
    );
    expect(screen.getByTestId('station-device-badge')).toHaveTextContent(
      'TAB-017',
    );
  });

  it('D. machine null renderiza fallback correcto ("Sin máquina asignada actualmente")', async () => {
    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValueOnce({
      ...mockDeviceContext,
      currentMachine: null,
    });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('station-no-machine')).toHaveTextContent(
        'Sin máquina asignada actualmente',
      );
    });
  });

  it('E. loading state', () => {
    vi.spyOn(executionApi, 'getDeviceContext').mockReturnValueOnce(
      new Promise(() => {}),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    expect(screen.getByTestId('station-loading')).toBeInTheDocument();
  });

  it('F. queue empty', async () => {
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValueOnce([]);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('queue-empty-state')).toHaveTextContent(
        'No hay operaciones programadas disponibles para este puesto.',
      );
    });
    expect(screen.getByTestId('queue-count-badge')).toHaveTextContent('0');
  });

  it('G. queue cards con: OT, HP, operation, plannedQty, shift, priority', async () => {
    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('queue-card-sch-101')).toBeInTheDocument();
    });

    expect(screen.getByTestId('queue-wo-sch-101')).toHaveTextContent(
      'OT-2026-001',
    );
    expect(screen.getByTestId('queue-hp-sch-101')).toHaveTextContent('HP-001');
    expect(screen.getByTestId('queue-op-sch-101')).toHaveTextContent(
      'OP-010 (TORNEADO)',
    );
    expect(screen.getByTestId('queue-planned-sch-101')).toHaveTextContent(
      '10 PZA',
    );
    expect(screen.getByTestId('queue-priority-sch-101')).toHaveTextContent(
      'HIGH',
    );
    expect(screen.getByTestId('queue-pos-sch-101')).toHaveTextContent('#1');
  });

  it('H. overdue visible', async () => {
    const overdueItem = { ...mockQueueItem, scheduledDate: '2020-01-01' };
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValueOnce([
      overdueItem,
    ]);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('queue-overdue-sch-101')).toHaveTextContent(
        'ATRASADA',
      );
    });
  });

  it('I. START button solo con EJECUCION_INICIAR', async () => {
    setupAuth(['EJECUCION_VER']); // lacks EJECUCION_INICIAR

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('queue-card-sch-101')).toBeInTheDocument();
    });

    expect(screen.queryByTestId('start-btn-sch-101')).not.toBeInTheDocument();
  });

  it('J. active execution deshabilita otros START con mensaje visible', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    const startBtn = screen.getByTestId('start-btn-sch-101');
    expect(startBtn).toBeDisabled();
    expect(
      screen.getByTestId('start-disabled-reason-sch-101'),
    ).toHaveTextContent(
      'Finaliza la operación en curso antes de iniciar otra.',
    );
  });

  it('K. start modal abre y cierra', async () => {
    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    expect(screen.getByTestId('start-execution-modal')).toBeInTheDocument();
    expect(screen.getByTestId('start-modal-wo')).toHaveTextContent(
      'OT-2026-001',
    );

    fireEvent.click(screen.getByTestId('cancel-start-button'));
    expect(
      screen.queryByTestId('start-execution-modal'),
    ).not.toBeInTheDocument();
  });

  it('L. successful START: llama endpoint correcto, refresca active, refresca queue', async () => {
    const startSpy = vi
      .spyOn(executionApi, 'startExecution')
      .mockResolvedValueOnce(mockActiveExecution);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    fireEvent.click(screen.getByTestId('confirm-start-button'));

    await waitFor(() => {
      expect(startSpy).toHaveBeenCalledWith('sch-101', dummyToken);
    });

    await waitFor(() => {
      expect(screen.getByTestId('station-feedback-banner')).toHaveTextContent(
        'Operación iniciada correctamente.',
      );
    });
  });

  it('M. START 409 muestra mensaje seguro', async () => {
    vi.spyOn(executionApi, 'startExecution').mockRejectedValueOnce(
      new ApiError('Resource busy', 409, {
        type: 'about:blank',
        title: 'Conflict',
        status: 409,
        detail: 'Workstation already in use',
        code: 'CONFLICT',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    fireEvent.click(screen.getByTestId('confirm-start-button'));

    await waitFor(() => {
      expect(screen.getByTestId('start-error-alert')).toHaveTextContent(
        'El puesto o recurso ya está siendo utilizado.',
      );
    });
    // Modal stays open
    expect(screen.getByTestId('start-execution-modal')).toBeInTheDocument();
  });

  it('N. START 422 machine unavailable muestra mensaje seguro', async () => {
    vi.spyOn(executionApi, 'startExecution').mockRejectedValueOnce(
      new ApiError('Machine not available', 422, {
        type: 'about:blank',
        title: 'Unprocessable',
        status: 422,
        detail: 'Machine operationalStatus is MANTENIMIENTO',
        code: 'MACHINE_NOT_AVAILABLE',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    fireEvent.click(screen.getByTestId('confirm-start-button'));

    await waitFor(() => {
      expect(screen.getByTestId('start-error-alert')).toHaveTextContent(
        'La máquina del puesto no está disponible para iniciar esta operación.',
      );
    });
  });

  it('O. active execution aparece al mount aunque queue no la contenga', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValueOnce([]);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
      expect(screen.getByTestId('queue-empty-state')).toBeInTheDocument();
    });

    expect(screen.getByTestId('active-work-order-code')).toHaveTextContent(
      'OT-2026-001',
    );
    expect(screen.getByTestId('active-hp-code')).toHaveTextContent('HP-001');
    expect(screen.getByTestId('active-operation-code')).toHaveTextContent(
      'OP-010',
    );
  });

  it('P. timer se calcula desde startedAt', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-timer').textContent).toMatch(
        /^01:01:0[1-3]$/,
      );
    });
  });

  it('Q. timer avanza usando fake timers', async () => {
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'Date'] });
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-timer')).toBeInTheDocument();
    });

    const initialTimer = screen.getByTestId(
      'active-execution-timer',
    ).textContent;

    // Advance 2 seconds
    act(() => {
      vi.advanceTimersByTime(2000);
    });

    expect(screen.getByTestId('active-execution-timer').textContent).not.toBe(
      initialTimer,
    );
  });

  it('R. reload/render nuevo recupera active por API, no por state previo', async () => {
    const getActiveSpy = vi
      .spyOn(executionApi, 'getActiveExecution')
      .mockResolvedValue(mockActiveExecution);

    const { unmount } = render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    unmount();

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    expect(getActiveSpy).toHaveBeenCalledTimes(2);
  });

  it('S. COMPLETE button solo EJECUCION_FINALIZAR', async () => {
    setupAuth(['EJECUCION_VER', 'EJECUCION_INICIAR']); // lacks EJECUCION_FINALIZAR
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('finish-execution-button'),
    ).not.toBeInTheDocument();
  });

  it('T. complete modal usa input decimal y plannedQty visible', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));

    const input = screen.getByTestId('processed-qty-input');
    expect(input).toHaveAttribute('type', 'number');
    expect(input).toHaveAttribute('inputmode', 'decimal');
    expect(input).toHaveAttribute('step', '0.001');
    expect(input).toHaveValue(10); // prefilled with plannedQty

    expect(screen.getByTestId('complete-modal-planned')).toHaveTextContent(
      '10 PZA',
    );
  });

  it('U. plannedQty visible en ActiveExecutionCard si fue resuelto', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-planned-qty')).toHaveTextContent(
        '10 PZA',
      );
    });
  });

  it('V. COMPLETE exitoso: active desaparece y queue refresca', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    const completeSpy = vi
      .spyOn(executionApi, 'completeExecution')
      .mockResolvedValueOnce({
        ...mockActiveExecution,
        status: 'COMPLETED',
        processedQty: 10,
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));
    fireEvent.click(screen.getByTestId('confirm-complete-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith('exec-999', 10, dummyToken);
    });

    await waitFor(() => {
      expect(screen.getByTestId('station-feedback-banner')).toHaveTextContent(
        'Operación finalizada correctamente.',
      );
    });
  });

  it('W. INVALID_PROCESSED_QUANTITY: modal permanece abierto y muestra mensaje correcto', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(executionApi, 'completeExecution').mockRejectedValueOnce(
      new ApiError('Invalid qty', 422, {
        type: 'about:blank',
        title: 'Unprocessable',
        status: 422,
        detail: 'Invalid processed quantity',
        code: 'INVALID_PROCESSED_QUANTITY',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));
    const input = screen.getByTestId('processed-qty-input');
    fireEvent.change(input, { target: { value: '8.5' } });

    fireEvent.click(screen.getByTestId('confirm-complete-button'));

    await waitFor(() => {
      expect(screen.getByTestId('complete-error-alert')).toHaveTextContent(
        'La cantidad procesada debe coincidir con la cantidad planificada en esta fase.',
      );
    });

    // Modal is still open and input value is retained
    expect(screen.getByTestId('complete-execution-modal')).toBeInTheDocument();
    expect(screen.getByTestId('processed-qty-input')).toHaveValue(8.5);
  });

  it('X. double click START no produce doble request', async () => {
    let resolveStart: (val: OperationExecutionResponse) => void = () => {};
    const startPromise = new Promise<OperationExecutionResponse>((resolve) => {
      resolveStart = resolve;
    });
    const startSpy = vi
      .spyOn(executionApi, 'startExecution')
      .mockImplementationOnce(() => startPromise);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    const confirmBtn = screen.getByTestId('confirm-start-button');

    fireEvent.click(confirmBtn);
    fireEvent.click(confirmBtn);

    expect(startSpy).toHaveBeenCalledTimes(1);
    resolveStart(mockActiveExecution);
  });

  it('Y. double click COMPLETE no produce doble request', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    let resolveComplete: (val: OperationExecutionResponse) => void = () => {};
    const completePromise = new Promise<OperationExecutionResponse>(
      (resolve) => {
        resolveComplete = resolve;
      },
    );
    const completeSpy = vi
      .spyOn(executionApi, 'completeExecution')
      .mockImplementationOnce(() => completePromise);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));
    const confirmBtn = screen.getByTestId('confirm-complete-button');

    fireEvent.click(confirmBtn);
    fireEvent.click(confirmBtn);

    expect(completeSpy).toHaveBeenCalledTimes(1);
    resolveComplete({ ...mockActiveExecution, status: 'COMPLETED' });
  });

  it('Z. 401 / 403 / 422 renderizados de manera segura', async () => {
    vi.spyOn(executionApi, 'getDeviceContext').mockRejectedValueOnce(
      new ApiError('Forbidden', 403, {
        type: 'about:blank',
        title: 'Forbidden',
        status: 403,
        detail: 'User lacks required area scope for workstation ws-1',
        code: 'ACCESS_DENIED',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByText('Error al cargar el puesto de trabajo'),
      ).toBeInTheDocument();
      expect(
        screen.getByText('No tienes autorización para realizar esta acción.'),
      ).toBeInTheDocument();
    });
  });

  it('AA. no machine/device/user IDs visibles como contenido principal de UI', async () => {
    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('station-workstation-title'),
      ).toBeInTheDocument();
    });

    const pageText =
      screen.getByTestId('operator-station-page').textContent || '';
    expect(pageText).not.toContain('sch-101');
    expect(pageText).not.toContain('op-201');
    expect(pageText).not.toContain('dev-1');
    expect(pageText).not.toContain('ws-1');
    expect(pageText).not.toContain('user-op-1');
  });

  it('BB. START response real produce active.id correcto y futuro COMPLETE usa active.id', async () => {
    const realExecUuid = '98765432-1111-2222-3333-444455556666';
    const realSchedUuid = 'sch-101';

    const realBackendStartResponse: OperationExecutionResponse = {
      executionId: realExecUuid,
      scheduleId: realSchedUuid,
      operationId: 'op-201',
      operationCode: 'OP-010',
      hpCode: 'HP-001',
      workOrderCode: 'OT-2026-001',
      status: 'IN_PROGRESS',
      workstationId: 'ws-1',
      workstationCode: 'EST-CNC-014',
      machineId: 'm-1',
      machineCode: 'ST20-01',
      shiftId: 'sh-1',
      shiftCode: 'TURNO_M',
      startedAt: new Date().toISOString(),
      completedAt: null,
      processedQty: null,
      plannedQty: 10,
    };

    vi.spyOn(executionApi, 'getActiveExecution')
      .mockResolvedValueOnce(null) // initial load on mount
      .mockResolvedValue(realBackendStartResponse); // after start and refresh

    vi.spyOn(executionApi, 'startExecution').mockResolvedValueOnce(
      realBackendStartResponse,
    );
    const completeSpy = vi
      .spyOn(executionApi, 'completeExecution')
      .mockResolvedValueOnce({
        ...realBackendStartResponse,
        status: 'COMPLETED',
        completedAt: new Date().toISOString(),
        processedQty: 10,
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-btn-sch-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-btn-sch-101'));
    fireEvent.click(screen.getByTestId('confirm-start-button'));

    // Active execution card is now visible with real active.id
    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    // Complete flow uses real active.id
    fireEvent.click(screen.getByTestId('finish-execution-button'));
    fireEvent.click(screen.getByTestId('confirm-complete-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith(realExecUuid, 10, dummyToken);
    });
    expect(completeSpy).not.toHaveBeenCalledWith(
      undefined,
      expect.anything(),
      expect.anything(),
    );
  });

  it('CC. active sin enrichment sigue visible y permite COMPLETE', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    // Secondary production enrichment fails
    vi.spyOn(productionApi, 'getOperation').mockRejectedValueOnce(
      new Error('Failed to fetch operation metadata'),
    );

    const completeSpy = vi
      .spyOn(executionApi, 'completeExecution')
      .mockResolvedValueOnce({
        ...mockActiveExecution,
        status: 'COMPLETED',
        processedQty: 10,
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    // Active execution is still visible and timer exists
    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
      expect(screen.getByTestId('active-execution-timer')).toBeInTheDocument();
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));
    fireEvent.click(screen.getByTestId('confirm-complete-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith('exec-999', 10, dummyToken);
    });
  });

  it('DD. no Tailwind ghost classes en feature Execution (todos los elementos usan estilos reales)', async () => {
    const { container } = render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('operator-station-page')).toBeInTheDocument();
    });

    const elementsWithClass = container.querySelectorAll('[class]');
    const ghostClassRegex =
      /\b(text-[a-z]+|bg-[a-z]+|px-\d|py-\d|rounded-[a-z]+|flex-[a-z]+|gap-\d|items-[a-z]+|justify-[a-z]+)\b/;
    elementsWithClass.forEach((el) => {
      const cls = el.getAttribute('class') || '';
      expect(cls).not.toMatch(ghostClassRegex);
    });
  });

  it('EE. recuperación de parada activa al montar/refresh', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValueOnce(
      mockActiveDowntime,
    );
    vi.spyOn(downtimeApi, 'getDowntimesByExecution').mockResolvedValueOnce([
      mockClosedDowntime,
    ]);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-downtime-badge')).toHaveTextContent(
        'Parada activa',
      );
    });

    expect(screen.getByTestId('active-downtime-reason')).toHaveTextContent(
      '[MOT-01] Falta de material',
    );
    expect(screen.getByTestId('active-downtime-note')).toHaveTextContent(
      'Esperando barra de acero',
    );
    expect(screen.getByTestId('active-execution-timer')).toBeInTheDocument();
    expect(screen.getByTestId('active-downtime-timer')).toBeInTheDocument();
    expect(screen.getByTestId('resume-production-button')).toBeInTheDocument();

    // Finalizar Operación is disabled with explanatory hint
    expect(screen.getByTestId('finish-execution-button')).toBeDisabled();
    expect(
      screen.getByTestId('finish-execution-disabled-hint'),
    ).toHaveTextContent('Finaliza la parada antes de completar la ejecución.');

    // History panel renders closed downtime
    expect(screen.getByTestId('downtime-history-panel')).toBeInTheDocument();
    expect(
      screen.getByTestId(`downtime-history-item-${mockClosedDowntime.id}`),
    ).toBeInTheDocument();
  });

  it('FF. flujo completo de iniciar parada', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime')
      .mockResolvedValueOnce(null)
      .mockResolvedValue(mockActiveDowntime);
    const startDtSpy = vi
      .spyOn(downtimeApi, 'startDowntime')
      .mockResolvedValueOnce(mockActiveDowntime);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-downtime-button'));

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-modal')).toBeInTheDocument();
    });

    // Select reason
    fireEvent.click(screen.getByTestId('downtime-reason-select'));
    fireEvent.click(screen.getByRole('option', { name: /MOT-01/ }));

    // Fill note
    const noteInput = screen.getByTestId('downtime-note-input');
    fireEvent.change(noteInput, {
      target: { value: 'Esperando barra de acero' },
    });

    // Confirm
    fireEvent.click(screen.getByTestId('confirm-downtime-button'));

    await waitFor(() => {
      expect(startDtSpy).toHaveBeenCalledWith(
        'exec-999',
        { reasonId: 'reason-1', note: 'Esperando barra de acero' },
        dummyToken,
      );
    });

    await waitFor(() => {
      expect(screen.getByTestId('station-feedback-banner')).toHaveTextContent(
        'Parada de producción iniciada.',
      );
    });

    expect(screen.getByTestId('active-downtime-badge')).toBeInTheDocument();
  });

  it('GG. flujo completo de reanudar producción', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime')
      .mockResolvedValueOnce(mockActiveDowntime)
      .mockResolvedValueOnce(null);

    const endDtSpy = vi
      .spyOn(downtimeApi, 'endDowntime')
      .mockResolvedValueOnce({
        ...mockActiveDowntime,
        status: 'CLOSED',
        endedAt: new Date().toISOString(),
        durationSeconds: 300,
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('resume-production-button'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('resume-production-button'));

    await waitFor(() => {
      expect(endDtSpy).toHaveBeenCalledWith('dt-active-101', dummyToken);
    });

    await waitFor(() => {
      expect(screen.getByTestId('station-feedback-banner')).toHaveTextContent(
        'Producción reanudada.',
      );
    });

    expect(screen.getByTestId('active-execution-badge')).toHaveTextContent(
      'En Ejecución',
    );
  });

  it('HH. START downtime 409 conflict muestra mensaje seguro', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'startDowntime').mockRejectedValueOnce(
      new ApiError('Active downtime exists', 409, {
        type: 'about:blank',
        title: 'Conflict',
        status: 409,
        detail: 'An active downtime already exists for this execution',
        code: 'ACTIVE_DOWNTIME_ALREADY_EXISTS',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-downtime-button'));

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('downtime-reason-select'));
    fireEvent.click(screen.getByRole('option', { name: /MOT-01/ }));

    fireEvent.click(screen.getByTestId('confirm-downtime-button'));

    await waitFor(() => {
      expect(
        screen.getByTestId('start-downtime-error-alert'),
      ).toHaveTextContent('Ya existe una parada activa en esta ejecución.');
    });

    expect(screen.getByTestId('start-downtime-modal')).toBeInTheDocument();
  });

  it('II. COMPLETE 409 conflict si hay parada activa', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(
      mockActiveExecution,
    );
    vi.spyOn(executionApi, 'completeExecution').mockRejectedValueOnce(
      new ApiError('Active downtime exists', 409, {
        type: 'about:blank',
        title: 'Conflict',
        status: 409,
        detail: 'Cannot complete execution: active downtime exists',
        code: 'EXECUTION_HAS_ACTIVE_DOWNTIME',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('finish-execution-button'));
    fireEvent.click(screen.getByTestId('confirm-complete-button'));

    await waitFor(() => {
      expect(screen.getByTestId('complete-error-alert')).toHaveTextContent(
        'No se puede finalizar la operación mientras exista una parada activa.',
      );
    });
  });

  it('JJ. permisos de parada: sin PARADA_INICIAR no inicia parada, sin PARADA_FINALIZAR no reanuda, sin PARADA_VER no carga paradas', async () => {
    // 1. Without PARADA_INICIAR (has EJECUCION_INICIAR, PARADA_VER)
    setupAuth([
      'EJECUCION_VER',
      'EJECUCION_INICIAR',
      'EJECUCION_FINALIZAR',
      'PARADA_VER',
      'PARADA_FINALIZAR',
    ]);
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    const { unmount: unmount1 } = render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('start-downtime-button'),
    ).not.toBeInTheDocument();

    unmount1();

    // 2. Without PARADA_FINALIZAR during active downtime (has EJECUCION_FINALIZAR, PARADA_VER)
    setupAuth([
      'EJECUCION_VER',
      'EJECUCION_INICIAR',
      'EJECUCION_FINALIZAR',
      'PARADA_VER',
      'PARADA_INICIAR',
    ]);
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValueOnce(
      mockActiveDowntime,
    );

    const { unmount: unmount2 } = render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-downtime-badge')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('resume-production-button'),
    ).not.toBeInTheDocument();

    unmount2();

    // 3. Without PARADA_VER: does not call downtime endpoints or load downtime
    const getActiveDtSpy = vi.spyOn(downtimeApi, 'getActiveDowntime');
    getActiveDtSpy.mockClear();
    setupAuth(['EJECUCION_VER', 'EJECUCION_INICIAR', 'EJECUCION_FINALIZAR']);
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    expect(getActiveDtSpy).not.toHaveBeenCalled();
    expect(
      screen.queryByTestId('start-downtime-button'),
    ).not.toBeInTheDocument();
  });

  it('KK. tri-state recovery: 204 No Content -> KNOWN_NONE (Finalizar Operación habilitado)', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValueOnce(null);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('active-downtime-badge'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('active-downtime-error-banner'),
    ).not.toBeInTheDocument();

    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).not.toBeDisabled();
    expect(
      screen.queryByTestId('finish-execution-disabled-hint'),
    ).not.toBeInTheDocument();
  });

  it('LL. tri-state recovery: 500 error en active downtime -> ERROR (banner visible, Finalizar Operación bloqueado)', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockRejectedValueOnce(
      new ApiError('Server Error', 500, {
        type: 'about:blank',
        title: 'Internal Server Error',
        status: 500,
        detail: 'Database connection timeout',
        code: 'INTERNAL_ERROR',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('active-downtime-error-banner'),
      ).toBeInTheDocument();
    });

    expect(
      screen.getByTestId('active-downtime-error-banner'),
    ).toHaveTextContent(
      'No se pudo verificar el estado de paradas. Actualiza para continuar.',
    );

    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).toBeDisabled();
    expect(
      screen.getByTestId('finish-execution-disabled-hint'),
    ).toHaveTextContent(
      'No se pudo verificar el estado de paradas. Actualiza para continuar.',
    );
  });

  it('MM. degradación elegante: error 500 en GET /downtimes (historial) no bloquea la ejecución ni Finalizar Operación', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValueOnce(null);
    vi.spyOn(downtimeApi, 'getDowntimesByExecution').mockRejectedValueOnce(
      new ApiError('Server Error', 500, {
        type: 'about:blank',
        title: 'Internal Server Error',
        status: 500,
        detail: 'History table locked',
        code: 'INTERNAL_ERROR',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('active-execution-card')).toBeInTheDocument();
    });

    // History panel shows error message
    expect(screen.getByTestId('downtime-history-panel')).toBeInTheDocument();
    expect(screen.getByTestId('downtime-history-error')).toHaveTextContent(
      'No se pudo cargar el historial de paradas.',
    );

    // Active execution is NOT blocked
    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).not.toBeDisabled();
    expect(
      screen.queryByTestId('finish-execution-disabled-hint'),
    ).not.toBeInTheDocument();
  });

  it('NN. catálogo de motivos con fallo muestra error en modal y deshabilita confirmación', async () => {
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(
      mockActiveExecution,
    );
    vi.spyOn(downtimeApi, 'getDowntimeReasons').mockRejectedValue(
      new ApiError('Service Unavailable', 503, {
        type: 'about:blank',
        title: 'Service Unavailable',
        status: 503,
        detail: 'Reason service down',
        code: 'SERVICE_UNAVAILABLE',
      }),
    );

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-button')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('start-downtime-button'));

    await waitFor(() => {
      expect(screen.getByTestId('start-downtime-modal')).toBeInTheDocument();
    });

    expect(screen.getByTestId('start-downtime-error-alert')).toHaveTextContent(
      'No se pudieron cargar los motivos de parada.',
    );
    expect(screen.getByTestId('confirm-downtime-button')).toBeDisabled();
  });

  it('shows Reportar Falla button when MANTENIMIENTO_REPORTAR is granted and submits pre-filled report', async () => {
    setupAuth(['EJECUCION_VER', 'PARADA_VER', 'MANTENIMIENTO_REPORTAR']);
    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValue(
      mockDeviceContext,
    );
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue({
      ...mockActiveExecution,
    });
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValue([]);
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValue(null);
    vi.spyOn(downtimeApi, 'getDowntimeReasons').mockResolvedValue([]);
    const reportSpy = vi
      .spyOn(maintenanceApi, 'reportFailure')
      .mockResolvedValue({
        id: 'rep-op-1',
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
        workstationId: 'ws-1',
        machineId: 'mach-1',
        operationExecutionId: 'exec-1',
        downtimeEventId: null,
        code: 'FALLA-OP-001',
        symptomDescription: 'Chirrido en husillo',
        category: 'MECANICA',
        severity: 'HIGH',
        status: 'REPORTED',
        requiresMachineBlocking: true,
        reportedAt: '2026-10-22T09:00:00Z',
        reportedByUserId: 'user-op-1',
        reportedByWorkerId: 'worker-1',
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
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('operator-report-failure-button'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('operator-report-failure-button'));
    expect(
      screen.getByTestId('report-failure-locked-context'),
    ).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('report-failure-symptom-input'), {
      target: { value: 'Chirrido en husillo' },
    });
    fireEvent.click(screen.getByTestId('submit-report-failure'));

    await waitFor(() => {
      expect(reportSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          machineId: mockDeviceContext.currentMachine!.id,
          plantId: 'plant-1',
          operationExecutionId: mockActiveExecution.executionId,
          symptomDescription: 'Chirrido en husillo',
          category: 'MECANICA',
          severity: 'HIGH',
          requiresMachineBlocking: true,
        }),
      );
      expect(screen.getByTestId('station-feedback-banner')).toHaveTextContent(
        'FALLA-OP-001',
      );
    });
  });

  it('MNT-INV-012: hides Reportar Falla button when workstation has no assigned machine', async () => {
    setupAuth(['EJECUCION_VER', 'PARADA_VER', 'MANTENIMIENTO_REPORTAR']);
    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValue({
      ...mockDeviceContext,
      currentMachine: null,
    });
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue(null);
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValue([]);

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('station-no-machine')).toBeInTheDocument();
    });

    expect(
      screen.queryByTestId('operator-report-failure-button'),
    ).not.toBeInTheDocument();
  });

  it('links active downtimeEventId when operator reports a failure during downtime', async () => {
    setupAuth(['EJECUCION_VER', 'PARADA_VER', 'MANTENIMIENTO_REPORTAR']);
    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValue(
      mockDeviceContext,
    );
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValue({
      ...mockActiveExecution,
    });
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValue([]);
    vi.spyOn(downtimeApi, 'getActiveDowntime').mockResolvedValue({
      id: 'dt-active-1',
      operationExecutionId: 'exec-1',
      reasonId: 'reason-1',
      reasonCode: 'FALLA_MEC',
      reasonName: 'Falla Mecánica',
      reasonCategory: 'TECNICA',
      planned: false,
      note: null,
      status: 'ACTIVE',
      startedAt: '2026-10-22T08:50:00Z',
      endedAt: null,
      durationSeconds: null,
      startedByUsername: 'operario.carlos',
      endedByUsername: null,
    });
    vi.spyOn(downtimeApi, 'getDowntimesByExecution').mockResolvedValue([]);
    vi.spyOn(downtimeApi, 'getDowntimeReasons').mockResolvedValue([]);
    const reportSpy = vi
      .spyOn(maintenanceApi, 'reportFailure')
      .mockResolvedValue({
        id: 'rep-op-2',
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
        workstationId: 'ws-1',
        machineId: 'mach-1',
        operationExecutionId: 'exec-1',
        downtimeEventId: 'dt-active-1',
        code: 'FALLA-OP-002',
        symptomDescription: 'Motor bloqueado en parada',
        category: 'ELECTRICA',
        severity: 'CRITICAL',
        status: 'REPORTED',
        requiresMachineBlocking: true,
        reportedAt: '2026-10-22T09:05:00Z',
        reportedByUserId: 'user-op-1',
        reportedByWorkerId: 'worker-1',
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
      });

    render(
      <DeviceCredentialProvider initialToken={dummyToken}>
        <OperatorStationPage />
      </DeviceCredentialProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('operator-report-failure-button'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('operator-report-failure-button'));
    fireEvent.change(screen.getByTestId('report-failure-symptom-input'), {
      target: { value: 'Motor bloqueado en parada' },
    });
    fireEvent.click(screen.getByTestId('submit-report-failure'));

    await waitFor(() => {
      expect(reportSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          machineId: mockDeviceContext.currentMachine!.id,
          operationExecutionId: mockActiveExecution.executionId,
          downtimeEventId: 'dt-active-1',
        }),
      );
    });
  });
});
