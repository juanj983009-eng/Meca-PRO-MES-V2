import React, { useMemo, useState } from 'react';
import type { ExecutionQueueItemResponse } from '../execution.types';
import { ExecutionQueueCard } from './ExecutionQueueCard';
import { Inbox } from 'lucide-react';

export interface ExecutionQueuePanelProps {
  items: ExecutionQueueItemResponse[];
  canStart: boolean;
  hasActiveExecution: boolean;
  onStart: (item: ExecutionQueueItemResponse) => void;
  disabled?: boolean;
}

export const ExecutionQueuePanel: React.FC<ExecutionQueuePanelProps> = ({
  items,
  canStart,
  hasActiveExecution,
  onStart,
  disabled = false,
}) => {
  const [selectedScheduleId, setSelectedScheduleId] = useState<string | null>(
    null,
  );

  const firstItem = items[0] ?? null;

  const selectedItem = useMemo(() => {
    if (items.length === 0) return null;
    if (selectedScheduleId) {
      const found = items.find((i) => i.scheduleId === selectedScheduleId);
      if (found) return found;
    }
    return items[0];
  }, [items, selectedScheduleId]);

  const isFirstSelected =
    Boolean(selectedItem && firstItem) &&
    selectedItem?.scheduleId === firstItem?.scheduleId;

  const showQueueRail = items.length > 1;

  return (
    <section
      data-testid="execution-queue-panel"
      aria-label="Cola de operaciones programadas"
      className="meca-queue-section"
    >
      <div className="meca-queue-header">
        <div className="meca-queue-title-wrap">
          <h2 className="meca-queue-title">Cola de Trabajo Programada</h2>
          <span
            data-testid="queue-count-badge"
            className="meca-queue-count-badge"
          >
            {items.length}
          </span>
        </div>
      </div>

      {items.length === 0 || !selectedItem ? (
        <div data-testid="queue-empty-state" className="meca-queue-empty">
          <div className="meca-queue-empty-icon-wrap" aria-hidden="true">
            <Inbox size={20} strokeWidth={1.7} />
          </div>
          <div className="meca-queue-empty-title">
            No hay operaciones programadas disponibles para este puesto.
          </div>
          <p className="meca-queue-empty-subtitle">
            Las nuevas órdenes programadas por supervisión aparecerán aquí
            automáticamente.
          </p>
        </div>
      ) : (
        <div
          data-testid="queue-items-grid"
          className={`meca-queue-layout ${
            !showQueueRail ? 'meca-queue-layout--single' : ''
          }`}
        >
          <div className="meca-queue-primary-slot">
            <ExecutionQueueCard
              key={selectedItem.scheduleId}
              item={selectedItem}
              canStart={canStart}
              hasActiveExecution={hasActiveExecution}
              onStart={onStart}
              disabled={disabled}
              variant="featured"
              detailHeading={
                isFirstSelected
                  ? 'Siguiente operación'
                  : 'Operación seleccionada'
              }
            />
          </div>

          {showQueueRail && (
            <aside
              className="meca-queue-dark-panel"
              aria-label="Cola programada"
            >
              <div className="meca-queue-dark-head">
                <div>
                  <p className="meca-queue-dark-eyebrow">PROGRAMACIÓN</p>
                  <h3 className="meca-queue-dark-title">Cola de trabajo</h3>
                </div>
                <span className="meca-queue-dark-count">{items.length}</span>
              </div>
              <div
                className="meca-queue-dark-list"
                role="listbox"
                aria-label="Seleccionar operación de la cola"
              >
                {items.map((item) => {
                  const isSelected =
                    item.scheduleId === selectedItem.scheduleId;
                  return (
                    <ExecutionQueueCard
                      key={item.scheduleId}
                      item={item}
                      canStart={canStart}
                      hasActiveExecution={hasActiveExecution}
                      onStart={onStart}
                      disabled={disabled}
                      variant="compact"
                      isSelected={isSelected}
                      onSelect={() => setSelectedScheduleId(item.scheduleId)}
                    />
                  );
                })}
              </div>
            </aside>
          )}
        </div>
      )}
    </section>
  );
};
