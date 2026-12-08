import React, { useCallback, useEffect, useId, useRef } from 'react';
import { ArrowRight, X } from 'lucide-react';
import type { SigEvent, SigEventStatus, SigSeverity } from '../../../api/types';
import { EVENT_SEVERITY_LABELS, EVENT_TYPE_LABELS } from '../sig.types';

export interface EventDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  event: SigEvent | null;
  canManageEvents: boolean;
  canClose: boolean;
  onStartInvestigation: (eventId: string) => void;
  onOpenRequireActions: (event: SigEvent) => void;
  onOpenCloseEvent: (event: SigEvent) => void;
  onOpenDismissEvent: (event: SigEvent) => void;
  onViewActions: (eventId: string) => void;
}

const EVENT_STATUS_META: Record<
  SigEventStatus,
  { label: string; toneClass: string }
> = {
  REPORTED: { label: 'Reportado', toneClass: 'meca-edm-pill--info' },
  UNDER_INVESTIGATION: {
    label: 'En investigación',
    toneClass: 'meca-edm-pill--warn',
  },
  ACTIONS_PENDING: {
    label: 'Acciones pendientes',
    toneClass: 'meca-edm-pill--warn',
  },
  CLOSED: { label: 'Cerrado', toneClass: 'meca-edm-pill--ok' },
  DISMISSED: { label: 'Desestimado', toneClass: 'meca-edm-pill--muted' },
};

const SEVERITY_TONE_CLASS: Record<SigSeverity, string> = {
  LOW: 'meca-edm-pill--ok',
  MEDIUM: 'meca-edm-pill--warn',
  HIGH: 'meca-edm-pill--danger',
  CRITICAL: 'meca-edm-pill--danger',
};

function formatDateTime(iso?: string | null): string {
  if (!iso) return '—';
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  return parsed.toLocaleString('es-ES', {
    dateStyle: 'short',
    timeStyle: 'short',
  });
}

