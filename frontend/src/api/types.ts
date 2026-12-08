export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  code?: string;
  [key: string]: unknown;
}

export class ApiError extends Error {
  public readonly status: number;
  public readonly code?: string;
  public readonly detail?: string;
  public readonly problem?: ProblemDetail;

  constructor(message: string, status: number, problem?: ProblemDetail) {
    super(problem?.detail || message);
    this.name = 'ApiError';
    this.status = status;
    this.code = problem?.code;
    this.detail = problem?.detail;
    this.problem = problem;
  }
}

export type ScopeType = 'COMPANY' | 'PLANT' | 'AREA';

export interface UserScope {
  id: string;
  scopeType: ScopeType;
  companyId: string | null;
  plantId: string | null;
  areaId: string | null;
}

export interface User {
  id: string;
  username: string;
  workerName: string;
  roles: string[];
  permissions: string[];
  scopes: UserScope[];
}

export interface LoginResponse {
  user: User;
}

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface CsrfResponse {
  token: string;
  headerName: string;
  parameterName: string;
}

// ----------------------
// Organization Types
// ----------------------

export type PlantStatus = 'ACTIVA' | 'INACTIVA';

export interface Plant {
  id: string;
  companyId: string;
  code: string;
  name: string;
  description?: string;
  location?: string;
  status: PlantStatus;
}

export type AreaType =
  | 'MECANIZADO'
  | 'HIDRAULICA'
  | 'CALIDAD'
  | 'ALMACEN'
  | 'SIG'
  | 'MANTENIMIENTO'
  | 'ACABADOS';

export type AreaStatus = 'ACTIVA' | 'INACTIVA';

export interface Area {
  id: string;
  plantId: string;
  code: string;
  name: string;
  areaType: AreaType;
  status: AreaStatus;
}

export type WorkstationType =
  'MAQUINA' | 'BANCO' | 'INSPECCION' | 'ENSAMBLE' | 'ALMACEN';

export type WorkstationStatus = 'ACTIVA' | 'INACTIVA' | 'MANTENIMIENTO';

export interface Workstation {
  id: string;
  areaId: string;
  code: string;
  name: string;
  workstationType: WorkstationType;
  status: WorkstationStatus;
}

// ----------------------
// Resources Types
// ----------------------

export type OperationalStatus =
  | 'OPERATIVA'
  | 'EN_PRODUCCION'
  | 'DETENIDA'
  | 'MANTENIMIENTO'
  | 'FUERA_DE_SERVICIO'
  | 'DISPONIBLE'
  | 'PARADA';

export interface MachineLocation {
  plantId?: string;
  plantCode?: string;
  plantName?: string;
  areaId?: string;
  areaCode?: string;
  areaName?: string;
  workstationId?: string;
  workstationCode?: string;
  workstationName?: string;
}

export interface Machine {
  id: string;
  companyId: string;
  code: string;
  name: string;
  machineType: string;
  manufacturer?: string;
  model?: string;
  serialNumber?: string;
  operationalStatus: OperationalStatus;
  active: boolean;
  currentLocation?: MachineLocation | null;
}

export interface MachineAssignmentHistoryItem {
  id: string;
  workstationId: string;
  workstationCode: string;
  workstationName: string;
  validFrom: string;
  validTo?: string | null;
  reason?: string;
  assignedBy: string;
}

export interface MachineWithHistory {
  machine: Machine;
  history: MachineAssignmentHistoryItem[];
}

export interface ScheduledOperationImpact {
  scheduleId: string;
  version: number;
  operationId: string;
  operationCode: string;
  operationType: string;
  workstationId: string;
  scheduledDate: string;
  shiftId: string;
  shiftCode: string;
  queuePosition: number;
}

export interface TransferImpactResponse {
  machineId: string;
  machineCode: string;
  machineStatus: OperationalStatus;
  expectUnassigned: boolean;
  expectedAssignmentId: string | null;
  sourceWorkstation: WorkstationSummary | null;
  targetWorkstation: WorkstationSummary;
  deviceOnSource: {
    id: string;
    code: string;
    name: string;
    note: string;
  } | null;
  originScheduledOperations: ScheduledOperationImpact[];
  targetScheduledOperations: ScheduledOperationImpact[];
  impactDigest: string;
}

