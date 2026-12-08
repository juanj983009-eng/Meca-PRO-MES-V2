import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigCorrectiveAction } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CompleteActionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  action: SigCorrectiveAction | null;
}

export const CompleteActionModal: React.FC<CompleteActionModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  action,
}) => {
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!action) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);

    try {
      await sigApi.completeAction(action.id);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al completar la acción'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Completar Acción (${action.id.slice(0, 8)}…)`}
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
            form="complete-sig-action-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-complete-action"
          >
            {submitting ? 'Guardando...' : 'Marcar Completada'}
          </Button>
        </div>
      }
    >
      <form
        id="complete-sig-action-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="complete-action-error"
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
          Confirmar la finalización de los trabajos para la acción:{' '}
          <strong>{action.description}</strong>.
        </p>

        <p
          style={{
            fontSize: '0.8125rem',
            color: 'var(--color-text-secondary)',
            marginTop: '0.5rem',
          }}
        >
          La acción pasará a estado <strong>COMPLETADA</strong> a la espera de
          que el supervisor o responsable del SIG verifique formalmente su
          eficacia técnica.
        </p>
      </form>
    </Modal>
  );
};