export const EventDetailModal: React.FC<EventDetailModalProps> = ({
  isOpen,
  onClose,
  event,
  canManageEvents,
  canClose,
  onStartInvestigation,
  onOpenRequireActions,
  onOpenCloseEvent,
  onOpenDismissEvent,
  onViewActions,
}) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const handleClose = useCallback(() => {
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose]);

  useEffect(() => {
    if (!isOpen || !event) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    closeIconRef.current?.focus();

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, event, handleClose]);

  if (!isOpen || !event) return null;

  const statusMeta = EVENT_STATUS_META[event.status] || {
    label: event.status,
    toneClass: 'meca-edm-pill--muted',
  };
  const severityLabel = EVENT_SEVERITY_LABELS[event.severity] || event.severity;
  const severityTone =
    SEVERITY_TONE_CLASS[event.severity] || 'meca-edm-pill--muted';
  const typeLabel = EVENT_TYPE_LABELS[event.type] || event.type;

  return (
    <div
      className="meca-sem-backdrop"
      data-testid="modal-backdrop"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-edm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <div
          data-testid="event-detail-modal"
          style={{
            display: 'flex',
            flexDirection: 'column',
            flex: '1 1 auto',
            minHeight: 0,
          }}
        >
          <header className="meca-sem-header">
            <div className="meca-sem-header-main">
              <div className="meca-sem-title-row">
                <span className="meca-sem-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-sem-title">
                  Detalle de evento
                </h2>
                <span className="meca-edm-id-pill" title={event.id}>
                  {event.id.slice(0, 8)}…
                </span>
              </div>
              <p className="meca-sem-subtitle">
                Consulta completa del evento de seguridad y sus acciones
                asociadas.
              </p>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-sem-close-icon"
              onClick={handleClose}
              aria-label="Cerrar detalle de evento"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-sem-body">
            <section
              className="meca-edm-headline"
              aria-label="Resumen del evento"
            >
              <h3 className="meca-edm-event-title">{event.title}</h3>
              <div className="meca-edm-pills">
                <span
                  className="meca-edm-pill meca-edm-pill--type"
                  title={event.type}
                >
                  {typeLabel}
                </span>
                <span
                  className={`meca-edm-pill ${statusMeta.toneClass}`}
                  title={event.status}
                  data-testid="event-detail-status-badge"
                >
                  {statusMeta.label}
                </span>
                <span
                  className={`meca-edm-pill ${severityTone}`}
                  title={event.severity}
                  data-testid="event-detail-severity-badge"
                >
                  Severidad: {severityLabel}
                </span>
              </div>
            </section>

            <div className="meca-edm-meta-grid">
              <div className="meca-edm-meta-item">
                <span className="meca-edm-meta-label">Fecha del evento</span>
                <span className="meca-edm-meta-value">
                  {formatDateTime(event.occurredAt)}
                </span>
              </div>
              <div className="meca-edm-meta-item">
                <span className="meca-edm-meta-label">Fecha de reporte</span>
                <span className="meca-edm-meta-value">
                  {formatDateTime(event.reportedAt)}
                </span>
              </div>
              <div className="meca-edm-meta-item">
                <span className="meca-edm-meta-label">
                  {event.closedAt ? 'Fecha de cierre' : 'Identificador'}
                </span>
                <span
                  className={`meca-edm-meta-value${event.closedAt ? '' : ' meca-edm-meta-value--mono'}`}
                  title={event.id}
                >
                  {event.closedAt ? formatDateTime(event.closedAt) : event.id}
                </span>
              </div>
            </div>

            <div className="meca-edm-read-section">
              <span className="meca-edm-read-label">
                Descripción de los hechos
              </span>
              <div className="meca-edm-read-box">{event.description}</div>
            </div>

            {event.immediateAction && (
              <div className="meca-edm-read-section">
                <span className="meca-edm-read-label">
                  Acciones inmediatas tomadas
                </span>
                <div className="meca-edm-read-box">{event.immediateAction}</div>
              </div>
            )}

            {event.investigationNotes && (
              <div className="meca-edm-read-section">
                <span className="meca-edm-read-label">
                  Notas de investigación
                </span>
                <div className="meca-edm-read-box meca-edm-read-box--notes">
                  {event.investigationNotes}
                </div>
              </div>
            )}
          </div>

          <footer className="meca-edm-footer">
            <div className="meca-edm-footer-group">
              <button
                type="button"
                className="meca-sem-btn-cancel"
                onClick={() => {
                  onViewActions(event.id);
                  handleClose();
                }}
                data-testid="event-detail-view-actions"
              >
                <span>Ver acciones</span>
                <ArrowRight size={14} aria-hidden="true" />
              </button>
            </div>

            <div className="meca-edm-footer-group">
              {event.status === 'REPORTED' && canManageEvents && (
                <button
                  type="button"
                  className="meca-sem-btn-confirm"
                  onClick={() => onStartInvestigation(event.id)}
                  data-testid="detail-start-investigation-btn"
                >
                  Iniciar investigación
                </button>
              )}

              {event.status === 'UNDER_INVESTIGATION' && canManageEvents && (
                <button
                  type="button"
                  className="meca-sem-btn-confirm"
                  onClick={() => onOpenRequireActions(event)}
                  data-testid="detail-require-actions-btn"
                >
                  Requerir acciones
                </button>
              )}

              {event.status === 'ACTIONS_PENDING' && canClose && (
                <button
                  type="button"
                  className="meca-sem-btn-confirm"
                  onClick={() => onOpenCloseEvent(event)}
                  data-testid="detail-close-event-btn"
                >
                  Cerrar evento
                </button>
              )}

              {(event.status === 'REPORTED' ||
                event.status === 'UNDER_INVESTIGATION') &&
                canClose && (
                  <button
                    type="button"
                    className="meca-edm-btn-danger"
                    onClick={() => onOpenDismissEvent(event)}
                    data-testid="detail-dismiss-event-btn"
                  >
                    Desestimar
                  </button>
                )}

              <button
                type="button"
                className="meca-edm-btn-charcoal"
                onClick={handleClose}
                data-testid="event-detail-close-btn"
              >
                Cerrar
              </button>
            </div>
          </footer>
        </div>
      </div>
    </div>
  );
};