export interface TransferMachineRequest {
  targetWorkstationId: string;
  reason: string;
  expectUnassigned: boolean;
  expectedAssignmentId: string | null;
  expectedImpactDigest: string;
}

export type DeviceType = 'TABLET' | 'TERMINAL_FIJO' | 'LECTOR_BARCODE';
export type DeviceStatus =
  'PROVISIONED' | 'UNPROVISIONED' | 'REVOKED' | 'INACTIVE';

export interface WorkstationSummary {
  id: string;
  code: string;
  name: string;
}

export interface Device {
  id: string;
  companyId: string;
  code: string;
  name: string;
  deviceType: DeviceType;
  status: DeviceStatus;
  isProvisioned: boolean;
  currentWorkstation?: WorkstationSummary | null;
}

export interface AssignWorkstationRequest {
  workstationId: string;
  reason: string;
}

export interface DeviceProvisionResponse {
  deviceId: string;
  code: string;
  deviceToken: string;
  warning: string;
}

// ----------------------
// Device Context Types
// ----------------------

export interface DeviceSummary {
  id: string;
  code: string;
  name: string;
  deviceType: DeviceType;
  status: DeviceStatus;
}

export interface AreaSummary {
  id: string;
  code: string;
  name: string;
  areaType: string;
}

export interface PlantSummary {
  id: string;
  code: string;
  name: string;
}

export interface MachineSummary {
  id: string;
  code: string;
  name: string;
  status: string;
}

export interface DeviceContextResponse {
  configured: boolean;
  device?: DeviceSummary | null;
  workstation?: WorkstationSummary | null;
  area?: AreaSummary | null;
  plant?: PlantSummary | null;
  currentMachine?: MachineSummary | null;
  message?: string | null;
}

// ----------------------
// Identity Types
// ----------------------

export type UserStatus =
  'ACTIVE' | 'INACTIVE' | 'SUSPENDED' | 'ACTIVO' | 'INACTIVO' | 'BLOQUEADO';

export interface Worker {
  id: string;
  companyId: string;
  employeeCode: string;
  firstName: string;
  lastName: string;
  documentNumber?: string;
  active: boolean;
}

export interface UserDetail {
  id: string;
  companyId: string;
  workerId?: string | null;
  username: string;
  status: UserStatus;
  roles: string[];
  scopes: UserScope[];
}

export interface RoleInfo {
  code: string;
  name: string;
  description: string;
  permissions: string[];
}

// ----------------------
// Production Types (Phase 3)
// ----------------------

export type WorkOrderOrigin = 'CUSTOMER' | 'INTERNAL';
export type WorkOrderStatus =
  'DRAFT' | 'CONFIRMED' | 'IN_PRODUCTION' | 'COMPLETED' | 'CANCELLED';
export type HpPriority = 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT';
export type HpStatus =
  'DRAFT' | 'PLANNED' | 'IN_PROGRESS' | 'PRODUCTION_COMPLETED' | 'CANCELLED';
export type OperationStatus =
  'PENDING' | 'READY' | 'SCHEDULED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type CustomerStatus = 'ACTIVO' | 'INACTIVO';

export interface CustomerSummaryDto {
  id: string;
  code: string;
  name: string;
}

export type PlantSummaryDto = PlantSummary;

export interface CapabilitySummaryDto {
  id: string;
  code: string;
  name: string;
}

