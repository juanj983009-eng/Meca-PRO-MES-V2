import type {
  FailureCategory,
  FailureReportStatus,
  FailureSeverity,
  InterventionResult,
} from '../../api/types';

export type MaintenanceTab = 'queue' | 'interventions' | 'history';

export const FAILURE_CATEGORY_LABELS: Record<FailureCategory, string> = {
  MECANICA: 'Mecánica',
  ELECTRICA: 'Eléctrica',
  HIDRAULICA: 'Hidráulica',
  NEUMATICA: 'Neumática',
  CONTROL: 'Control / CNC',
  LUBRICACION: 'Lubricación',
  REFRIGERACION: 'Refrigeración',
  SEGURIDAD: 'Seguridad',
  DESCONOCIDA: 'Desconocida',
  OTRA: 'Otra',
};

export const FAILURE_SEVERITY_LABELS: Record<FailureSeverity, string> = {
  LOW: 'Baja',
  MEDIUM: 'Media',
  HIGH: 'Alta',
  CRITICAL: 'Crítica',
};

export const FAILURE_STATUS_LABELS: Record<FailureReportStatus, string> = {
  REPORTED: 'Reportada',
  ACKNOWLEDGED: 'Recibida',
  ASSIGNED: 'Asignada',
  IN_PROGRESS: 'En intervención',
  RESOLVED: 'Resuelta',
  CLOSED: 'Cerrada',
  CANCELLED: 'Cancelada',
};

export const INTERVENTION_RESULT_LABELS: Record<InterventionResult, string> = {
  IN_PROGRESS: 'En curso',
  SUCCESSFUL: 'Exitosa',
  INCOMPLETE: 'Incompleta',
  UNRESOLVED: 'No resuelta',
};

export function formatMaintenanceDateTime(
  iso: string | null | undefined,
): string {
  if (!iso) return '—';
  try {
    return new Date(iso).toLocaleString('es-PE', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return iso;
  }
}

export function formatElapsedSince(iso: string | null | undefined): string {
  if (!iso) return '—';
  const start = new Date(iso).getTime();
  if (Number.isNaN(start)) return '—';
  const diffMin = Math.max(0, Math.floor((Date.now() - start) / 60000));
  const hours = Math.floor(diffMin / 60);
  const mins = diffMin % 60;
  if (hours > 0) {
    return `${hours}h ${mins}m`;
  }
  return `${mins}m`;
}
