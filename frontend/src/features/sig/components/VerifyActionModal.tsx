import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigCorrectiveAction } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface VerifyActionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  action: SigCorrectiveAction | null;
}

export const VerifyActionModal: React.FC<VerifyActionModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  action,
}) => {
  const [verificationNotes, setVerificationNotes] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!action) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!verificationNotes.trim()) {
      setError('Las notas de verificación son obligatorias.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await sigApi.verifyAction(action.id, {
        verificationNotes: verificationNotes.trim(),
      });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al verificar la acción'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Verificación de Eficacia (${action.id.slice(0, 8)}…)`}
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
            form="verify-sig-action-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-verify-action"
          >
            {submitting ? 'Verificando...' : 'Aprobar y Verificar'}
          </Button>
        </div>
      }
    >
      <form
        id="verify-sig-action-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="verify-action-error"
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
          Validar la eficacia y conformidad técnica de la acción implementada:{' '}
          <strong>{action.description}</strong>. Al verificarla, la acción queda
          cerrada exitosamente.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="verification-notes">
            Observaciones de Verificación y Eficacia
          </label>
          <textarea
            id="verification-notes"
            className="meca-sig-textarea"
            rows={3}
            value={verificationNotes}
            onChange={(e) => setVerificationNotes(e.target.value)}
            placeholder="Evidencias auditadas, inspección en campo, cumplimiento de plazos..."
            data-testid="input-verification-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
