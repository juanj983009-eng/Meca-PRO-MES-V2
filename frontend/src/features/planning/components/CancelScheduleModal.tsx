import React, { useState } from 'react';
import type { PlanningQueueItemDto } from '../../../api/types';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { planningApi } from '../../../api/planningApi';

export interface CancelScheduleModalProps {
  isOpen: boolean;
  onClose: () => void;
  item: PlanningQueueItemDto | null;
  onSuccess: (message: string) => void;
}

export const CancelScheduleModal: React.FC<CancelScheduleModalProps> = ({
  isOpen,
  onClose,
  item,
  onSuccess,
}) => {
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!item) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reason.trim()) {
      setError('El motivo de cancelación de la programación es obligatorio.');
      return;
    }
    if (reason.length > 255) {
      setError('El motivo no puede exceder los 255 caracteres.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await planningApi.cancelSchedule(item.scheduleId, {
        reason: reason.trim(),
      });
      onSuccess(
        'Programación cancelada. La operación regresó al backlog READY.',
      );
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo cancelar la programación de la operación.',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={submitting ? () => {} : onClose}
      title={`Cancelar Programación: ${item.operationCode}`}
      footer={
        <div
          style={{
            display: 'flex',
            justifyContent: 'flex-end',
            gap: 'var(--space-3)',
          }}
        >
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Volver
          </Button>
          <Button
            type="submit"
            variant="danger"
            form="cancel-schedule-form"
            data-testid="confirm-cancel-schedule-btn"
            disabled={submitting}
          >
            {submitting
              ? 'Cancelando...'
              : 'Confirmar cancelación de programación'}
          </Button>
        </div>
      }
    >
      <form id="cancel-schedule-form" onSubmit={handleSubmit}>
        <div className="meca-modal-warning-box">
          <p className="meca-modal-warning-title">
            ⚠️ La operación volverá al backlog READY.
          </p>
          <p className="meca-modal-warning-text">
            Esta acción libera la posición de cola en la estación{' '}
            <strong>{item.workstationCode}</strong> y devuelve la operación al
            estado READY para una programación futura. No cancela la orden de
            trabajo ni la hoja de proceso.
          </p>
        </div>

        {error && (
          <div
            role="alert"
            data-testid="cancel-schedule-error"
            className="meca-modal-alert-error"
          >
            {error}
          </div>
        )}

        <div className="meca-modal-field">
          <div className="meca-modal-label-row">
            <label
              htmlFor="cancel-schedule-reason"
              className="meca-modal-label"
            >
              Motivo de la cancelación *
            </label>
            <span
              className={`meca-modal-char-count ${reason.length > 255 ? 'meca-modal-char-count--overflow' : ''}`}
            >
              {reason.length} / 255
            </span>
          </div>
          <textarea
            id="cancel-schedule-reason"
            data-testid="cancel-schedule-reason-input"
            rows={3}
            maxLength={255}
            required
            placeholder="Indique el motivo por el cual se cancela la programación..."
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className="meca-modal-textarea"
          />
        </div>
      </form>
    </Modal>
  );
};
