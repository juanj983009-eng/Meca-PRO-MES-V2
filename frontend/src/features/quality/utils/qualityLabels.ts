import type {
  DefectCode,
  HpQualityState,
  InspectionResult,
  InspectionType,
  NonConformityDisposition,
} from '../quality.types';

export const HP_QUALITY_STATE_LABELS: Record<HpQualityState, string> = {
  WAITING_INSPECTION: 'Pendiente de inspección',
  IN_INSPECTION: 'En inspección',
  CONFORMING_PENDING_RELEASE: 'Conforme · pendiente de liberar',
  NON_CONFORMING_PENDING_DISPOSITION: 'NC pendiente de disposición',
  IN_REWORK: 'En reproceso',
  WAITING_REINSPECTION: 'Pendiente de reinspección',
  RELEASED: 'Liberado',
  PARTIALLY_RELEASED: 'Liberación parcial',
  SCRAPPED: 'Desechado',
  CLOSED_WITH_SCRAP: 'Cerrado con scrap',
};

export const INSPECTION_RESULT_LABELS: Record<InspectionResult, string> = {
  CONFORMING: 'Conforme',
  PARTIALLY_CONFORMING: 'Parcialmente conforme',
  NON_CONFORMING: 'No conforme',
};

export const INSPECTION_TYPE_LABELS: Record<InspectionType, string> = {
  FINAL: 'Inspección Final',
  REWORK_REINSPECTION: 'Reinspección de Reproceso',
};

export const DEFECT_CODE_LABELS: Record<DefectCode, string> = {
  DIMENSION_FUERA_TOLERANCIA: 'Dimensión fuera de tolerancia',
  RUGOSIDAD_INSUFICIENTE: 'Rugosidad insuficiente',
  DEFORMACION_GEOMETRICA: 'Deformación geométrica',
  DANO_SUPERFICIAL_GOLPE: 'Daño superficial / golpe',
  ROSCA_DEFECTUOSA: 'Rosca defectuosa',
  REBABAS_CONTAMINACION: 'Rebabas / contaminación',
  POROSIDAD_MATERIAL: 'Porosidad del material',
  OTRO: 'Otro',
};

export const DISPOSITION_LABELS: Record<NonConformityDisposition, string> = {
  PENDING: 'Pendiente',
  REWORK: 'Reproceso',
  SCRAP: 'Scrap',
};

export function formatQualityState(state: HpQualityState | string): string {
  if (state in HP_QUALITY_STATE_LABELS) {
    return HP_QUALITY_STATE_LABELS[state as HpQualityState];
  }
  return state;
}

export function formatInspectionResult(
  result?: InspectionResult | string | null,
): string {
  if (!result) return '—';
  if (result in INSPECTION_RESULT_LABELS) {
    return INSPECTION_RESULT_LABELS[result as InspectionResult];
  }
  return result;
}

export function formatInspectionType(type: InspectionType | string): string {
  if (type in INSPECTION_TYPE_LABELS) {
    return INSPECTION_TYPE_LABELS[type as InspectionType];
  }
  return type;
}

export function formatDefectCode(code: DefectCode | string): string {
  if (code in DEFECT_CODE_LABELS) {
    return DEFECT_CODE_LABELS[code as DefectCode];
  }
  return code;
}

export function formatDisposition(
  disposition: NonConformityDisposition | string,
): string {
  if (disposition in DISPOSITION_LABELS) {
    return DISPOSITION_LABELS[disposition as NonConformityDisposition];
  }
  return disposition;
}
