import type { SigEventType, SigSeverity, SigRiskLevel } from '../../api/types';

export type SigTab = 'events' | 'actions' | 'iperc' | 'ppe' | 'waste';

export const EVENT_TYPE_LABELS: Record<SigEventType, string> = {
  ACCIDENT: 'Accidente de Trabajo',
  INCIDENT: 'Incidente Peligroso',
  UNSAFE_ACT: 'Acto Subestándar',
  UNSAFE_CONDITION: 'Condición Subestándar',
  SAFETY_OBSERVATION: 'Observación de Seguridad',
};

export const EVENT_SEVERITY_LABELS: Record<SigSeverity, string> = {
  LOW: 'Baja (Leve)',
  MEDIUM: 'Media (Moderada)',
  HIGH: 'Alta (Grave)',
  CRITICAL: 'Crítica (Muy Grave / Fatal)',
};

export const RISK_LEVEL_LABELS: Record<SigRiskLevel, string> = {
  LOW: 'Bajo',
  MEDIUM: 'Medio',
  HIGH: 'Alto',
  CRITICAL: 'Crítico',
};

export function getRiskLevelBadgeClass(level: SigRiskLevel): string {
  switch (level) {
    case 'LOW':
      return 'meca-sig-iperc-score-low';
    case 'MEDIUM':
      return 'meca-sig-iperc-score-medium';
    case 'HIGH':
      return 'meca-sig-iperc-score-high';
    case 'CRITICAL':
      return 'meca-sig-iperc-score-critical';
    default:
      return '';
  }
}
