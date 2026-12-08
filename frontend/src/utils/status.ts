/**
 * Meca-PRO MES V2 — Humanized Spanish Status Label Mapper
 * Maps internal domain enum values to user-facing Spanish strings.
 * Preserves all underlying internal domain values in contracts and APIs.
 */
export const formatStatusLabel = (status: string): string => {
  if (!status) return '';
  const s = status.toUpperCase();
  switch (s) {
    case 'IN_PRODUCTION':
    case 'IN_PROGRESS':
    case 'EN_PRODUCCION':
      return 'EN PRODUCCIÓN';
    case 'SCHEDULED':
      return 'PROGRAMADA';
    case 'PENDING':
      return 'PENDIENTE';
    case 'COMPLETED':
    case 'PRODUCTION_COMPLETED':
      return 'COMPLETADA';
    case 'READY':
      return 'LISTA';
    case 'CONFIRMED':
      return 'CONFIRMADA';
    case 'PLANNED':
      return 'PLANIFICADO';
    case 'CANCELLED':
      return 'CANCELADA';
    case 'DRAFT':
      return 'BORRADOR';
    case 'RESCHEDULED':
      return 'REPROGRAMADA';
    case 'STARTED':
      return 'INICIADA';
    case 'PROVISIONED':
      return 'APROVISIONADO';
    case 'UNPROVISIONED':
      return 'SIN APROVISIONAR';
    case 'REVOKED':
      return 'REVOCADO';
    case 'OPERATIVA':
      return 'OPERATIVA';
    case 'ACTIVA':
      return 'ACTIVA';
    case 'ACTIVO':
      return 'ACTIVO';
    case 'DISPONIBLE':
      return 'DISPONIBLE';
    case 'DETENIDA':
    case 'PARADA':
      return 'DETENIDA';
    case 'MANTENIMIENTO':
      return 'MANTENIMIENTO';
    case 'ERROR':
      return 'ERROR';
    case 'FUERA_DE_SERVICIO':
      return 'FUERA DE SERVICIO';
    case 'BLOQUEADO':
      return 'BLOQUEADO';
    case 'INACTIVA':
      return 'INACTIVA';
    case 'INACTIVO':
      return 'INACTIVO';
    case 'CONFIGURADO':
      return 'CONFIGURADO';
    case 'REPORTED':
      return 'REPORTADO';
    case 'UNDER_INVESTIGATION':
      return 'EN INVESTIGACIÓN';
    case 'ACTIONS_PENDING':
      return 'ACCIONES PENDIENTES';
    case 'CLOSED':
      return 'CERRADO';
    case 'DISMISSED':
      return 'DESESTIMADO';
    case 'VERIFIED':
      return 'VERIFICADA';
    case 'SUPERSEDED':
      return 'REEMPLAZADA';
    case 'ARCHIVED':
      return 'ARCHIVADA';
    case 'DELIVERED':
      return 'ENTREGADO';
    case 'EXPIRED':
      return 'VENCIDO';
    case 'RETURNED':
      return 'DEVUELTO';
    case 'REPLACED':
      return 'REEMPLAZADO';
    case 'GENERATED':
      return 'GENERADO';
    case 'DISPOSED':
      return 'DISPUESTO';
    case 'TRIVIAL':
      return 'TRIVIAL';
    case 'TOLERABLE':
      return 'TOLERABLE';
    case 'MODERATE':
      return 'MODERADO';
    case 'IMPORTANT':
      return 'IMPORTANTE';
    case 'INTOLERABLE':
      return 'INTOLERABLE';
    default:
      return status;
  }
};
