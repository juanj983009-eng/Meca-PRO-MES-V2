import type {
  OperationExecutionResponse,
  ExecutionQueueItemResponse,
  DeviceContextResponse,
  CompleteExecutionRequest,
  OperationExecutionStatus,
  DowntimeCategory,
  DowntimeReason,
  DowntimeEvent,
  StartDowntimeRequest,
} from '../../api/types';

export type {
  OperationExecutionResponse,
  ExecutionQueueItemResponse,
  DeviceContextResponse,
  CompleteExecutionRequest,
  OperationExecutionStatus,
  DowntimeCategory,
  DowntimeReason,
  DowntimeEvent,
  StartDowntimeRequest,
};

/**
 * UI ViewModel for active execution in the operator station.
 * Separates raw HTTP DTO from presentation-layer enhancements.
 * Provides `id` as an alias for `executionId`, and `operationScheduleId` for `scheduleId`,
 * guaranteeing consistent access across the UI components.
 */
export interface ActiveExecutionViewModel extends OperationExecutionResponse {
  /** Operational execution ID alias (maps to executionId) */
  id: string;
  /** Operation schedule ID alias (maps to scheduleId) */
  operationScheduleId: string;
  /** Enriched operation type from production API (e.g. 'TORNEADO') */
  operationType?: string;
  /** Enriched unit of measure from production API / queue (e.g. 'PZA') */
  unitOfMeasure?: string;
}

/** Backward compatibility alias */
export type EnrichedActiveExecution = ActiveExecutionViewModel;

export type StationViewStatus =
  'loading' | 'unconfigured' | 'forbidden' | 'error' | 'ready';

export type ActiveDowntimeStatus = 'NONE' | 'ACTIVE' | 'ERROR';

export interface StationDataResult {
  deviceContext: DeviceContextResponse;
  activeExecution: ActiveExecutionViewModel | null;
  executionQueue: ExecutionQueueItemResponse[];
  activeDowntime: DowntimeEvent | null;
  activeDowntimeStatus: ActiveDowntimeStatus;
  activeDowntimeError: string | null;
  downtimeHistory: DowntimeEvent[];
  downtimeHistoryError: string | null;
}
