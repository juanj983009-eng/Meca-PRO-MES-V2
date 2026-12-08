import React from 'react';
import { ArrowUpRight } from 'lucide-react';
import type { ReadyOperationDto } from '../../../api/types';
import { PriorityBadge } from '../../../components/common/PriorityBadge';
import { EmptyState } from '../../../components/common/EmptyState';
import { LoadingState } from '../../../components/common/LoadingState';
import { ErrorState } from '../../../components/common/ErrorState';
import { Button } from '../../../components/common/Button';

export interface ReadyBacklogPanelProps {
  operations: ReadyOperationDto[];
  loading: boolean;
  error: string | null;
  canCreate: boolean;
  onSchedule: (operation: ReadyOperationDto) => void;
  onViewHistory: (operationId: string, operationCode: string) => void;
  onRetry?: () => void;
}

export const ReadyBacklogPanel: React.FC<ReadyBacklogPanelProps> = ({
  operations,
  loading,
  error,
  canCreate,
  onSchedule,
  onViewHistory,
  onRetry,
}) => {
  return (
    <section
      data-testid="ready-backlog-panel"
      className="meca-planning-panel meca-planning-panel--backlog"
    >
      <div className="meca-planning-panel-header">
        <div className="meca-planning-panel-title-wrap">
          <h2 data-testid="backlog-title" className="meca-planning-panel-title">
            Backlog READY
          </h2>
          <span
            data-testid="backlog-count"
            className="meca-planning-count-badge"
          >
            {operations.length}
          </span>
        </div>
        <span className="meca-planning-panel-meta">
          Orden canónico por prioridad
        </span>
      </div>

      {loading && <LoadingState message="Cargando operaciones listas..." />}

      {error && !loading && (
        <ErrorState
          title="Error en Backlog"
          message={error}
          onRetry={onRetry}
        />
      )}

      {!loading && !error && operations.length === 0 && (
        <EmptyState
          title="Backlog sin operaciones"
          message="No hay operaciones listas para programar en esta planta."
        />
      )}

      {!loading && !error && operations.length > 0 && (
        <div data-testid="backlog-list" className="meca-planning-list">
          {operations.map((op) => (
            <div
              key={op.operationId}
              data-testid={`ready-op-card-${op.operationCode}`}
              className="meca-planning-row meca-backlog-row"
            >
              {/* Line 1: Code + Priority (left) & Actions (right) */}
              <div className="meca-planning-row-top">
                <div className="meca-planning-card-ident">
                  <span
                    data-testid={`ready-op-code-${op.operationCode}`}
                    className="meca-planning-op-code"
                  >
                    {op.operationCode}
                  </span>
                  <PriorityBadge priority={op.hpPriority} />
                </div>

                <div className="meca-planning-card-actions meca-backlog-actions">
                  {canCreate && (
                    <Button
                      type="button"
                      variant="secondary"
                      size="sm"
                      className="meca-backlog-schedule-btn"
                      data-testid={`schedule-btn-${op.operationCode}`}
                      onClick={() => onSchedule(op)}
                    >
                      <span>Programar</span>
                      <ArrowUpRight
                        size={13}
                        strokeWidth={2}
                        aria-hidden="true"
                      />
                    </Button>
                  )}
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="meca-queue-action-btn"
                    data-testid={`history-btn-${op.operationCode}`}
                    onClick={() =>
                      onViewHistory(op.operationId, op.operationCode)
                    }
                    title="Ver historial de programación"
                  >
                    Historial
                  </Button>
                </div>
              </div>

              {/* Line 2: Operation Type & Description */}
              <div className="meca-backlog-sub">
                <span className="meca-backlog-op-type">{op.operationType}</span>
                {op.description && (
                  <>
                    <span className="meca-backlog-sub-sep" aria-hidden="true">
                      —
                    </span>
                    <span className="meca-planning-card-desc">
                      {op.description}
                    </span>
                  </>
                )}
              </div>

              {/* Line 3: Secondary Metadata (OT, HP, Duration, Required Date) */}
              <div className="meca-planning-row-meta">
                <span className="meca-planning-meta-item">
                  <span className="meca-planning-meta-label">OT</span>{' '}
                  <span className="meca-planning-meta-val">
                    {op.workOrderCode}
                  </span>
                </span>
                <span className="meca-planning-meta-item">
                  <span className="meca-planning-meta-label">HP</span>{' '}
                  <span className="meca-planning-meta-val">{op.hpCode}</span>
                </span>
                {op.estimatedDurationMinutes !== null &&
                  op.estimatedDurationMinutes !== undefined && (
                    <span className="meca-planning-meta-item">
                      <span className="meca-planning-meta-label">Duración</span>{' '}
                      <span
                        data-testid={`ready-op-duration-${op.operationCode}`}
                        className="meca-planning-meta-val"
                      >
                        {op.estimatedDurationMinutes} min
                      </span>
                    </span>
                  )}
                {op.requiredDate && (
                  <span className="meca-planning-meta-item">
                    <span className="meca-planning-meta-label">Req.</span>{' '}
                    <span className="meca-planning-meta-val">
                      {op.requiredDate}
                    </span>
                  </span>
                )}
              </div>

              {/* Line 4: Required Capabilities */}
              {op.requiredCapabilities &&
                op.requiredCapabilities.length > 0 && (
                  <div
                    data-testid={`ready-op-capabilities-${op.operationCode}`}
                    className="meca-planning-capabilities"
                  >
                    <span className="meca-planning-cap-label">Requisitos:</span>
                    {op.requiredCapabilities.map((cap) => (
                      <span key={cap.id} className="meca-capability-chip">
                        {cap.code}
                      </span>
                    ))}
                  </div>
                )}
            </div>
          ))}
        </div>
      )}
    </section>
  );
};
