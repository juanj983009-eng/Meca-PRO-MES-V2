import React from 'react';
import { ArrowDown, ArrowUp } from 'lucide-react';
import type { PlanningQueueItemDto, Workstation } from '../../../api/types';
import { PriorityBadge } from '../../../components/common/PriorityBadge';
import { EmptyState } from '../../../components/common/EmptyState';
import { LoadingState } from '../../../components/common/LoadingState';
import { ErrorState } from '../../../components/common/ErrorState';
import { Button } from '../../../components/common/Button';
import { WorkstationSearchSelect } from './WorkstationSearchSelect';

export interface WorkstationQueuePanelProps {
  workstations: (Workstation & { areaName?: string })[];
  selectedWorkstationId: string;
  onWorkstationChange: (workstationId: string) => void;
  selectedDate?: string;
  selectedShiftLabel?: string;
  queue: PlanningQueueItemDto[];
  loading: boolean;
  error: string | null;
  reordering: boolean;
  canPrioritize: boolean;
  canReschedule: boolean;
  canCancel: boolean;
  onMoveUp: (index: number) => void;
  onMoveDown: (index: number) => void;
  onReschedule: (item: PlanningQueueItemDto) => void;
  onCancelSchedule: (item: PlanningQueueItemDto) => void;
  onViewHistory: (operationId: string, operationCode: string) => void;
  onRetry?: () => void;
}

