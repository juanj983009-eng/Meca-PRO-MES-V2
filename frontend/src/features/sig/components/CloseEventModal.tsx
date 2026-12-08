import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigEvent } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CloseEventModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  event: SigEvent | null;
}

export const CloseEventModal: React.FC<CloseEventModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  event,
}) => {
  const [closureNotes, setClosureNotes] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!event) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);

    try {
      await sigApi.closeEvent(event.id);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al cerrar el evento. Verifique que todas las acciones correctivas estén verificadas o canceladas.',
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
      title={`Cierre Formal de Evento (${event.id.slice(0, 8)}…)`}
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
            form="close-sig-event-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-close-event"
          >
            {submitting ? 'Cerrando...' : 'Confirmar Cierre'}
          </Button>
        </div>
      }
    >
      <form
        id="close-sig-event-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="close-event-error"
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
          Cierre operativo y documental del evento{' '}
          <strong>{event.title}</strong>. Recuerde que el sistema verifica que
          no existan acciones correctivas pendientes de verificación.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="closure-notes">
            Conclusiones / Notas de Cierre
          </label>
          <textarea
            id="closure-notes"
            className="meca-sig-textarea"
            rows={3}
            value={closureNotes}
            onChange={(e) => setClosureNotes(e.target.value)}
            placeholder="Detalle la eficacia de las medidas tomadas y observaciones finales..."
            data-testid="input-closure-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
