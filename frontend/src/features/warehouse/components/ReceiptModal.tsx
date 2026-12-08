import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import type { Item, ReceiptRequest, StorageLocation } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ReceiptModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  items: Item[];
  locations: StorageLocation[];
}

export const ReceiptModal: React.FC<ReceiptModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  items,
  locations,
}) => {
  const [itemId, setItemId] = useState<string>('');
  const [destinationLocationId, setDestinationLocationId] =
    useState<string>('');
  const [quantity, setQuantity] = useState<string>('');
  const [supplierLot, setSupplierLot] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedItem = items.find((i) => i.id === itemId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemId || !destinationLocationId || !quantity) {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    const qtyNum = Number(quantity);
    if (isNaN(qtyNum) || qtyNum <= 0) {
      setError('La cantidad debe ser mayor a 0.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: ReceiptRequest = {
        itemId,
        destinationLocationId,
        quantity: qtyNum,
        supplierLot: supplierLot.trim() || undefined,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.receiveMaterials(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al registrar recepción'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Recepción de Materiales (Externa)"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-receipt"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="receipt-form"
            disabled={
              submitting || !itemId || !destinationLocationId || !quantity
            }
            data-testid="submit-receipt"
          >
            {submitting ? 'Registrando...' : 'Registrar Recepción'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="receipt-error"
        >
          {error}
        </div>
      )}

      <form
        id="receipt-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="receipt-item" className="meca-warehouse-label">
            Artículo / Material *
          </label>
          <MecaSelect
            id="receipt-item"
            value={itemId}
            onChange={setItemId}
            required
            testId="select-receipt-item"
            options={[
              { value: '', label: '— Seleccione un artículo —' },
              ...items
                .filter((i) => i.active)
                .map((i) => ({
                  value: i.id,
                  label: `${i.code} — ${i.name} (${i.unitOfMeasure})`,
                })),
            ]}
          />
          {selectedItem?.lotTracked && (
            <span
              className="meca-warehouse-helper-text"
              style={{ color: 'var(--color-brand-cyprus)' }}
            >
              ℹ Este artículo tiene control de lotes. El sistema generará el
              lote interno automáticamente.
            </span>
          )}
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="receipt-dest-loc" className="meca-warehouse-label">
            Ubicación Destino *
          </label>
          <MecaSelect
            id="receipt-dest-loc"
            value={destinationLocationId}
            onChange={setDestinationLocationId}
            required
            testId="select-receipt-destination"
            options={[
              { value: '', label: '— Seleccione ubicación destino —' },
              ...locations
                .filter((l) => l.active)
                .map((loc) => ({
                  value: loc.id,
                  label: `${loc.code} — ${loc.name}`,
                })),
            ]}
          />
        </div>

        <div className="meca-warehouse-form-grid">
          <div className="meca-warehouse-field">
            <label htmlFor="receipt-qty" className="meca-warehouse-label">
              Cantidad Recibida *{' '}
              {selectedItem ? `(${selectedItem.unitOfMeasure})` : ''}
            </label>
            <input
              id="receipt-qty"
              type="number"
              step="any"
              min="0.001"
              value={quantity}
              onChange={(e) => setQuantity(e.target.value)}
              required
              className="meca-warehouse-input"
              data-testid="input-receipt-quantity"
              placeholder="ej. 100"
            />
          </div>

          <div className="meca-warehouse-field">
            <label
              htmlFor="receipt-supplier-lot"
              className="meca-warehouse-label"
            >
              Lote del Proveedor (Opcional)
            </label>
            <input
              id="receipt-supplier-lot"
              type="text"
              maxLength={100}
              value={supplierLot}
              onChange={(e) => setSupplierLot(e.target.value)}
              className="meca-warehouse-input"
              data-testid="input-receipt-supplier-lot"
              placeholder="ej. LOT-PROV-987"
            />
          </div>
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="receipt-notes" className="meca-warehouse-label">
            Notas / Observaciones
          </label>
          <textarea
            id="receipt-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-receipt-notes"
            placeholder="Observaciones sobre la entrega o estado del material..."
          />
        </div>
      </form>
    </Modal>
  );
};