export interface CustomerDto {
  id: string;
  companyId: string;
  code: string;
  name: string;
  taxId?: string | null;
  status: CustomerStatus;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface CreateCustomerRequest {
  code: string;
  name: string;
  taxId?: string;
}

export interface UpdateCustomerRequest {
  name?: string;
  taxId?: string;
  status?: CustomerStatus;
}

export interface WorkOrderResponse {
  id: string;
  code: string;
  origin: WorkOrderOrigin;
  customerReference?: string | null;
  description: string;
  requestedQty: number;
  unitOfMeasure: string;
  receivedAt?: string | null;
  requiredDate?: string | null;
  status: WorkOrderStatus;
  cancellationReason?: string | null;
  cancelledAt?: string | null;
  plant: PlantSummaryDto;
  customer?: CustomerSummaryDto | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export type WorkOrderSummaryResponse = WorkOrderResponse;

export interface CreateWorkOrderRequest {
  plantId: string;
  itemId: string;
  customerId?: string | null;
  code: string;
  origin: WorkOrderOrigin;
  customerReference?: string;
  description: string;
  requestedQty: number;
  unitOfMeasure: string;
  receivedAt?: string;
  requiredDate?: string;
}

export interface UpdateWorkOrderRequest {
  customerReference?: string;
  description?: string;
  requiredDate?: string;
}

export interface CancelWorkOrderRequest {
  reason: string;
}

export interface HpResponse {
  id: string;
  workOrderId: string;
  code: string;
  sequenceInOrder: number;
  plannedQty: number;
  unitOfMeasure: string;
  priority: HpPriority;
  priorityReason?: string | null;
  priorityChangedAt?: string | null;
  priorityChangedBy?: string | null;
  status: HpStatus;
  description?: string | null;
  cancellationReason?: string | null;
  cancelledAt?: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export type HpSummaryResponse = HpResponse;

export interface CreateHpRequest {
  code: string;
  sequenceInOrder: number;
  plannedQty: number;
  unitOfMeasure: string;
  priority?: HpPriority;
  description?: string;
}

export interface UpdateHpRequest {
  plannedQty?: number;
  description?: string;
}

export interface ChangeHpPriorityRequest {
  priority: HpPriority;
  reason: string;
}

export interface CancelHpRequest {
  reason: string;
}

export interface OperationResponse {
  id: string;
  hpId: string;
  sequenceNo: number;
  code: string;
  operationType: string;
  description: string;
  estimatedDurationMinutes?: number | null;
  status: OperationStatus;
  cancellationReason?: string | null;
  cancelledAt?: string | null;
  requiredCapabilities: CapabilitySummaryDto[];
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface CreateOperationRequest {
  sequenceNo: number;
  code: string;
  operationType: string;
  description: string;
  estimatedDurationMinutes?: number;
  requiredCapabilityIds?: string[];
}

export interface UpdateOperationRequest {
  description?: string;
  estimatedDurationMinutes?: number;
  requiredCapabilityIds?: string[];
}

export interface CancelOperationRequest {
  reason: string;
}

// ----------------------
// Planning Types (Phase 4)
// ----------------------

export type OperationScheduleStatus = 'SCHEDULED' | 'RESCHEDULED' | 'CANCELLED';

export interface ReadyOperationDto {
  operationId: string;
  operationCode: string;
  operationType: string;
  description?: string | null;
  estimatedDurationMinutes?: number | null;
  requiredCapabilities: CapabilitySummaryDto[];
  hpId: string;
  hpCode: string;
  hpPriority: HpPriority;
  workOrderId: string;
  workOrderCode: string;
  requiredDate?: string | null;
}

export interface PlanningQueueItemDto {
  scheduleId: string;
  queuePosition: number;
  operationId: string;
  operationCode: string;
  operationType: string;
  estimatedDurationMinutes?: number | null;
  hpId: string;
  hpCode: string;
  hpPriority: HpPriority;
  workOrderId: string;
  workOrderCode: string;
  workstationId: string;
  workstationCode: string;
  workstationName: string;
  shiftId: string;
  shiftCode: string;
  shiftName: string;
  scheduledDate: string;
}

export interface OperationScheduleResponse {
  id: string;
  operationId: string;
  workstationId: string;
  shiftId: string;
  scheduledDate: string;
  queuePosition: number;
  status: OperationScheduleStatus;
  previousScheduleId?: string | null;
  scheduledByUserId: string;
  scheduledAt: string;
  rescheduledByUserId?: string | null;
  rescheduledAt?: string | null;
  rescheduleReason?: string | null;
  cancelledByUserId?: string | null;
  cancelledAt?: string | null;
  cancellationReason?: string | null;
  version: number;
}

export interface OperationScheduleHistoryDto {
  scheduleId: string;
  status: OperationScheduleStatus;
  workstationId: string;
  workstationCode: string;
  workstationName: string;
  shiftId: string;
  shiftCode: string;
  shiftName: string;
  scheduledDate: string;
  queuePosition: number;
  previousScheduleId?: string | null;
  scheduledAt: string;
  scheduledByUserId: string;
  scheduledByUsername?: string | null;
  rescheduledAt?: string | null;
  rescheduledByUserId?: string | null;
  rescheduledByUsername?: string | null;
  rescheduleReason?: string | null;
  cancelledAt?: string | null;
  cancelledByUserId?: string | null;
  cancelledByUsername?: string | null;
  cancellationReason?: string | null;
}

export interface ShiftDto {
  id: string;
  code: string;
  name: string;
  startTime: string;
  endTime: string;
  active: boolean;
}

export interface ScheduleOperationRequest {
  workstationId: string;
  shiftId: string;
  scheduledDate: string;
  queuePosition?: number | null;
}

export interface RescheduleOperationRequest {
  targetWorkstationId: string;
  targetShiftId: string;
  targetScheduledDate: string;
  targetQueuePosition?: number | null;
  reason: string;
}

export interface CancelScheduleRequest {
  reason: string;
}

export interface ReorderQueueRequest {
  scheduledDate: string;
  shiftId: string;
  orderedScheduleIds: string[];
}

// ----------------------------------------------------
// Phase 5 — Operation Execution Types
// ----------------------------------------------------
export type OperationExecutionStatus = 'IN_PROGRESS' | 'COMPLETED';

export interface OperationExecutionResponse {
  executionId: string;
  scheduleId: string;
  operationId: string;
  operationCode: string;
  hpCode: string;
  workOrderCode: string;
  status: OperationExecutionStatus;
  workstationId: string;
  workstationCode: string;
  machineId?: string | null;
  machineCode?: string | null;
  shiftId: string;
  shiftCode: string;
  startedAt: string;
  completedAt?: string | null;
  processedQty?: number | null;
  plannedQty: number;
}

export interface ExecutionQueueItemResponse {
  scheduleId: string;
  operationId: string;
  queuePosition: number;
  workOrderCode: string;
  hpCode: string;
  hpPriority: string;
  plannedQty: number;
  unitOfMeasure: string;
  operationCode: string;
  operationType: string;
  estimatedDurationMinutes: number;
  scheduledDate: string;
  shiftId: string;
  shiftCode: string;
  shiftName: string;
  workstationCode: string;
  workstationName: string;
}

export interface CompleteExecutionRequest {
  processedQty: number;
}

// ----------------------------------------------------
// Phase 6 — Downtime Types
// ----------------------------------------------------
export type DowntimeCategory =
  'OPERACIONAL' | 'TECNICA' | 'LOGISTICA' | 'CALIDAD';

export interface DowntimeReason {
  id: string;
  code: string;
  name: string;
  category: DowntimeCategory;
  planned: boolean;
}

export interface DowntimeEvent {
  id: string;
  operationExecutionId: string;
  reasonId: string;
  reasonCode: string;
  reasonName: string;
  reasonCategory: DowntimeCategory;
  planned: boolean;
  note?: string | null;
  status: 'ACTIVE' | 'CLOSED' | string;
  startedAt: string;
  endedAt?: string | null;
  durationSeconds?: number | null;
  startedByUsername: string;
  endedByUsername?: string | null;
}

export interface StartDowntimeRequest {
  reasonId: string;
  note?: string;
}

// ----------------------------------------------------
// Phase 8 — Warehouse Types
// ----------------------------------------------------

export type ItemType =
  | 'RAW_MATERIAL'
  | 'COMPONENT'
  | 'WIP'
  | 'FINISHED_GOOD'
  | 'TOOLING'
  | 'CONSUMABLE';

export type WarehouseType =
  'GENERAL' | 'RAW_MATERIALS' | 'WIP' | 'FINISHED_GOODS' | 'TOOLS';

export type InventoryMovementType =
  | 'RECEIPT'
  | 'ISSUE'
  | 'TRANSFER'
  | 'PRODUCTION_RECEIPT'
  | 'PRODUCTION_CONSUMPTION'
  | 'ADJUSTMENT_IN'
  | 'ADJUSTMENT_OUT';

export type AdjustmentType = 'ADJUSTMENT_IN' | 'ADJUSTMENT_OUT';

export type MovementStatus = 'POSTED';

export interface Item {
  id: string;
  companyId: string;
  code: string;
  name: string;
  description?: string | null;
  itemType: ItemType;
  unitOfMeasure: string;
  lotTracked: boolean;
  minStock: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface Warehouse {
  id: string;
  plantId: string;
  code: string;
  name: string;
  warehouseType: WarehouseType;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface StorageLocation {
  id: string;
  warehouseId: string;
  code: string;
  name: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface StockBalance {
  id: string;
  itemId: string;
  itemCode: string;
  itemName: string;
  storageLocationId: string;
  storageLocationCode: string;
  warehouseId: string;
  warehouseCode: string;
  lotId?: string | null;
  lotNumber?: string | null;
  quantity: number;
  availableQty: number;
  lowStock?: boolean | null;
}

export interface Lot {
  id: string;
  itemId: string;
  itemCode?: string | null;
  lotNumber: string;
  supplierLot?: string | null;
  hpId?: string | null;
  createdAt: string;
}

export interface InventoryMovementLine {
  id: string;
  movementId: string;
  lineNumber: number;
  itemId: string;
  itemCode: string;
  itemName: string;
  lotId?: string | null;
  lotNumber?: string | null;
  fromLocationId?: string | null;
  fromLocationCode?: string | null;
  toLocationId?: string | null;
  toLocationCode?: string | null;
  quantity: number;
  createdAt: string;
}

export interface InventoryMovement {
  id: string;
  companyId: string;
  plantId: string;
  movementNumber: string;
  movementType: InventoryMovementType;
  status: MovementStatus;
  referenceType?: string | null;
  referenceId?: string | null;
  reason?: string | null;
  performedByUserId: string;
  occurredAt: string;
  createdAt: string;
  lines: InventoryMovementLine[];
}

export interface CreateItemRequest {
  code: string;
  name: string;
  description?: string;
  itemType: ItemType;
  unitOfMeasure: string;
  lotTracked: boolean;
  minStock: number;
  active: boolean;
}

export interface UpdateItemRequest {
  code: string;
  name: string;
  description?: string;
  itemType: ItemType;
  unitOfMeasure: string;
  lotTracked: boolean;
  minStock: number;
  active: boolean;
}

export interface CreateWarehouseRequest {
  plantId: string;
  code: string;
  name: string;
  warehouseType?: WarehouseType;
  active?: boolean;
}

export interface CreateStorageLocationRequest {
  warehouseId: string;
  code: string;
  name: string;
  active?: boolean;
}

export interface ReceiptRequest {
  itemId: string;
  destinationLocationId: string;
  quantity: number;
  supplierLot?: string;
  notes?: string;
}

export interface IssueRequest {
  itemId: string;
  sourceLocationId: string;
  lotId?: string;
  quantity: number;
  notes?: string;
}

export interface TransferRequest {
  itemId: string;
  fromLocationId: string;
  toLocationId: string;
  lotId?: string;
  quantity: number;
  notes?: string;
}

export interface AdjustmentRequest {
  adjustmentType: AdjustmentType;
  itemId: string;
  locationId: string;
  lotId?: string;
  quantity: number;
  reason: string;
  notes?: string;
}

export interface ProductionReceiptRequest {
  qualityReleaseId: string;
  destinationLocationId: string;
  notes?: string;
}

export interface PendingProductionRelease {
  qualityReleaseId: string;
  releasedQty: number;
  releasedAt: string;
  hpId: string;
  hpCode: string;
  workOrderId: string;
  workOrderCode: string;
  itemId: string;
  itemCode: string;
  itemName: string;
  unitOfMeasure: string;
  plantId: string;
  plantCode: string;
  plantName: string;
}

export interface ProductionConsumptionRequest {
  hpId: string;
  itemId: string;
  sourceLocationId: string;
  lotId?: string;
  quantity: number;
  notes?: string;
}

export interface ListItemsFilter {
  itemType?: ItemType;
  active?: boolean;
  search?: string;
}

export interface ListWarehousesFilter {
  plantId?: string;
  active?: boolean;
}

export interface ListLocationsFilter {
  warehouseId?: string;
  plantId?: string;
  active?: boolean;
}

export interface ListStockFilter {
  plantId?: string;
  warehouseId?: string;
  locationId?: string;
  itemId?: string;
  lotId?: string;
  lowStock?: boolean;
}

export interface ListMovementsFilter {
  plantId?: string;
  movementType?: InventoryMovementType;
  from?: string;
  to?: string;
}

// ----------------------------------------------------
// Phase 9 — SIG (Sistema Integrado de Gestión) Types
// ----------------------------------------------------

export type SigEventType =
  | 'UNSAFE_ACT'
  | 'INCIDENT'
  | 'ACCIDENT'
  | 'UNSAFE_CONDITION'
  | 'SAFETY_OBSERVATION';

export type SigSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type SigEventStatus =
  | 'REPORTED'
  | 'UNDER_INVESTIGATION'
  | 'ACTIONS_PENDING'
  | 'CLOSED'
  | 'DISMISSED';

export type SigCorrectiveActionStatus =
  'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'VERIFIED' | 'CANCELLED';

export type SigRiskAssessmentStatus =
  'DRAFT' | 'ACTIVE' | 'SUPERSEDED' | 'ARCHIVED';

export type SigRiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type SigPpeAssignmentStatus = 'DELIVERED' | 'RETURNED' | 'REPLACED';

export type SigPpeEffectiveStatus =
  'ACTIVE' | 'EXPIRED' | 'RETURNED' | 'REPLACED';

export type SigWasteStatus = 'GENERATED' | 'DISPOSED' | 'CANCELLED';

export interface SigEvent {
  id: string;
  companyId: string;
  plantId: string;
  areaId?: string | null;
  workstationId?: string | null;
  machineId?: string | null;
  affectedWorkerId?: string | null;
  type: SigEventType;
  severity: SigSeverity;
  occurredAt: string;
  title: string;
  description: string;
  immediateAction?: string | null;
  status: SigEventStatus;
  reportedByUserId: string;
  reportedAt: string;
  investigatedByUserId?: string | null;
  investigationNotes?: string | null;
  closedAt?: string | null;
}

export interface CreateSigEventRequest {
  companyId: string;
  plantId: string;
  areaId?: string | null;
  workstationId?: string | null;
  machineId?: string | null;
  affectedWorkerId?: string | null;
  type: SigEventType;
  severity: SigSeverity;
  occurredAt: string;
  title: string;
  description: string;
  immediateAction?: string | null;
}

export interface DismissSigEventRequest {
  reason: string;
}

export interface SigCorrectiveAction {
  id: string;
  eventId: string;
  description: string;
  responsibleWorkerId?: string | null;
  dueDate: string;
  status: SigCorrectiveActionStatus;
  assignedByUserId: string;
  completedAt?: string | null;
  verifiedByUserId?: string | null;
  verifiedAt?: string | null;
  verificationNotes?: string | null;
  cancelledByUserId?: string | null;
  cancelledAt?: string | null;
  cancellationReason?: string | null;
}

export interface CreateSigCorrectiveActionRequest {
  description: string;
  responsibleWorkerId?: string | null;
  dueDate: string;
}

export interface VerifySigCorrectiveActionRequest {
  verificationNotes: string;
}

export interface CancelSigCorrectiveActionRequest {
  reason: string;
}

export interface SigRiskAssessment {
  id: string;
  companyId: string;
  plantId: string;
  areaId?: string | null;
  code: string;
  name: string;
  revisionNumber: number;
  status: SigRiskAssessmentStatus;
  createdByUserId: string;
  approvedByUserId?: string | null;
  effectiveFrom?: string | null;
  activatedAt?: string | null;
}

export interface CreateRiskAssessmentRequest {
  companyId: string;
  plantId: string;
  areaId?: string | null;
  code: string;
  name: string;
}

export interface SigRiskAssessmentItem {
  id: string;
  assessmentId: string;
  sequenceNo: number;
  processName: string;
  activity: string;
  routine: boolean;
  hazard: string;
  risk: string;
  existingControls: string;
  proposedControls: string;
  probability: number;
  severity: number;
  riskScore: number;
  riskLevel: SigRiskLevel;
  responsibleUserId?: string | null;
}

export interface AddRiskAssessmentItemRequest {
  processName: string;
  activity: string;
  routine: boolean;
  hazard: string;
  risk: string;
  existingControls: string;
  proposedControls: string;
  probability: number;
  severity: number;
  responsibleUserId?: string | null;
}

export interface ActivateRiskAssessmentRequest {
  effectiveFrom: string;
}

export interface SigPpeDefinition {
  id: string;
  companyId: string;
  itemId: string;
  replacementDays?: number | null;
  requiresReturn: boolean;
  active: boolean;
  itemCode?: string | null;
  itemName?: string | null;
  itemDescription?: string | null;
  unitOfMeasure?: string | null;
  purpose?: string | null;
  characteristics?: string | null;
  usageRecommendations?: string | null;
  hasImage?: boolean;
  imageUrl?: string | null;
  imageFilename?: string | null;
  imageUpdatedAt?: string | null;
}

export interface CreatePpeDefinitionRequest {
  companyId: string;
  itemId: string;
  replacementDays?: number | null;
  requiresReturn: boolean;
  active: boolean;
  purpose?: string | null;
  characteristics?: string | null;
  usageRecommendations?: string | null;
}

export interface UpdatePpeDefinitionRequest {
  replacementDays?: number | null;
  requiresReturn: boolean;
  active: boolean;
  purpose?: string | null;
  characteristics?: string | null;
  usageRecommendations?: string | null;
}

export interface SigPpeAssignment {
  id: string;
  companyId: string;
  workerId: string;
  itemId: string;
  quantity: number;
  deliveredAt: string;
  expiresAt?: string | null;
  deliveredByUserId: string;
  warehouseMovementId?: string | null;
  notes?: string | null;
  persistedStatus: SigPpeAssignmentStatus;
  effectiveStatus: SigPpeEffectiveStatus;
}

export interface DeliverPpeRequest {
  companyId: string;
  workerId: string;
  ppeDefinitionId: string;
  sourceLocationId: string;
  lotId?: string | null;
  quantity: number;
  expiresAt?: string | null;
  notes?: string | null;
}

export interface ReplacePpeRequest {
  sourceLocationId: string;
  lotId?: string | null;
  quantity: number;
  expiresAt?: string | null;
  notes?: string | null;
}

export interface SigWasteType {
  id: string;
  companyId: string;
  code: string;
  name: string;
  hazardous: boolean;
  unitOfMeasure: string;
  active: boolean;
}

export interface CreateWasteTypeRequest {
  companyId: string;
  code: string;
  name: string;
  hazardous: boolean;
  unitOfMeasure: string;
  active: boolean;
}

export interface UpdateWasteTypeRequest {
  name: string;
  hazardous: boolean;
  active: boolean;
}

export interface SigWasteRecord {
  id: string;
  companyId: string;
  plantId: string;
  areaId?: string | null;
  wasteTypeId: string;
  quantity: number;
  status: SigWasteStatus;
  recordedByUserId: string;
  recordedAt: string;
  disposedByUserId?: string | null;
  disposedAt?: string | null;
  cancelledByUserId?: string | null;
  cancelledAt?: string | null;
  cancellationReason?: string | null;
  notes?: string | null;
}

export interface RecordWasteRequest {
  companyId: string;
  plantId: string;
  areaId?: string | null;
  wasteTypeId: string;
  quantity: number;
  notes?: string | null;
}

export interface CancelWasteRecordRequest {
  reason: string;
}

export interface ListSigEventsFilter {
  companyId?: string;
  plantId?: string;
  areaId?: string;
  type?: SigEventType;
  severity?: SigSeverity;
  status?: SigEventStatus;
}

export interface ListRiskAssessmentsFilter {
  companyId?: string;
  plantId?: string;
  areaId?: string;
}

export interface ListWasteRecordsFilter {
  companyId?: string;
  plantId?: string;
  areaId?: string;
  status?: SigWasteStatus;
}

// ==========================================
// Phase 10: Maintenance Types
// ==========================================

export type FailureCategory =
  | 'MECANICA'
  | 'ELECTRICA'
  | 'HIDRAULICA'
  | 'NEUMATICA'
  | 'CONTROL'
  | 'LUBRICACION'
  | 'REFRIGERACION'
  | 'SEGURIDAD'
  | 'DESCONOCIDA'
  | 'OTRA';

export type FailureSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type FailureReportStatus =
  | 'REPORTED'
  | 'ACKNOWLEDGED'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'RESOLVED'
  | 'CLOSED'
  | 'CANCELLED';

export type InterventionResult =
  'IN_PROGRESS' | 'SUCCESSFUL' | 'INCOMPLETE' | 'UNRESOLVED';

export interface FailureReport {
  id: string;
  companyId: string;
  plantId: string | null;
  areaId: string | null;
  workstationId: string | null;
  machineId: string;
  operationExecutionId: string | null;
  downtimeEventId: string | null;
  code: string;
  symptomDescription: string;
  category: FailureCategory;
  severity: FailureSeverity;
  status: FailureReportStatus;
  requiresMachineBlocking: boolean;
  reportedAt: string;
  reportedByUserId: string;
  reportedByWorkerId: string | null;
  acknowledgedAt: string | null;
  acknowledgedByUserId: string | null;
  assignedToWorkerId: string | null;
  assignedAt: string | null;
  assignedByUserId: string | null;
  resolvedAt: string | null;
  resolvedByUserId: string | null;
  closedAt: string | null;
  closedByUserId: string | null;
  cancellationReason: string | null;
  cancelledAt: string | null;
  cancelledByUserId: string | null;
  reportedByWorkerDisplay?: string | null;
  assignedToWorkerDisplay?: string | null;
}

export interface MaintenanceIntervention {
  id: string;
  failureReportId: string;
  machineId: string;
  technicianWorkerId: string;
  technicianUserId: string | null;
  startedAt: string;
  endedAt: string | null;
  diagnosis: string | null;
  actionsPerformed: string | null;
  observations: string | null;
  result: InterventionResult;
  technicianWorkerDisplay?: string | null;
}

export interface MaintenanceTechnician {
  id: string;
  employeeCode: string;
  firstName: string;
  lastName: string;
  active: boolean;
}

export interface ListMaintenanceTechniciansFilter {
  companyId?: string;
  plantId?: string;
  areaId?: string;
}

export interface MachineRelease {
  id: string;
  failureReportId: string;
  machineId: string;
  releasedByUserId: string;
  releasedAt: string;
  verificationNotes: string;
  observations: string | null;
}

export interface FailureReportDetail {
  report: FailureReport;
  interventions: MaintenanceIntervention[];
  release: MachineRelease | null;
}

export interface MachineMaintenanceHistory {
  machineId: string;
  reports: FailureReportDetail[];
}

export interface ReportFailureRequest {
  machineId: string;
  plantId?: string | null;
  operationExecutionId?: string | null;
  downtimeEventId?: string | null;
  symptomDescription: string;
  category: FailureCategory;
  severity: FailureSeverity;
  requiresMachineBlocking?: boolean;
}

export interface AssignTechnicianRequest {
  technicianWorkerId: string;
}

export interface StartInterventionRequest {
  technicianWorkerId: string;
  observations?: string | null;
}

export interface FinishInterventionRequest {
  result: InterventionResult;
  diagnosis?: string | null;
  actionsPerformed?: string | null;
  observations?: string | null;
}

export interface ReleaseMachineRequest {
  verificationNotes: string;
  observations?: string | null;
}

export interface CancelFailureReportRequest {
  cancellationReason: string;
}

export interface ListFailureReportsFilter {
  companyId?: string;
  plantId?: string;
  areaId?: string;
  machineId?: string;
  status?: FailureReportStatus;
  severity?: FailureSeverity;
}
