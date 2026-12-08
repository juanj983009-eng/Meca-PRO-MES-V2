import React from 'react';
import { ArrowDown, Clock } from 'lucide-react';
import type { OperationResponse } from '../../api/types';
import { StatusBadge } from '../common/StatusBadge';
import { Button } from '../common/Button';

export interface RouteTimelineProps {
  operations: OperationResponse[];
  isDraftOrder: boolean;
  canEditOperation: boolean;
  canCancelOperation: boolean;
  onEditOperation?: (operation: OperationResponse) => void;
  onCancelOperation?: (operation: OperationResponse) => void;
}

export const RouteTimeline: React.FC<RouteTimelineProps> = ({
  operations,
  isDraftOrder,
  canEditOperation,
  canCancelOperation,
  onEditOperation,
  onCancelOperation,
}) => {
  // Deterministically sort operations by sequenceNo ASC
  const sortedOperations = [...operations].sort(
    (a, b) => a.sequenceNo - b.sequenceNo,
  );

  if (sortedOperations.length === 0) {
    return (
      <div data-testid="operations-empty-state" className="meca-route-empty">
        Esta HP todavía no tiene operaciones registradas en su ruta.
      </div>
    );
  }

  return (
    <div data-testid="route-timeline" className="meca-route-timeline">
      {sortedOperations.map((op, index) => {
        const isReady = op.status === 'READY';
        const isPending = op.status === 'PENDING';
        const isLast = index === sortedOperations.length - 1;

        return (
          <React.Fragment key={op.id}>
            <div
              data-testid={`operation-step-${op.code}`}
              className={`meca-route-step ${isReady ? 'meca-route-step--ready' : ''}`}
            >
              {/* Header: position -> operation -> type/duration -> status & actions */}
              <div className="meca-route-step-header">
                <div className="meca-route-step-ident">
                  <span
                    data-testid="op-seq-badge"
                    className={`meca-route-seq-badge ${!isReady ? 'meca-route-seq-badge--pending' : ''}`}
                  >
                    #{op.sequenceNo}
                  </span>

                  <h4
                    data-testid="op-code-title"
                    className="meca-route-op-code"
                  >
                    {op.code}
                  </h4>

                  <span className="meca-route-op-type">{op.operationType}</span>

                  {op.estimatedDurationMinutes != null && (
                    <span className="meca-route-duration">
                      <Clock size={12} aria-hidden="true" />
                      <span>{op.estimatedDurationMinutes} min</span>
                    </span>
                  )}
                  <span className="meca-route-position">
                    Etapa {index + 1} de {sortedOperations.length}
                  </span>
                </div>

                {/* Status and Actions */}
                <div className="meca-route-actions">
                  <div data-testid={`op-status-${op.code}`}>
                    <StatusBadge status={op.status} />
                  </div>

                  {isDraftOrder && (
                    <div style={{ display: 'flex', gap: '6px' }}>
                      {canEditOperation && onEditOperation && (
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => onEditOperation(op)}
                          data-testid={`edit-op-${op.code}`}
                        >
                          Editar
                        </Button>
                      )}
                      {canCancelOperation && onCancelOperation && (
                        <Button
                          type="button"
                          variant="danger"
                          size="sm"
                          onClick={() => onCancelOperation(op)}
                          data-testid={`cancel-op-${op.code}`}
                        >
                          Cancelar
                        </Button>
                      )}
                    </div>
                  )}
                </div>
              </div>

              {/* Description */}
              {op.description && (
                <p className="meca-route-op-desc">{op.description}</p>
              )}

              {/* Stage state indicator + required capabilities */}
              {(isReady ||
                isPending ||
                (op.requiredCapabilities &&
                  op.requiredCapabilities.length > 0)) && (
                <div className="meca-route-meta-row">
                  {isReady && (
                    <div
                      data-testid="ready-indicator"
                      className="meca-route-indicator meca-route-indicator--ready"
                    >
                      <span
                        aria-hidden="true"
                        style={{
                          width: '6px',
                          height: '6px',
                          borderRadius: '50%',
                          backgroundColor: '#5c8412',
                          display: 'inline-block',
                        }}
                      />
                      <span>
                        Etapa activa actual · Lista para inicio de manufactura
                      </span>
                    </div>
                  )}

                  {isPending && (
                    <div
                      data-testid="pending-indicator"
                      className="meca-route-indicator meca-route-indicator--pending"
                    >
                      <span
                        aria-hidden="true"
                        style={{
                          width: '6px',
                          height: '6px',
                          borderRadius: '50%',
                          border: '1px solid #7d96a3',
                          display: 'inline-block',
                        }}
                      />
                      <span>En espera de etapas previas · Pendiente</span>
                    </div>
                  )}

                  {op.requiredCapabilities &&
                    op.requiredCapabilities.length > 0 && (
                      <div
                        data-testid="op-capabilities-list"
                        className="meca-route-caps"
                      >
                        <span className="meca-route-caps-label">
                          Capacidades requeridas:
                        </span>
                        {op.requiredCapabilities.map((cap) => (
                          <span
                            key={cap.id}
                            data-testid={`cap-badge-${cap.code}`}
                            className="meca-route-cap-chip"
                          >
                            {cap.code} — {cap.name}
                          </span>
                        ))}
                      </div>
                    )}
                </div>
              )}
            </div>

            {!isLast && (
              <div className="meca-route-connector" aria-hidden="true">
                <ArrowDown size={14} />
              </div>
            )}
          </React.Fragment>
        );
      })}
    </div>
  );
};
