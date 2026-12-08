import React from 'react';
import type { ExecutionQueueItemResponse } from '../execution.types';
import {
  AlertOctagon,
  ArrowDown,
  ArrowUp,
  Check,
  Minus,
  Play,
} from 'lucide-react';

export interface ExecutionQueueCardProps {
  item: ExecutionQueueItemResponse;
  canStart: boolean;
  hasActiveExecution: boolean;
  onStart: (item: ExecutionQueueItemResponse) => void;
  disabled?: boolean;
  variant?: 'featured' | 'compact';
  detailHeading?: string;
  isSelected?: boolean;
  onSelect?: () => void;
}

function getPriorityMeta(priority: ExecutionQueueItemResponse['hpPriority']) {
  switch (priority) {
    case 'CRITICAL':
      return {
        tone: 'critical',
        Icon: AlertOctagon,
      };
    case 'HIGH':
      return {
        tone: 'high',
        Icon: ArrowUp,
      };
    case 'LOW':
      return {
        tone: 'low',
        Icon: ArrowDown,
      };
    default:
      return {
        tone: 'normal',
        Icon: Minus,
      };
  }
}

export const ExecutionQueueCard: React.FC<ExecutionQueueCardProps> = ({
  item,
  canStart,
  hasActiveExecution,
  onStart,
  disabled = false,
  variant = 'compact',
  detailHeading = 'Siguiente operación',
  isSelected = false,
  onSelect,
}) => {
  const todayStr = new Date().toISOString().split('T')[0];
  const isOverdue = item.scheduledDate < todayStr;
  const isToday = item.scheduledDate === todayStr;
  const { tone, Icon: PriorityIcon } = getPriorityMeta(item.hpPriority);
  const isFeatured = variant === 'featured';

  if (isFeatured) {
    return (
      <article
        data-testid={`queue-card-${item.scheduleId}`}
        className="meca-next-panel"
      >
        <div className="meca-next-op-top">
          <div className="meca-next-op-heading">
            <div className="meca-next-op-eyebrow-row">
              <span
                data-testid="detail-panel-heading"
                className="meca-next-op-eyebrow"
              >
                {detailHeading.toUpperCase()}
              </span>
              <span
                data-testid={`queue-pos-${item.scheduleId}`}
                className="meca-next-pos-pill"
              >
                #{item.queuePosition}
              </span>
            </div>
            <h3
              data-testid={`queue-op-${item.scheduleId}`}
              className="meca-next-op-title"
            >
              <span className="meca-queue-op-code meca-code-nowrap">
                {item.operationCode}
              </span>
              {item.operationType && (
                <span className="meca-next-op-type">
                  {' '}
                  ({item.operationType})
                </span>
              )}
            </h3>
          </div>

          <div className="meca-queue-card-badges">
            <span
              data-testid={`queue-priority-${item.scheduleId}`}
              className={`meca-prio-badge meca-prio-badge--${tone}`}
            >
              <PriorityIcon size={12} strokeWidth={2.2} aria-hidden="true" />
              <span>{item.hpPriority}</span>
            </span>
            {isOverdue && (
              <span
                data-testid={`queue-overdue-${item.scheduleId}`}
                className="meca-date-badge meca-date-badge--overdue"
              >
                ATRASADA
              </span>
            )}
            {isToday && (
              <span
                data-testid={`queue-today-${item.scheduleId}`}
                className="meca-date-badge meca-date-badge--today"
              >
                HOY
              </span>
            )}
          </div>
        </div>

        <div className="meca-next-specs">
          <div className="meca-next-spec-cell">
            <span className="meca-next-k">Orden de trabajo</span>
            <strong
              data-testid={`queue-wo-${item.scheduleId}`}
              className="meca-next-v meca-code-nowrap"
            >
              {item.workOrderCode}
            </strong>
          </div>

          <div className="meca-next-spec-cell">
            <span className="meca-next-k">Hoja de proceso</span>
            <strong
              data-testid={`queue-hp-${item.scheduleId}`}
              className="meca-next-v meca-code-nowrap"
            >
              {item.hpCode}
            </strong>
          </div>

          <div className="meca-next-spec-cell meca-next-spec-cell--accent">
            <span className="meca-next-k">Cantidad</span>
            <strong
              data-testid={`queue-planned-${item.scheduleId}`}
              className="meca-next-v meca-next-v--lg meca-code-nowrap"
            >
              {item.plannedQty} {item.unitOfMeasure}
            </strong>
          </div>

          <div className="meca-next-spec-cell">
            <span className="meca-next-k">Fecha programada</span>
            <strong className="meca-next-v meca-code-nowrap">
              {item.scheduledDate}
            </strong>
          </div>

          <div className="meca-next-spec-cell">
            <span className="meca-next-k">Turno</span>
            <strong className="meca-next-v">{item.shiftName}</strong>
          </div>

          <div className="meca-next-spec-cell">
            <span className="meca-next-k">Duración estimada</span>
            <strong className="meca-next-v meca-code-nowrap">
              {item.estimatedDurationMinutes || '—'} min
            </strong>
          </div>
        </div>

        {canStart && (
          <div className="meca-next-op-footer">
            <span className="meca-next-footer-note">
              Programada para {item.shiftName} · {item.scheduledDate}
            </span>
            <button
              type="button"
              onClick={() => onStart(item)}
              disabled={disabled || hasActiveExecution}
              data-testid={`start-btn-${item.scheduleId}`}
              className="meca-start-hero-btn"
            >
              <Play size={16} strokeWidth={2.2} aria-hidden="true" />
              <span>Iniciar Operación</span>
            </button>
          </div>
        )}

        {canStart && hasActiveExecution && (
          <p
            data-testid={`start-disabled-reason-${item.scheduleId}`}
            className="meca-queue-disabled-hint"
          >
            Finaliza la operación en curso antes de iniciar otra.
          </p>
        )}
      </article>
    );
  }

  return (
    <button
      type="button"
      role="option"
      aria-selected={isSelected}
      data-testid={`queue-select-${item.scheduleId}`}
      onClick={onSelect}
      className={`meca-queue-row meca-queue-select-btn${isSelected ? ' is-selected' : ''}`}
    >
      <span className="meca-queue-pos">#{item.queuePosition}</span>

      <div className="meca-queue-row-main">
        <div className="meca-queue-row-top">
          <div className="meca-queue-op">
            <span className="meca-queue-op-code meca-code-nowrap">
              {item.operationCode}
            </span>
            {item.operationType && (
              <span className="meca-queue-op-type">
                {' '}
                ({item.operationType})
              </span>
            )}
          </div>

          <div className="meca-queue-card-badges">
            <span
              className={`meca-prio-badge meca-prio-badge--dark meca-prio-badge--${tone}`}
            >
              <PriorityIcon size={11} strokeWidth={2.2} aria-hidden="true" />
              <span>{item.hpPriority}</span>
            </span>
            {isOverdue && (
              <span className="meca-date-badge meca-date-badge--overdue-dark">
                ATRASADA
              </span>
            )}
            {isToday && (
              <span className="meca-date-badge meca-date-badge--today-dark">
                HOY
              </span>
            )}
          </div>
        </div>

        <div className="meca-queue-row-meta-grid">
          <div className="meca-queue-row-ids">
            <span className="meca-queue-row-code meca-code-nowrap">
              {item.workOrderCode}
            </span>
            <span className="meca-queue-row-code meca-code-nowrap">
              {item.hpCode}
            </span>
          </div>
          <div className="meca-queue-row-details">
            <span className="meca-code-nowrap">
              {item.plannedQty} {item.unitOfMeasure}
            </span>
            <span>{item.shiftName}</span>
            <span className="meca-code-nowrap">
              {item.estimatedDurationMinutes || '—'} min
            </span>
          </div>
        </div>
      </div>

      <span className="meca-queue-row-state" aria-hidden="true">
        {isSelected && (
          <span className="meca-queue-selected-mark">
            <Check size={14} strokeWidth={2.4} />
          </span>
        )}
      </span>
    </button>
  );
};
