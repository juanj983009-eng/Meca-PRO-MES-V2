import React from 'react';
import type { HpQualityState } from '../quality.types';
import { formatQualityState } from '../utils/qualityLabels';

export interface QualityStateBadgeProps {
  state: HpQualityState | string;
  className?: string;
}

export const QualityStateBadge: React.FC<QualityStateBadgeProps> = ({
  state,
  className = '',
}) => {
  let bg = '#edf5fa';
  let color = '#465d68';
  let border = '#d2e2ec';
  let dotColor = '#647983';

  switch (state) {
    case 'RELEASED':
      bg = '#e2f3ef';
      color = '#0e6059';
      border = '#b8ded6';
      dotColor = '#0e6059';
      break;
    case 'PARTIALLY_RELEASED':
      bg = '#e4f0f7';
      color = '#165a72';
      border = '#bed7e6';
      dotColor = '#165a72';
      break;
    case 'CONFORMING_PENDING_RELEASE':
      bg = '#e8f5ee';
      color = '#146342';
      border = '#bee0cd';
      dotColor = '#146342';
      break;
    case 'IN_INSPECTION':
      bg = '#dceaf3';
      color = '#182226';
      border = '#b7cfde';
      dotColor = '#253135';
      break;
    case 'WAITING_INSPECTION':
    case 'WAITING_REINSPECTION':
      bg = '#fff3dc';
      color = '#9a5b08';
      border = '#ecd09c';
      dotColor = '#c4760c';
      break;
    case 'IN_REWORK':
      bg = '#fff3dc';
      color = '#9a5b08';
      border = '#ecd09c';
      dotColor = '#c4760c';
      break;
    case 'NON_CONFORMING_PENDING_DISPOSITION':
    case 'SCRAPPED':
      bg = '#fef3f2';
      color = '#b42318';
      border = '#f3c4bf';
      dotColor = '#b42318';
      break;
    case 'CLOSED_WITH_SCRAP':
      bg = '#edf2f5';
      color = '#4b5b63';
      border = '#cbd6dc';
      dotColor = '#64757d';
      break;
  }

  const label = formatQualityState(state);

  return (
    <span
      data-testid="quality-state-badge"
      data-raw-state={state}
      className={`meca-status-badge ${className}`.trim()}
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
        letterSpacing: '0.01em',
        whiteSpace: 'nowrap',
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
