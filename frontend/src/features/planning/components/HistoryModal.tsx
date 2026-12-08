import React, { useEffect, useState } from 'react';
import type { OperationScheduleHistoryDto } from '../../../api/types';
import { Modal } from '../../../components/common/Modal';
import { StatusBadge } from '../../../components/common/StatusBadge';
import { LoadingState } from '../../../components/common/LoadingState';
import { EmptyState } from '../../../components/common/EmptyState';
import { ErrorState } from '../../../components/common/ErrorState';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { planningApi } from '../../../api/planningApi';

export interface HistoryModalProps {
  isOpen: boolean;
  onClose: () => void;
  operationId: string | null;
  operationCode: string;
}

export const HistoryModal: React.FC<HistoryModalProps> = ({
  isOpen,
  onClose,
  operationId,
  operationCode,
}) => {
  const [history, setHistory] = useState<OperationScheduleHistoryDto[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let isMounted = true;
    if (isOpen && operationId) {
      planningApi
        .getOperationScheduleHistory(operationId)
        .then((data) => {
          if (isMounted) {
            setHistory(data);
          }
        })
        .catch((err: unknown) => {
          if (isMounted) {
            setError(
              formatApiErrorMessage(
                err,
                'No se pudo cargar el historial de programación.',
              ),
            );
          }
        })
        .finally(() => {
          if (isMounted) {
            setLoading(false);
          }
        });
    }
    return () => {
      isMounted = false;
    };
  }, [isOpen, operationId]);

  if (!isOpen) return null;

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Historial de Programación: ${operationCode}`}
      footer={
        <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
          <Button
            type="button"
            variant="secondary"
            data-testid="close-history-btn"
            onClick={onClose}
          >
            Cerrar
          </Button>
        </div>
      }
    >
      <div data-testid="history-modal-content">
        {loading && (
          <LoadingState message="Cargando historial de programación..." />
        )}

        {error && !loading && (
          <ErrorState
            title="Error en Historial"
            message={error}
            onRetry={() => {
              if (operationId) {
                setLoading(true);
                setError(null);
                planningApi
                  .getOperationScheduleHistory(operationId)
                  .then(setHistory)
                  .catch((err: unknown) =>
                    setError(
                      formatApiErrorMessage(
                        err,
                        'No se pudo cargar el historial.',
                      ),
                    ),
                  )
                  .finally(() => setLoading(false));
              }
            }}
          />
        )}

        {!loading && !error && history.length === 0 && (
          <EmptyState
            title="Sin registros de programación"
            message="Esta operación aún no ha sido programada ni tiene eventos históricos."
          />
        )}

        {!loading && !error && history.length > 0 && (
          <div data-testid="history-timeline" className="meca-history-timeline">
            {history.map((event, index) => {
              const isRescheduled = event.status === 'RESCHEDULED';
              const isCancelled = event.status === 'CANCELLED';

              return (
                <div
                  key={event.scheduleId || index}
                  data-testid={`history-item-${index}`}
                  className="meca-history-item"
                >
                  <div className="meca-history-item-top">
                    <div className="meca-history-item-status">
                      <StatusBadge status={event.status} />
                      <span className="meca-history-item-ws">
                        Estación: {event.workstationCode} (
                        {event.workstationName})
                      </span>
                    </div>
                    <span className="meca-history-item-shift">
                      Turno: {event.shiftName}
                    </span>
                  </div>

                  <div className="meca-history-item-details">
                    <span>
                      <strong>Fecha:</strong> {event.scheduledDate}
                    </span>
                    {event.queuePosition && (
                      <span>
                        <strong>Posición:</strong> #{event.queuePosition}
                      </span>
                    )}
                    {event.scheduledAt && (
                      <span>
                        <strong>Programado:</strong>{' '}
                        {new Date(event.scheduledAt).toLocaleString()}
                        {event.scheduledByUsername
                          ? ` por ${event.scheduledByUsername}`
                          : ''}
                      </span>
                    )}
                  </div>

                  {isRescheduled && (
                    <div
                      data-testid={`history-rescheduled-detail-${index}`}
                      className="meca-history-note meca-history-note--rescheduled"
                    >
                      <p style={{ margin: '0 0 0.25rem 0', fontWeight: 600 }}>
                        Reprogramado:{' '}
                        {event.rescheduledAt
                          ? new Date(event.rescheduledAt).toLocaleString()
                          : ''}
                        {event.rescheduledByUsername
                          ? ` por ${event.rescheduledByUsername}`
                          : ''}
                      </p>
                      {event.rescheduleReason && (
                        <p style={{ margin: 0 }}>
                          <strong>Motivo:</strong> {event.rescheduleReason}
                        </p>
                      )}
                    </div>
                  )}

                  {isCancelled && (
                    <div
                      data-testid={`history-cancelled-detail-${index}`}
                      className="meca-history-note meca-history-note--cancelled"
                    >
                      <p style={{ margin: '0 0 0.25rem 0', fontWeight: 600 }}>
                        Cancelado:{' '}
                        {event.cancelledAt
                          ? new Date(event.cancelledAt).toLocaleString()
                          : ''}
                        {event.cancelledByUsername
                          ? ` por ${event.cancelledByUsername}`
                          : ''}
                      </p>
                      {event.cancellationReason && (
                        <p style={{ margin: 0 }}>
                          <strong>Motivo:</strong> {event.cancellationReason}
                        </p>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </Modal>
  );
};
