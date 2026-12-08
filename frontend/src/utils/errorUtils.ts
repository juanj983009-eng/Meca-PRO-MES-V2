import { ApiError } from '../api/types';

/**
 * Sanitizes and extracts a human-readable, safe error message from an unknown error or ApiError.
 * Never leaks raw SQL statements, stack traces, internal constraint names, or technical Java exceptions.
 */
export function formatApiErrorMessage(
  error: unknown,
  fallbackMessage = 'Ha ocurrido un error inesperado. Por favor, reintente.',
): string {
  if (error instanceof ApiError) {
    const detail = error.detail || error.problem?.detail;
    const code = error.code || error.problem?.code;
    const status = error.status;

    // Check for sensitive technical terms to sanitize
    const isSensitive =
      detail &&
      (/syntax error/i.test(detail) ||
        /duplicate key/i.test(detail) ||
        /foreign key/i.test(detail) ||
        /violates/i.test(detail) ||
        /chk_/i.test(detail) ||
        /uq_/i.test(detail) ||
        /fk_/i.test(detail) ||
        /table/i.test(detail) ||
        /column/i.test(detail) ||
        /org\.postgresql/i.test(detail) ||
        /org\.hibernate/i.test(detail) ||
        /java\./i.test(detail) ||
        /stack trace/i.test(detail));

    if (code === 'CONCURRENT_MUTATION') {
      return 'La planificación cambió mientras trabajabas. Se actualizarán los datos.';
    }

    if (code === 'IMPACT_CHANGED') {
      return 'El impacto del traslado cambió en las programaciones o dispositivos de la estación. Se actualizó la vista previa; revisa y confirma nuevamente.';
    }

    if (code === 'INVALID_PLANNING_DATE') {
      return 'La fecha seleccionada ya no es válida.';
    }

    if (code === 'INVALID_QUEUE_POSITION') {
      return 'La posición elegida no existe en la cola actual.';
    }

    if (code === 'INVALID_QUEUE_ORDER') {
      return 'La cola cambió. Actualízala e inténtalo nuevamente.';
    }

    if (code === 'INCOMPATIBLE_WORKSTATION') {
      return 'La estación seleccionada no cumple los requisitos técnicos de la operación.';
    }

    if (code === 'INVALID_SHIFT') {
      return 'El turno seleccionado no es válido o está inactivo.';
    }

    if (code === 'WORKSTATION_NOT_AVAILABLE') {
      return 'La estación de trabajo no se encuentra disponible.';
    }

    if (code === 'ORGANIZATIONAL_INCONSISTENCY') {
      return 'Inconsistencia organizacional: verifique que la planta, área y estación coincidan.';
    }

    if (code === 'MACHINE_UNDER_MAINTENANCE') {
      return 'La máquina se encuentra bloqueada en mantenimiento.';
    }

    if (code === 'MACHINE_ALREADY_HAS_ACTIVE_FAILURE') {
      return 'La máquina ya tiene un reporte de falla bloqueante activo.';
    }

    if (code === 'ACTIVE_INTERVENTION_ALREADY_EXISTS') {
      return 'Ya existe una intervención técnica en curso para este reporte.';
    }

    if (detail && !isSensitive) {
      return detail;
    }

    if (code === 'ACCESS_DENIED' || status === 403) {
      return 'Acceso denegado: tu cuenta o scope activo no posee autorización para esta operación.';
    }

    if (code === 'RESOURCE_NOT_FOUND' || status === 404) {
      return 'El recurso solicitado no fue encontrado o no está disponible en su scope.';
    }

    if (code === 'ORDER_FROZEN') {
      return 'La orden de trabajo ya se encuentra confirmada o congelada. No se permiten modificaciones estructurales.';
    }

    if (code === 'INVALID_STATE_TRANSITION') {
      return 'La transición de estado solicitada no es válida para el estado actual de la entidad.';
    }

    if (code === 'DATA_INTEGRITY_VIOLATION' || status === 409) {
      return 'Conflicto de integridad: ya existe un elemento con el mismo código o secuencia en este contexto.';
    }

    if (code === 'QUANTITY_EXCEEDED' || status === 422) {
      return detail && !isSensitive
        ? detail
        : 'La cantidad acumulada de las HPs excede la cantidad solicitada en la orden de trabajo.';
    }

    if (code === 'UOM_MISMATCH') {
      return 'La unidad de medida de la HP debe coincidir exactamente con la de la orden de trabajo.';
    }

    if (status === 400 || code === 'VALIDATION_ERROR') {
      return 'Los datos ingresados no cumplen con las validaciones requeridas. Revise los campos.';
    }

    if (status === 500) {
      return 'Error interno del servidor. Por favor, contacte a soporte técnico.';
    }
  }

  if (error instanceof Error && error.message) {
    if (
      /failed to fetch|networkerror|network request failed|load failed|err_connection|fetch failed/i.test(
        error.message,
      )
    ) {
      return 'No se pudo conectar con el servidor. Verifica que el backend esté disponible e inténtalo nuevamente.';
    }
    if (
      !/syntax error/i.test(error.message) &&
      !/violates/i.test(error.message) &&
      !/org\./i.test(error.message)
    ) {
      return error.message;
    }
  }

  return fallbackMessage;
}
