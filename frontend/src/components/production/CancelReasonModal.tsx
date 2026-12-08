import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { Button } from '../common/Button';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface CancelReasonModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  itemCode: string;
  onConfirm: (reason: string) => Promise<void>;
  testIdPrefix?: string;
}

export const CancelReasonModal: React.FC<CancelReasonModalProps> = ({
  isOpen,
  onClose,
  title,
  itemCode,
  onConfirm,
  testIdPrefix = 'cancel-reason',
}) => {
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reason.trim()) {
      setError('Debe especificar un motivo de cancelación.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await onConfirm(reason.trim());
      setReason('');
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al procesar la cancelación'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid={`${testIdPrefix}-close`}
          >
            Volver
          </Button>
          <Button
            type="submit"
            variant="danger"
            form="cancel-reason-form"
            disabled={submitting}
            data-testid={`${testIdPrefix}-submit`}
          >
            {submitting ? 'Cancelando...' : 'Confirmar Cancelación'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid={`${testIdPrefix}-error`}
          style={{
            padding: '0.75rem',
            backgroundColor: '#fef2f2',
            border: '1px solid #f87171',
            borderRadius: '0.375rem',
            color: '#991b1b',
            fontSize: '0.875rem',
            marginBottom: '1rem',
          }}
        >
          {error}
        </div>
      )}

      <form
        id="cancel-reason-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <p style={{ margin: 0, fontSize: '0.875rem', color: '#4b5563' }}>
          Indique el motivo por el cual cancela <strong>{itemCode}</strong>:
        </p>

        <div>
          <label
            htmlFor="cancel-reason-input"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Motivo de Cancelación *
          </label>
          <textarea
            id="cancel-reason-input"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            required
            rows={3}
            maxLength={255}
            placeholder="Especifique la causa (error de diseño, solicitud del cliente, etc.)..."
            data-testid={`${testIdPrefix}-input`}
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>
      </form>
    </Modal>
  );
};
