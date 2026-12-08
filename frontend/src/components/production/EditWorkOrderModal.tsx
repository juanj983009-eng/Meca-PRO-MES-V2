import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { MecaDatePicker } from '../common/MecaDatePicker';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type {
  UpdateWorkOrderRequest,
  WorkOrderResponse,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface EditWorkOrderModalProps {
  isOpen: boolean;
  onClose: () => void;
  workOrder: WorkOrderResponse;
  onSuccess: (updated: WorkOrderResponse) => void;
}

export const EditWorkOrderModal: React.FC<EditWorkOrderModalProps> = ({
  isOpen,
  onClose,
  workOrder,
  onSuccess,
}) => {
  const [customerReference, setCustomerReference] = useState<string>(
    workOrder.customerReference || '',
  );
  const [description, setDescription] = useState<string>(
    workOrder.description || '',
  );
  const [requiredDate, setRequiredDate] = useState<string>(
    workOrder.requiredDate || '',
  );

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    const payload: UpdateWorkOrderRequest = {
      customerReference: customerReference.trim() || undefined,
      description: description.trim() || undefined,
      requiredDate: requiredDate || undefined,
    };

    setSubmitting(true);
    try {
      const updated = await productionApi.updateWorkOrder(
        workOrder.id,
        payload,
      );
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al actualizar la orden de trabajo.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Editar Orden de Trabajo — ${workOrder.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-edit-wo"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="edit-work-order-form"
            disabled={submitting}
            data-testid="submit-edit-wo"
          >
            {submitting ? 'Guardando...' : 'Guardar Cambios'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="edit-wo-error"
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
        id="edit-work-order-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <div>
          <label
            htmlFor="edit-wo-customer-ref"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Referencia Cliente (OC / Pedido)
          </label>
          <input
            id="edit-wo-customer-ref"
            type="text"
            value={customerReference}
            onChange={(e) => setCustomerReference(e.target.value)}
            placeholder="ej. OC-98214"
            maxLength={64}
            data-testid="input-edit-customer-ref"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>

        <div>
          <label
            htmlFor="edit-wo-description"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Descripción del Producto / Trabajo
          </label>
          <textarea
            id="edit-wo-description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            data-testid="input-edit-description"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>

        <div>
          <label
            htmlFor="edit-wo-required-date"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Fecha Requerida de Entrega
          </label>
          <MecaDatePicker
            id="edit-wo-required-date"
            value={requiredDate}
            onChange={setRequiredDate}
            testId="input-edit-required-date"
          />
        </div>
      </form>
    </Modal>
  );
};
