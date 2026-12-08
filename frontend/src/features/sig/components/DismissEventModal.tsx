import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigEvent } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface DismissEventModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  event: SigEvent | null;
}

export const DismissEventModal: React.FC<DismissEventModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  event,
}) => {
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!event) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (reason.trim().length < 5) {
      setError('El motivo de desestimación debe tener al menos 5 caracteres.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await sigApi.dismissEvent(event.id, { reason: reason.trim() });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al desestimar el evento'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Desestimar Evento (${event.id.slice(0, 8)}…)`}
      footer={
        <div
          style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}
        >
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            form="dismiss-sig-event-form"
            variant="danger"
            disabled={submitting || reason.trim().length < 5}
            data-testid="submit-dismiss-event"
          >
            {submitting ? 'Desestimando...' : 'Confirmar Desestimación'}
          </Button>
        </div>
      }
    >
      <form
        id="dismiss-sig-event-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="dismiss-event-error"
          >
            {error}
          </div>
        )}

        <p
          style={{
            margin: 0,
            fontSize: 'var(--font-size-body)',
            color: 'var(--color-text-primary)',
          }}
        >
          Está por desestimar el evento <strong>{event.title}</strong>. Esta
          acción cerrará el evento como descartado/no aplicable.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="dismiss-reason">
            Motivo de desestimación * (mínimo 5 caracteres)
          </label>
          <textarea
            id="dismiss-reason"
            className="meca-sig-textarea"
            rows={3}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Explique detalladamente la razón por la que se desestima este evento..."
            required
            data-testid="input-dismiss-reason"
          />
        </div>
      </form>
    </Modal>
  );
};
