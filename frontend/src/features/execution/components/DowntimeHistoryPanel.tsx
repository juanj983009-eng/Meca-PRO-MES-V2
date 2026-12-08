import React from 'react';
import type { DowntimeEvent } from '../execution.types';
import { formatDowntimeDuration } from '../utils/timer';
import { History, Clock } from 'lucide-react';

export interface DowntimeHistoryPanelProps {
  events: DowntimeEvent[];
  errorMessage?: string | null;
}

export const DowntimeHistoryPanel: React.FC<DowntimeHistoryPanelProps> = ({
  events,
  errorMessage = null,
}) => {
  if (errorMessage) {
    return (
      <div
        data-testid="downtime-history-panel"
        className="meca-downtime-history"
        aria-label="Historial de paradas de la ejecución"
      >
        <div className="meca-downtime-history-header">
          <span className="meca-downtime-history-title">
            <History size={16} strokeWidth={1.75} aria-hidden="true" />
            Historial de Paradas
          </span>
        </div>
        <div
          data-testid="downtime-history-error"
          className="meca-downtime-history-error"
          role="alert"
        >
          {errorMessage}
        </div>
      </div>
    );
  }

  // Only display closed events in the history panel
  const closedEvents = events.filter(
    (e) => e.status !== 'ACTIVE' && e.endedAt != null,
  );

  if (closedEvents.length === 0) {
    return null;
  }

  return (
    <div
      data-testid="downtime-history-panel"
      className="meca-downtime-history"
      aria-label="Historial de paradas de la ejecución"
    >
      <div className="meca-downtime-history-header">
        <span className="meca-downtime-history-title">
          <History size={16} strokeWidth={1.75} aria-hidden="true" />
          Historial de Paradas ({closedEvents.length})
        </span>
      </div>

      <div className="meca-downtime-history-list">
        {closedEvents.map((event) => {
          const startedStr = new Date(event.startedAt).toLocaleTimeString([], {
            hour: '2-digit',
            minute: '2-digit',
          });
          const endedStr = event.endedAt
            ? new Date(event.endedAt).toLocaleTimeString([], {
                hour: '2-digit',
                minute: '2-digit',
              })
            : '';

          return (
            <div
              key={event.id}
              data-testid={`downtime-history-item-${event.id}`}
              className="meca-downtime-history-item"
            >
              <div className="meca-downtime-item-main">
                <div className="meca-downtime-item-header">
                  <span
                    data-testid={`downtime-history-reason-${event.id}`}
                    className="meca-downtime-item-name"
                  >
                    [{event.reasonCode}] {event.reasonName}
                  </span>
                  <span className="meca-downtime-item-badges">
                    <span className="meca-downtime-category-badge">
                      {event.reasonCategory}
                    </span>
                    <span
                      className={`meca-downtime-planned-badge ${
                        event.planned
                          ? 'meca-downtime-planned'
                          : 'meca-downtime-unplanned'
                      }`}
                    >
                      {event.planned ? 'Planificada' : 'No planificada'}
                    </span>
                  </span>
                </div>

                {event.note && (
                  <p className="meca-downtime-item-note">{event.note}</p>
                )}

                <div className="meca-downtime-item-time">
                  <span>
                    {startedStr} – {endedStr}
                  </span>
                </div>
              </div>

              <div className="meca-downtime-item-duration-wrap">
                <Clock size={14} aria-hidden="true" />
                <span
                  data-testid={`downtime-history-duration-${event.id}`}
                  className="meca-downtime-item-duration"
                >
                  {formatDowntimeDuration(event.durationSeconds)}
                </span>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
