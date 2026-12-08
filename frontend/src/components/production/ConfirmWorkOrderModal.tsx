import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type { WorkOrderResponse } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface ConfirmWorkOrderModalProps {
  isOpen: boolean;
  onClose: () => void;
  workOrder: WorkOrderResponse;
  onSuccess: (confirmed: WorkOrderResponse) => void;
}

export const ConfirmWorkOrderModal: React.FC<ConfirmWorkOrderModalProps> = ({
  isOpen,
  onClose,
  workOrder,
  onSuccess,
}) => {
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleConfirm = async () => {
    setError(null);
    setSubmitting(true);
    try {
      const confirmed = await productionApi.confirmWorkOrder(workOrder.id);
      onSuccess(confirmed);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo confirmar la orden de trabajo.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Confirmar Orden de Trabajo — ${workOrder.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-confirm-wo"
          >
            Cancelar
          </Button>
          <Button
            type="button"
            variant="primary"
            onClick={handleConfirm}
            disabled={submitting}
            data-testid="confirm-wo-button"
          >
            {submitting ? 'Confirmando...' : 'Confirmar Orden'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="confirm-wo-error"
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

      <div
        style={{
          color: 'var(--color-text-primary)',
          fontSize: 'var(--font-size-nav)',
          lineHeight: 1.5,
        }}
      >
        <p style={{ marginTop: 0, fontWeight: 500 }}>
          ¿Está seguro de confirmar la orden de trabajo{' '}
          <strong>{workOrder.code}</strong>?
        </p>
        <div className="meca-prod-modal-notice">
          Al confirmar la orden, la estructura de HPs y operaciones quedará
          congelada y la primera operación activa de cada HP pasará a READY.
        </div>
      </div>
    </Modal>
  );
};
