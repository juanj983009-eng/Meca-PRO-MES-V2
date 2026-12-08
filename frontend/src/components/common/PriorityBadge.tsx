import React from 'react';
import type { HpPriority } from '../../api/types';

export interface PriorityBadgeProps {
  priority: HpPriority;
}

export const PriorityBadge: React.FC<PriorityBadgeProps> = ({ priority }) => {
  const p = (priority || 'NORMAL').toUpperCase() as HpPriority;

  let label = 'Normal';
  let symbol = '■';
  let bg = 'var(--color-surface-muted)';
  let color = 'var(--color-text-secondary)';
  let border = 'var(--color-border-default)';
  let fontWeight = 600;

  if (p === 'URGENT') {
    label = 'URGENTE';
    symbol = '▲▲';
    bg = 'rgba(200, 60, 60, 0.12)';
    color = 'var(--color-danger)';
    border = 'rgba(200, 60, 60, 0.35)';
    fontWeight = 700;
  } else if (p === 'HIGH') {
    label = 'ALTA';
    symbol = '▲';
    bg = 'rgba(215, 139, 33, 0.12)';
    color = 'var(--color-warning)';
    border = 'rgba(215, 139, 33, 0.35)';
    fontWeight = 700;
  } else if (p === 'LOW') {
    label = 'BAJA';
    symbol = '▼';
    bg = 'var(--color-surface-muted)';
    color = 'var(--color-text-secondary)';
    border = 'var(--color-border-default)';
    fontWeight = 500;
  }

  return (
    <span
      data-testid="priority-badge"
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: '0.25rem',
        padding: '0.125rem 0.5rem',
        fontSize: '0.75rem',
        fontWeight,
        fontFamily: 'var(--font-sans)',
        borderRadius: 'var(--radius-button)',
        backgroundColor: bg,
        color: color,
        border: `1px solid ${border}`,
        letterSpacing: '0.025em',
      }}
    >
      <span aria-hidden="true" style={{ fontSize: '0.65rem' }}>
        {symbol}
      </span>
      <span>{label}</span>
    </span>
  );
};
