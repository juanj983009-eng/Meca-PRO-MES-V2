import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type { HpResponse, UpdateHpRequest } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface EditHpModalProps {
  isOpen: boolean;
  onClose: () => void;
  hp: HpResponse;
  onSuccess: (updatedHp: HpResponse) => void;
}

export const EditHpModal: React.FC<EditHpModalProps> = ({
  isOpen,
  onClose,
  hp,
  onSuccess,
}) => {
  const [plannedQty, setPlannedQty] = useState<string>(String(hp.plannedQty));
  const [description, setDescription] = useState<string>(hp.description || '');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    const qtyNumber = parseFloat(plannedQty);
    if (isNaN(qtyNumber) || qtyNumber <= 0) {
      setError('La cantidad planificada debe ser un número positivo.');
      return;
    }

    const payload: UpdateHpRequest = {
      plannedQty: qtyNumber,
      description: description.trim() || undefined,
    };

    setSubmitting(true);
    try {
      const updated = await productionApi.updateHp(hp.id, payload);
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo actualizar la Hoja de Proceso.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Editar HP — ${hp.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-edit-hp"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="edit-hp-form"
            disabled={submitting}
            data-testid="submit-edit-hp"
          >
            {submitting ? 'Guardando...' : 'Guardar Cambios'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="edit-hp-error"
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
        id="edit-hp-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <div>
          <label
            htmlFor="edit-hp-qty"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Cantidad Planificada ({hp.unitOfMeasure}) *
          </label>
          <input
            id="edit-hp-qty"
            type="number"
            step="any"
            min="0.01"
            value={plannedQty}
            onChange={(e) => setPlannedQty(e.target.value)}
            required
            data-testid="input-edit-hp-qty"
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
            htmlFor="edit-hp-description"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Descripción / Observaciones
          </label>
          <textarea
            id="edit-hp-description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            maxLength={255}
            data-testid="input-edit-hp-desc"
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