export const WorkstationQueuePanel: React.FC<WorkstationQueuePanelProps> = ({
  workstations,
  selectedWorkstationId,
  onWorkstationChange,
  selectedDate,
  selectedShiftLabel,
  queue,
  loading,
  error,
  reordering,
  canPrioritize,
  canReschedule,
  canCancel,
  onMoveUp,
  onMoveDown,
  onReschedule,
  onCancelSchedule,
  onViewHistory,
  onRetry,
}) => {
  const currentWorkstation = workstations.find(
    (w) => w.id === selectedWorkstationId,
  );

  return (
    <section
      data-testid="workstation-queue-panel"
      className="meca-planning-panel meca-planning-panel--queue"
    >
      {/* Panel Header & Workstation Selector */}
      <div className="meca-planning-panel-header meca-queue-header">
        <div className="meca-planning-panel-title-wrap">
          <h2 data-testid="queue-title" className="meca-planning-panel-title">
            Cola por Estación
          </h2>
          <span data-testid="queue-count" className="meca-planning-count-badge">
            {queue.length}
          </span>
        </div>

        <div className="meca-queue-select-wrap">
          <span
            id="queue-workstation-label"
            className="meca-planning-filter-label"
          >
            Estación
          </span>
          <WorkstationSearchSelect
            workstations={workstations}
            selectedWorkstationId={selectedWorkstationId}
            onWorkstationChange={onWorkstationChange}
            disabled={loading || workstations.length === 0}
            labelId="queue-workstation-label"
          />
        </div>
      </div>

      {currentWorkstation && (
        <div
          data-testid="queue-workstation-info"
          className="meca-queue-station-info"
        >
          <span className="meca-queue-station-main">
            <span className="meca-queue-station-dot" aria-hidden="true" />
            <span className="meca-queue-station-code">
              {currentWorkstation.code}
            </span>
            <span className="meca-queue-station-sep">—</span>
            <span>{currentWorkstation.name}</span>
            {currentWorkstation.areaName
              ? ` (${currentWorkstation.areaName})`
              : ''}
          </span>
          <span className="meca-queue-station-context">
            {selectedDate && <span>{selectedDate}</span>}
            {selectedDate && selectedShiftLabel && (
              <span aria-hidden="true">·</span>
            )}
            {selectedShiftLabel && <span>{selectedShiftLabel}</span>}
            {reordering && (
              <span
                data-testid="reorder-pending-indicator"
                className="meca-queue-reorder-indicator"
              >
                Guardando orden...
              </span>
            )}
          </span>
        </div>
      )}

      {loading && <LoadingState message="Cargando cola de la estación..." />}

      {error && !loading && (
        <ErrorState title="Error en Cola" message={error} onRetry={onRetry} />
      )}

      {!loading && !error && queue.length === 0 && (
        <EmptyState
          title="Cola vacía"
          message="No hay operaciones programadas para esta estación, fecha y turno."
        />
      )}

      {!loading && !error && queue.length > 0 && (
        <div data-testid="queue-list" className="meca-planning-list">
          {queue.map((item, index) => {
            const showShift =
              !selectedShiftLabel || item.shiftName !== selectedShiftLabel;
            const showDate =
              Boolean(item.scheduledDate) &&
              (!selectedDate || item.scheduledDate !== selectedDate);

            return (
              <div
                key={item.scheduleId}
                data-testid={`queue-item-${item.operationCode}`}
                className="meca-queue-item-row"
              >
                <span
                  data-testid={`queue-pos-badge-${item.operationCode}`}
                  className={`meca-queue-pos-badge${item.queuePosition === 1 ? ' meca-queue-pos-badge--first' : ''}`}
                >
                  #{item.queuePosition}
                </span>

                <div className="meca-queue-item-main">
                  {/* Left: Operation Hierarchy */}
                  <div className="meca-queue-item-body">
                    {/* Line 1: Code + Priority */}
                    <div className="meca-queue-item-ident">
                      <span
                        data-testid={`queue-op-code-${item.operationCode}`}
                        className="meca-planning-op-code"
                      >
                        {item.operationCode}
                      </span>
                      <PriorityBadge priority={item.hpPriority} />
                    </div>

                    {/* Line 2: Type & Duration */}
                    <div className="meca-queue-item-sub">
                      <span>{item.operationType}</span>
                      {item.estimatedDurationMinutes !== null &&
                        item.estimatedDurationMinutes !== undefined && (
                          <>
                            <span aria-hidden="true">·</span>
                            <span>{item.estimatedDurationMinutes} min</span>
                          </>
                        )}
                    </div>

                    {/* Line 3: OT & HP (+ shift/date only when different from context) */}
                    <div className="meca-queue-item-codes">
                      <span>{item.workOrderCode}</span>
                      <span aria-hidden="true">·</span>
                      <span>{item.hpCode}</span>
                      {showShift && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span>{item.shiftName}</span>
                        </>
                      )}
                      {showDate && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span>{item.scheduledDate}</span>
                        </>
                      )}
                    </div>
                  </div>

                  {/* Right: Reorder Controls + Secondary Actions Group */}
                  <div className="meca-queue-item-controls">
                    {canPrioritize && (
                      <div
                        data-testid={`reorder-controls-${item.operationCode}`}
                        className="meca-queue-reorder-controls"
                      >
                        <button
                          type="button"
                          data-testid={`move-up-btn-${item.operationCode}`}
                          aria-label={`Subir ${item.operationCode} en la cola`}
                          disabled={index === 0 || reordering}
                          onClick={() => onMoveUp(index)}
                          className="meca-reorder-btn"
                          title="Subir posición"
                        >
                          <ArrowUp
                            size={14}
                            strokeWidth={2}
                            aria-hidden="true"
                          />
                        </button>
                        <button
                          type="button"
                          data-testid={`move-down-btn-${item.operationCode}`}
                          aria-label={`Bajar ${item.operationCode} en la cola`}
                          disabled={index === queue.length - 1 || reordering}
                          onClick={() => onMoveDown(index)}
                          className="meca-reorder-btn"
                          title="Bajar posición"
                        >
                          <ArrowDown
                            size={14}
                            strokeWidth={2}
                            aria-hidden="true"
                          />
                        </button>
                      </div>
                    )}

                    <div className="meca-queue-item-actions">
                      {canReschedule && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          className="meca-queue-action-btn"
                          data-testid={`reschedule-btn-${item.operationCode}`}
                          onClick={() => onReschedule(item)}
                        >
                          Reprogramar
                        </Button>
                      )}

                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="meca-queue-action-btn"
                        data-testid={`queue-history-btn-${item.operationCode}`}
                        onClick={() =>
                          onViewHistory(item.operationId, item.operationCode)
                        }
                        title="Ver historial de programación"
                      >
                        Historial
                      </Button>

                      {canCancel && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          className="meca-queue-action-btn meca-queue-action-btn--danger"
                          data-testid={`cancel-schedule-btn-${item.operationCode}`}
                          onClick={() => onCancelSchedule(item)}
                        >
                          Cancelar programación
                        </Button>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
};
