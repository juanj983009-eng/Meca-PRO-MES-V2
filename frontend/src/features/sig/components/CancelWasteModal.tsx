import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigWasteRecord } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CancelWasteModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  record: SigWasteRecord | null;
}

export const CancelWasteModal: React.FC<CancelWasteModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  record,
}) => {
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!record) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (reason.trim().length < 5) {
      setError('El motivo de anulación debe tener al menos 5 caracteres.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await sigApi.cancelWaste(record.id, { reason: reason.trim() });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al anular el registro de residuos'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Anular Registro de Residuo (${record.id.slice(0, 8)}…)`}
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
            form="cancel-sig-waste-form"
            variant="danger"
            disabled={submitting || reason.trim().length < 5}
            data-testid="submit-cancel-waste"
          >
            {submitting ? 'Anulando...' : 'Confirmar Anulación'}
          </Button>
        </div>
      }
    >
      <form
        id="cancel-sig-waste-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="cancel-waste-error"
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
          Indique el motivo formal para anular el registro{' '}
          <strong>
            ID: {record.id.slice(0, 8)}… (Cantidad: {record.quantity})
          </strong>
          . El registro quedará cancelado en el libro de residuos.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="cancel-waste-reason">
            Motivo de Anulación * (mínimo 5 caracteres)
          </label>
          <textarea
            id="cancel-waste-reason"
            className="meca-sig-textarea"
            rows={3}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Error de pesaje, duplicado de registro, reclasificación técnica..."
            required
            data-testid="input-cancel-waste-reason"
          />
        </div>
      </form>
    </Modal>
  );
};
