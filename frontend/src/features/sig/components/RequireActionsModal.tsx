import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigEvent } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface RequireActionsModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  event: SigEvent | null;
}

export const RequireActionsModal: React.FC<RequireActionsModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  event,
}) => {
  const [investigationNotes, setInvestigationNotes] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!event) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);

    try {
      await sigApi.requireActions(event.id);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al pasar el evento a acciones pendientes',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Dictaminar Acciones Requeridas (${event.id.slice(0, 8)}…)`}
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
            form="require-actions-sig-event-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-require-actions"
          >
            {submitting ? 'Guardando...' : 'Requerir Acciones'}
          </Button>
        </div>
      }
    >
      <form
        id="require-actions-sig-event-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="require-actions-error"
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
          Se concluirá la fase de investigación para{' '}
          <strong>{event.title}</strong> y el evento pasará a estado{' '}
          <em>ACCIONES PENDIENTES</em>, requiriendo la formulación y seguimiento
          de acciones correctivas/preventivas.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="investigation-notes">
            Resultados de la Investigación / Hallazgos Clave
          </label>
          <textarea
            id="investigation-notes"
            className="meca-sig-textarea"
            rows={3}
            value={investigationNotes}
            onChange={(e) => setInvestigationNotes(e.target.value)}
            placeholder="Detalle causa raíz, condiciones observadas y justificación de acciones requeridas..."
            data-testid="input-investigation-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
