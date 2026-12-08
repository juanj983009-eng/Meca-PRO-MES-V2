import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigCorrectiveAction } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CancelActionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  action: SigCorrectiveAction | null;
}

export const CancelActionModal: React.FC<CancelActionModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  action,
}) => {
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!action) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (reason.trim().length < 5) {
      setError('El motivo de cancelación debe tener al menos 5 caracteres.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await sigApi.cancelAction(action.id, { reason: reason.trim() });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al cancelar la acción'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Cancelar Acción (${action.id.slice(0, 8)}…)`}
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
            Volver
          </Button>
          <Button
            type="submit"
            form="cancel-sig-action-form"
            variant="danger"
            disabled={submitting || reason.trim().length < 5}
            data-testid="submit-cancel-action"
          >
            {submitting ? 'Cancelando...' : 'Confirmar Cancelación'}
          </Button>
        </div>
      }
    >
      <form
        id="cancel-sig-action-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="cancel-action-error"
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
          Indique el motivo formal para cancelar la acción:{' '}
          <strong>{action.description}</strong>. La acción quedará anulada y no
          podrá reanudarse.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="cancel-action-reason">
            Motivo de Cancelación * (mínimo 5 caracteres)
          </label>
          <textarea
            id="cancel-action-reason"
            className="meca-sig-textarea"
            rows={3}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Justifique el motivo por el cual esta acción ya no es requerida o viable..."
            required
            data-testid="input-cancel-action-reason"
          />
        </div>
      </form>
    </Modal>
  );
};
