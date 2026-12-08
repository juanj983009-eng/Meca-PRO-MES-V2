import { describe, it, expect, vi, beforeEach } from 'vitest';
import {
  toActiveExecutionViewModel,
  enrichActiveExecution,
  loadStationData,
  mapExecutionError,
} from './executionService';
import { executionApi } from '../../../api/executionApi';
import { productionApi } from '../../../api/productionApi';
import { ApiError } from '../../../api/types';
import type {
  OperationExecutionResponse,
  ExecutionQueueItemResponse,
  DeviceContextResponse,
} from '../execution.types';

describe('Execution Service & ViewModels', () => {
  const dummyExecutionId = 'b1b1b1b1-b1b1-b1b1-b1b1-b1b1b1b1b1b1';
  const dummyScheduleId = 'c2c2c2c2-c2c2-c2c2-c2c2-c2c2c2c2c2c2';
  const dummyOperationId = 'd3d3d3d3-d3d3-d3d3-d3d3-d3d3d3d3d3d3';

  const rawBackendActiveExecution: OperationExecutionResponse = {
    executionId: dummyExecutionId,
    scheduleId: dummyScheduleId,
    operationId: dummyOperationId,
    operationCode: 'OP-010',
    hpCode: 'HP-001',
    workOrderCode: 'OT-2026-001',
    status: 'IN_PROGRESS',
    workstationId: 'e4e4e4e4-e4e4-e4e4-e4e4-e4e4e4e4e4e4',
    workstationCode: 'EST-CNC-014',
    machineId: 'f5f5f5f5-f5f5-f5f5-f5f5-f5f5f5f5f5f5',
    machineCode: 'ST20-01',
    shiftId: 'a6a6a6a6-a6a6-a6a6-a6a6-a6a6a6a6a6a6',
    shiftCode: 'TURNO_M',
    startedAt: '2026-09-19T06:00:00Z',
    completedAt: null,
    processedQty: null,
    plannedQty: 10,
  };

  const rawQueueItem: ExecutionQueueItemResponse = {
    scheduleId: dummyScheduleId,
    operationId: dummyOperationId,
    queuePosition: 1,
    workOrderCode: 'OT-2026-001',
    hpCode: 'HP-001',
    hpPriority: 'HIGH',
    plannedQty: 10,
    unitOfMeasure: 'PZA',
    operationCode: 'OP-010',
    operationType: 'TORNEADO',
    estimatedDurationMinutes: 60,
    scheduledDate: '2026-09-19',
    shiftId: 'a6a6a6a6-a6a6-a6a6-a6a6-a6a6a6a6a6a6',
    shiftCode: 'TURNO_M',
    shiftName: 'Turno Mañana',
    workstationCode: 'EST-CNC-014',
    workstationName: 'Torno Haas 01',
  };

  const rawDeviceContext: DeviceContextResponse = {
    configured: true,
    workstation: {
      id: 'e4e4e4e4-e4e4-e4e4-e4e4-e4e4e4e4e4e4',
      code: 'EST-CNC-014',
      name: 'Torno Haas 01',
    },
    area: {
      id: '77777777-7777-7777-7777-777777777777',
      code: 'ARE-MEC-01',
      name: 'Mecanizado',
      areaType: 'MECANIZADO',
    },
    plant: {
      id: '88888888-8888-8888-8888-888888888888',
      code: 'PL-02',
      name: 'Planta 2',
    },
    device: {
      id: '99999999-9999-9999-9999-999999999999',
      code: 'TAB-017',
      name: 'Tablet Torno',
      deviceType: 'TABLET',
      status: 'PROVISIONED',
    },
    currentMachine: {
      id: 'f5f5f5f5-f5f5-f5f5-f5f5-f5f5f5f5f5f5',
      code: 'ST20-01',
      name: 'Haas ST-20',
      status: 'OPERATIVA',
    },
    message: null,
  };

  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('1. backendRawActiveExecution_isMappedCorrectly with aliases id and operationScheduleId', () => {
    const vm = toActiveExecutionViewModel(rawBackendActiveExecution);

    // Exact backend DTO fields
    expect(vm.executionId).toBe(dummyExecutionId);
    expect(vm.scheduleId).toBe(dummyScheduleId);
    expect(vm.operationId).toBe(dummyOperationId);
    expect(vm.startedAt).toBe('2026-09-19T06:00:00Z');
    expect(vm.status).toBe('IN_PROGRESS');
    expect(vm.completedAt).toBeNull();
    expect(vm.processedQty).toBeNull();
    expect(vm.plannedQty).toBe(10);

    // UI ViewModel aliases
    expect(vm.id).toBe(dummyExecutionId);
    expect(vm.operationScheduleId).toBe(dummyScheduleId);
  });

  it('2. enrichActiveExecution success adds operationType and unitOfMeasure', async () => {
    vi.spyOn(productionApi, 'getOperation').mockResolvedValueOnce({
      id: dummyOperationId,
      hpId: 'hp-999',
      code: 'OP-010',
      operationType: 'TORNEADO',
      sequenceNo: 1,
      description: 'Torneado de eje',
      status: 'IN_PROGRESS',
      requiredCapabilities: [],
      createdAt: '',
      updatedAt: '',
      version: 1,
    });
    vi.spyOn(productionApi, 'getHp').mockResolvedValueOnce({
      id: 'hp-999',
      workOrderId: 'wo-1',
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

    const enriched = await enrichActiveExecution(rawBackendActiveExecution);

    expect(enriched.id).toBe(dummyExecutionId);
    expect(enriched.executionId).toBe(dummyExecutionId);
    expect(enriched.operationType).toBe('TORNEADO');
    expect(enriched.unitOfMeasure).toBe('PZA');
  });

  it('3. enrichActiveExecution failure does not break or hide active execution', async () => {
    vi.spyOn(productionApi, 'getOperation').mockRejectedValueOnce(
      new Error('Network error on operations API'),
    );

    const enriched = await enrichActiveExecution(rawBackendActiveExecution);

    expect(enriched.id).toBe(dummyExecutionId);
    expect(enriched.executionId).toBe(dummyExecutionId);
    expect(enriched.status).toBe('IN_PROGRESS');
    expect(enriched.operationCode).toBe('OP-010');
    expect(enriched.operationType).toBeUndefined();
    expect(enriched.unitOfMeasure).toBeUndefined();
  });

  it('4. loadStationData populates activeExecution and executionQueue', async () => {
    vi.spyOn(executionApi, 'getDeviceContext').mockResolvedValueOnce(
      rawDeviceContext,
    );
    vi.spyOn(executionApi, 'getActiveExecution').mockResolvedValueOnce(
      rawBackendActiveExecution,
    );
    vi.spyOn(executionApi, 'getExecutionQueue').mockResolvedValueOnce([
      rawQueueItem,
    ]);
    vi.spyOn(productionApi, 'getOperation').mockResolvedValueOnce({
      id: dummyOperationId,
      hpId: 'hp-999',
      code: 'OP-010',
      operationType: 'TORNEADO',
      sequenceNo: 1,
      description: 'Torneado',
      status: 'IN_PROGRESS',
      requiredCapabilities: [],
      createdAt: '',
      updatedAt: '',
      version: 1,
    });

    const data = await loadStationData('dev-token-123');

    expect(data.deviceContext.configured).toBe(true);
    expect(data.activeExecution).not.toBeNull();
    expect(data.activeExecution?.id).toBe(dummyExecutionId);
    expect(data.activeExecution?.operationType).toBe('TORNEADO');
    expect(data.activeExecution?.unitOfMeasure).toBe('PZA'); // Inferred from matching queue item
    expect(data.executionQueue).toHaveLength(1);
  });

  it('5. mapExecutionError translates HTTP errors correctly', () => {
    const conflictError = new ApiError('Conflict', 409);
    expect(mapExecutionError(conflictError)).toContain(
      'ya está siendo utilizado',
    );

    const invalidQtyError = new ApiError('Invalid processed quantity', 422, {
      code: 'INVALID_PROCESSED_QUANTITY',
      detail: 'Processed quantity must match planned quantity',
    });
    expect(mapExecutionError(invalidQtyError)).toContain(
      'coincidir con la cantidad planificada',
    );

    const machineError = new ApiError('Machine in maintenance', 422, {
      detail: 'máquina en MANTENIMIENTO',
    });
    expect(mapExecutionError(machineError)).toContain(
      'máquina del puesto no está disponible',
    );

    const forbiddenError = new ApiError('Forbidden', 403);
    expect(mapExecutionError(forbiddenError)).toContain(
      'No tienes autorización',
    );

    const unauthorizedError = new ApiError('Unauthorized', 401);
    expect(mapExecutionError(unauthorizedError)).toContain(
      'Sesión o credencial de terminal no válida',
    );
  });
});
