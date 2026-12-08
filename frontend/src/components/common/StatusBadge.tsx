import React from 'react';
import { formatStatusLabel } from '../../utils/status';

export interface StatusBadgeProps {
  status: string;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({ status }) => {
  let bg = 'var(--color-surface-muted)';
  let color = 'var(--color-text-secondary)';
  let border = 'var(--color-border-default)';
  let dotColor = 'var(--color-text-secondary)';

  const s = status ? status.toUpperCase() : '';

  if (
    s === 'OPERATIVA' ||
    s === 'ACTIVA' ||
    s === 'ACTIVO' ||
    s === 'DISPONIBLE' ||
    s === 'PROVISIONED' ||
    s === 'APROVISIONADO' ||
    s === 'COMPLETED' ||
    s === 'COMPLETADA' ||
    s === 'PRODUCTION_COMPLETED' ||
    s === 'CLOSED' ||
    s === 'VERIFIED' ||
    s === 'DISPOSED' ||
    s === 'TRIVIAL'
  ) {
    bg = 'rgba(89, 199, 73, 0.12)';
    color = 'var(--color-text-primary)';
    border = 'rgba(89, 199, 73, 0.4)';
    dotColor = 'var(--color-brand-mantis)';
  } else if (
    s === 'EN_PRODUCCION' ||
    s === 'IN_PROGRESS' ||
    s === 'EN PRODUCCIÓN' ||
    s === 'IN_PRODUCTION' ||
    s === 'DELIVERED' ||
    s === 'TOLERABLE'
  ) {
    bg = 'rgba(22, 125, 120, 0.12)';
    color = 'var(--color-text-primary)';
    border = 'rgba(22, 125, 120, 0.4)';
    dotColor = 'var(--color-active-production)';
  } else if (
    s === 'READY' ||
    s === 'LISTA' ||
    s === 'SCHEDULED' ||
    s === 'PROGRAMADA' ||
    s === 'STARTED' ||
    s === 'INICIADA' ||
    s === 'CONFIRMED' ||
    s === 'CONFIRMADA' ||
    s === 'PLANNED' ||
    s === 'PLANIFICADO' ||
    s === 'REPORTED'
  ) {
    bg = 'rgba(0, 71, 65, 0.1)';
    color = 'var(--color-brand-cyprus)';
    border = 'rgba(0, 71, 65, 0.3)';
    dotColor = 'var(--color-brand-cyprus)';
  } else if (
    s === 'DETENIDA' ||
    s === 'PARADA' ||
    s === 'MANTENIMIENTO' ||
    s === 'MAINTENANCE' ||
    s === 'UNDER_INVESTIGATION' ||
    s === 'ACTIONS_PENDING' ||
    s === 'GENERATED' ||
    s === 'MODERATE'
  ) {
    bg = 'rgba(215, 139, 33, 0.12)';
    color = 'var(--color-warning)';
    border = 'rgba(215, 139, 33, 0.3)';
    dotColor = 'var(--color-warning)';
  } else if (s === 'IMPORTANT' || s === 'GRAVE') {
    bg = 'rgba(220, 95, 20, 0.15)';
    color = '#B84500';
    border = 'rgba(220, 95, 20, 0.35)';
    dotColor = '#B84500';
  } else if (
    s === 'ERROR' ||
    s === 'FUERA_DE_SERVICIO' ||
    s === 'FUERA DE SERVICIO' ||
    s === 'BLOQUEADO' ||
    s === 'INTOLERABLE' ||
    s === 'EXPIRED' ||
    s === 'FATAL' ||
    s === 'CRITICAL'
  ) {
    bg = 'rgba(200, 60, 60, 0.12)';
    color = 'var(--color-danger)';
    border = 'rgba(200, 60, 60, 0.3)';
    dotColor = 'var(--color-danger)';
  } else if (
    s === 'CANCELLED' ||
    s === 'CANCELADA' ||
    s === 'RESCHEDULED' ||
    s === 'REPROGRAMADA' ||
    s === 'REVOKED' ||
    s === 'REVOCADO' ||
    s === 'UNPROVISIONED' ||
    s === 'SIN APROVISIONAR' ||
    s === 'INACTIVA' ||
    s === 'INACTIVO' ||
    s === 'DISMISSED' ||
    s === 'SUPERSEDED' ||
    s === 'ARCHIVED' ||
    s === 'RETURNED' ||
    s === 'REPLACED'
  ) {
    bg = 'rgba(122, 133, 130, 0.15)';
    color = 'var(--color-cancelled)';
    border = 'rgba(122, 133, 130, 0.3)';
    dotColor = 'var(--color-cancelled)';
  } else if (
    s === 'PENDING' ||
    s === 'PENDIENTE' ||
    s === 'DRAFT' ||
    s === 'BORRADOR'
  ) {
    bg = 'var(--color-surface-muted)';
    color = 'var(--color-text-secondary)';
    border = 'var(--color-border-default)';
    dotColor = 'var(--color-text-secondary)';
  }

  const label = formatStatusLabel(status);

  return (
    <span
      data-testid="status-badge"
      data-raw-status={status}
      className="meca-status-badge"
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: '0.375rem',
        padding: '0.125rem 0.5rem',
        fontSize: '0.75rem',
        fontWeight: 'var(--font-weight-semibold)',
        fontFamily: 'var(--font-sans)',
        borderRadius: 'var(--radius-chip)',
        backgroundColor: bg,
        color: color,
        border: `1px solid ${border}`,
        textTransform: 'uppercase',
        letterSpacing: '0.02em',
      }}
    >
      <span
        style={{
          width: '6px',
          height: '6px',
          borderRadius: '50%',
          backgroundColor: dotColor,
          flexShrink: 0,
        }}
        aria-hidden="true"
      />
      {label}
    </span>
  );
};
