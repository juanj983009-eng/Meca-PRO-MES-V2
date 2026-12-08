export type HpQualityState =
  | 'WAITING_INSPECTION'
  | 'IN_INSPECTION'
  | 'CONFORMING_PENDING_RELEASE'
  | 'NON_CONFORMING_PENDING_DISPOSITION'
  | 'IN_REWORK'
  | 'WAITING_REINSPECTION'
  | 'RELEASED'
  | 'PARTIALLY_RELEASED'
  | 'SCRAPPED'
  | 'CLOSED_WITH_SCRAP';

export type InspectionStatus = 'IN_PROGRESS' | 'COMPLETED';

export type InspectionType = 'FINAL' | 'REWORK_REINSPECTION';

export type InspectionResult =
  'CONFORMING' | 'PARTIALLY_CONFORMING' | 'NON_CONFORMING';

export type MeasurementType = 'NUMERIC' | 'ATTRIBUTE';

export type DefectCode =
  | 'DIMENSION_FUERA_TOLERANCIA'
  | 'RUGOSIDAD_INSUFICIENTE'
  | 'DEFORMACION_GEOMETRICA'
  | 'DANO_SUPERFICIAL_GOLPE'
  | 'ROSCA_DEFECTUOSA'
  | 'REBABAS_CONTAMINACION'
  | 'POROSIDAD_MATERIAL'
  | 'OTRO';

export type NonConformityDisposition = 'PENDING' | 'REWORK' | 'SCRAP';

export interface QualityQueueItem {
  hpId: string;
  hpCode: string;
  workOrderId: string;
  workOrderCode: string;
  plantId: string;
  plantName: string;
  plannedQty: number;
  pendingInspectionType: InspectionType;
  qualityState: HpQualityState;
  activeInspectionId?: string | null;
  productionCompletedAt?: string | null;
}

export interface HpQualitySummary {
  hpId: string;
  hpCode: string;
  plannedQty: number;
  qualityState: HpQualityState;
  totalReleasedQty: number;
  totalScrapQty: number;
  pendingInspectionQty: number;
  activeInspectionId?: string | null;
  inspectionsCount: number;
  pendingNonConformityQty: number;
  pendingDispositionQty: number;
  activeReworkCycleId?: string | null;
  activeReworkOperationStatus?: string | null;
  reworkCyclesCount: number;
}

export interface QualityMeasurementDetail {
  id: string;
  inspectionId: string;
  measurementType: MeasurementType;
  characteristic: string;
  nominalValue?: number | null;
  toleranceMin?: number | null;
  toleranceMax?: number | null;
  measuredValue?: number | null;
  observedValue?: string | null;
  conforming: boolean;
  notes?: string | null;
  createdAt: string;
}

export interface ReworkCycleDetail {
  id: string;
  nonConformityId: string;
  hpId: string;
  reworkQty: number;
  cycleNumber: number;
  createdByUserId: string;
  createdByUsername: string;
  createdAt: string;
}

export interface ScrapRecordDetail {
  id: string;
  nonConformityId: string;
  hpId: string;
  scrapQty: number;
  reasonCode: string;
  notes?: string | null;
  scrappedByUserId: string;
  scrappedByUsername: string;
  createdAt: string;
}

export interface NonConformityDetail {
  id: string;
  inspectionId: string;
  hpId: string;
  affectedQty: number;
  defectCode: DefectCode;
  description: string;
  disposition: NonConformityDisposition;
  disposedAt?: string | null;
  disposedByUserId?: string | null;
  disposedByUsername?: string | null;
  createdByUserId: string;
  createdByUsername: string;
  createdAt: string;
  updatedAt: string;
  reworkCycle?: ReworkCycleDetail | null;
  scrapRecord?: ScrapRecordDetail | null;
}

export interface QualityReleaseDetail {
  id: string;
  inspectionId: string;
  hpId: string;
  releasedQty: number;
  releasedByUserId: string;
  releasedByUsername: string;
  releasedAt: string;
  notes?: string | null;
  createdAt: string;
}

export interface QualityInspectionDetail {
  id: string;
  hpId: string;
  hpCode: string;
  lastExecutionId: string;
  reworkCycleId?: string | null;
  inspectionType: InspectionType;
  status: InspectionStatus;
  result?: InspectionResult | null;
  inspectedQty?: number | null;
  conformingQty?: number | null;
  nonconformingQty?: number | null;
  inspectorUserId: string;
  inspectorUsername: string;
  startedAt: string;
  completedAt?: string | null;
  observations?: string | null;
  measurements: QualityMeasurementDetail[];
  release?: QualityReleaseDetail | null;
  nonConformities: NonConformityDetail[];
}

export interface QualityInspectionHistoryItem {
  id: string;
  hpId: string;
  hpCode: string;
  inspectionType: InspectionType;
  status: InspectionStatus;
  result?: InspectionResult | null;
  inspectedQty?: number | null;
  conformingQty?: number | null;
  nonconformingQty?: number | null;
  reworkCycleId?: string | null;
  lastExecutionId: string;
  inspectorUserId: string;
  inspectorUsername: string;
  startedAt: string;
  completedAt?: string | null;
  observations?: string | null;
  released: boolean;
}

// Request DTOs
export interface StartInspectionRequest {
  hpId: string;
}

export interface MeasurementRequest {
  measurementType: MeasurementType;
  characteristic: string;
  nominalValue?: number | null;
  toleranceMin?: number | null;
  toleranceMax?: number | null;
  measuredValue?: number | null;
  observedValue?: string | null;
  conforming: boolean;
  notes?: string | null;
}

export interface CompleteInspectionRequest {
  inspectedQty: number;
  conformingQty: number;
  nonconformingQty: number;
  observations?: string | null;
  measurements?: MeasurementRequest[];
}

export interface ReleaseInspectionRequest {
  notes?: string | null;
}

export interface CreateNonConformityRequest {
  affectedQty: number;
  defectCode: DefectCode;
  description: string;
}

export interface ReworkDispositionRequest {
  disposition: 'REWORK';
  reworkDescription: string;
  estimatedMinutes?: number | null;
}

export interface ScrapDispositionRequest {
  disposition: 'SCRAP';
  scrapReasonCode: string;
  notes?: string | null;
}

export type DispositionRequest =
  ReworkDispositionRequest | ScrapDispositionRequest;
