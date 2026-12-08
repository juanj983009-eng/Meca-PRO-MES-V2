import { executionApi } from '../../../api/executionApi';
import { productionApi } from '../../../api/productionApi';
import { downtimeApi } from '../../../api/downtimeApi';
import { ApiError } from '../../../api/types';
import type {
  OperationExecutionResponse,
  ActiveExecutionViewModel,
  DowntimeEvent,
  ActiveDowntimeStatus,
  StationDataResult,
} from '../execution.types';

/**
 * Maps raw backend OperationExecutionResponse DTO to UI ActiveExecutionViewModel.
 * Ensures `id` and `operationScheduleId` aliases are always populated.
 */
export function toActiveExecutionViewModel(
  dto: OperationExecutionResponse,
  enrichment?: { unitOfMeasure?: string; operationType?: string },
): ActiveExecutionViewModel {
  return {
    ...dto,
    id: dto.executionId,
    operationScheduleId: dto.scheduleId,
    operationType: enrichment?.operationType,
    unitOfMeasure: enrichment?.unitOfMeasure,
  };
}

/**
 * Enriches a raw backend active execution with secondary production metadata
 * (operationType and unitOfMeasure) without blocking display if secondary APIs fail.
 */
export async function enrichActiveExecution(
  active: OperationExecutionResponse,
): Promise<ActiveExecutionViewModel> {
  let operationType: string | undefined;
  let unitOfMeasure: string | undefined;

  try {
    const op = await productionApi.getOperation(active.operationId);
    if (op) {
      operationType = op.operationType;
      if (op.hpId) {
        try {
          const hp = await productionApi.getHp(op.hpId);
          if (hp) {
            unitOfMeasure = hp.unitOfMeasure;
          }
        } catch {
          // Secondary enrichment failure must not block display
        }
      }
    }
  } catch {
    // Secondary enrichment failure must not block display
  }

  return toActiveExecutionViewModel(active, { operationType, unitOfMeasure });
}

export async function loadStationData(
  deviceToken: string,
  options?: { canViewDowntime?: boolean },
): Promise<StationDataResult> {
  const deviceContext = await executionApi.getDeviceContext(deviceToken);

  if (!deviceContext.configured) {
    return {
      deviceContext,
      activeExecution: null,
      executionQueue: [],
      activeDowntime: null,
      activeDowntimeStatus: 'NONE',
      activeDowntimeError: null,
      downtimeHistory: [],
      downtimeHistoryError: null,
    };
  }

  const [rawActive, queue] = await Promise.all([
    executionApi.getActiveExecution(deviceToken),
    executionApi.getExecutionQueue(deviceToken),
  ]);

  let activeExecution: ActiveExecutionViewModel | null = null;
  let activeDowntime: DowntimeEvent | null = null;
  let activeDowntimeStatus: ActiveDowntimeStatus = 'NONE';
  let activeDowntimeError: string | null = null;
  let downtimeHistory: DowntimeEvent[] = [];
  let downtimeHistoryError: string | null = null;

  if (rawActive) {
    const canViewDt = options?.canViewDowntime !== false;

    const [enriched, activeResult, historyResult] = await Promise.all([
      enrichActiveExecution(rawActive),
      canViewDt
        ? downtimeApi
            .getActiveDowntime(rawActive.executionId)
            .then((event) => ({
              status: (event ? 'ACTIVE' : 'NONE') as ActiveDowntimeStatus,
              event,
              error: null as string | null,
            }))
            .catch(() => ({
              status: 'ERROR' as ActiveDowntimeStatus,
              event: null,
              error:
                'No se pudo verificar el estado de paradas. Actualiza para continuar.',
            }))
        : Promise.resolve({
            status: 'NONE' as ActiveDowntimeStatus,
            event: null,
            error: null,
          }),
      canViewDt
        ? downtimeApi
            .getDowntimesByExecution(rawActive.executionId)
            .then((events) => ({
              events: events ?? [],
              error: null as string | null,
            }))
            .catch(() => ({
              events: [] as DowntimeEvent[],
              error: 'No se pudo cargar el historial de paradas.',
            }))
        : Promise.resolve({
            events: [] as DowntimeEvent[],
            error: null,
          }),
    ]);

    activeExecution = enriched;
    activeDowntime = activeResult.event;
    activeDowntimeStatus = activeResult.status;
    activeDowntimeError = activeResult.error;
    downtimeHistory = historyResult.events;
    downtimeHistoryError = historyResult.error;

    // If secondary API did not provide unitOfMeasure/operationType, check if present in queue
    const matchingQueueItem = queue.find(
      (q) => q.operationId === rawActive.operationId,
    );
    if (!activeExecution.unitOfMeasure && matchingQueueItem?.unitOfMeasure) {
      activeExecution.unitOfMeasure = matchingQueueItem.unitOfMeasure;
    }
    if (!activeExecution.operationType && matchingQueueItem?.operationType) {
      activeExecution.operationType = matchingQueueItem.operationType;
    }
  }

  return {
    deviceContext,
    activeExecution,
    executionQueue: queue,
    activeDowntime,
    activeDowntimeStatus,
    activeDowntimeError,
    downtimeHistory,
    downtimeHistoryError,
  };
}

export function mapExecutionError(err: unknown): string {
  if (err instanceof ApiError) {
    const code = err.problem?.code || '';
    const detail = err.problem?.detail || err.message || '';

    if (err.status === 400) {
      return 'Datos de solicitud no válidos.';
    }

    if (err.status === 401) {
      return 'Sesión o credencial de terminal no válida.';
    }

    if (err.status === 403) {
      return 'No tienes autorización para realizar esta acción.';
    }

    if (err.status === 404) {
      return 'Recurso no encontrado o no disponible.';
    }

    if (err.status === 409) {
      if (
        code === 'EXECUTION_HAS_ACTIVE_DOWNTIME' ||
        detail.toLowerCase().includes('cannot complete') ||
        detail.toLowerCase().includes('finalizar')
      ) {
        return 'No se puede finalizar la operación mientras exista una parada activa.';
      }
      if (
        code === 'ACTIVE_DOWNTIME_ALREADY_EXISTS' ||
        detail.toLowerCase().includes('already exists') ||
        detail.toLowerCase().includes('parada activa')
      ) {
        return 'Ya existe una parada activa en esta ejecución.';
      }
      return 'El puesto o recurso ya está siendo utilizado.';
    }

    if (err.status === 422) {
      if (
        code === 'DOWNTIME_REASON_NOT_ACTIVE' ||
        detail.toLowerCase().includes('reason') ||
        detail.toLowerCase().includes('motivo')
      ) {
        return 'El motivo de parada seleccionado no está disponible o no es válido.';
      }
      if (
        code === 'INVALID_PROCESSED_QUANTITY' ||
        detail.includes('INVALID_PROCESSED_QUANTITY') ||
        detail.includes('cantidad procesada')
      ) {
        return 'La cantidad procesada debe coincidir con la cantidad planificada en esta fase.';
      }
      if (
        detail.toLowerCase().includes('machine') ||
        detail.toLowerCase().includes('máquina') ||
        detail.includes('MANTENIMIENTO') ||
        detail.includes('DETENIDA')
      ) {
        return 'La máquina del puesto no está disponible para iniciar esta operación.';
      }
      return 'No se puede procesar la operación en el estado actual del puesto o recurso.';
    }
  }

  return 'Ocurrió un error inesperado al procesar la solicitud.';
}
