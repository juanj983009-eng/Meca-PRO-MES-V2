import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  Item,
  Lot,
  StorageLocation,
  TransferRequest,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface TransferModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  items: Item[];
  locations: StorageLocation[];
  lots: Lot[];
}

export const TransferModal: React.FC<TransferModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  items,
  locations,
  lots,
}) => {
  const [itemId, setItemId] = useState<string>('');
  const [fromLocationId, setFromLocationId] = useState<string>('');
  const [toLocationId, setToLocationId] = useState<string>('');
  const [lotId, setLotId] = useState<string>('');
  const [quantity, setQuantity] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedItem = items.find((i) => i.id === itemId);
  const relevantLots = lots.filter((l) => l.itemId === itemId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemId || !fromLocationId || !toLocationId || !quantity) {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    if (fromLocationId === toLocationId) {
      setError(
        'La ubicación de origen y la ubicación de destino deben ser distintas.',
      );
      return;
    }

    if (selectedItem?.lotTracked && !lotId) {
      setError(
        'El artículo seleccionado tiene control de lotes; debe seleccionar un lote.',
      );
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
      const payload: TransferRequest = {
        itemId,
        fromLocationId,
        toLocationId,
        quantity: qtyNum,
        lotId: lotId || undefined,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.transferStock(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al registrar transferencia'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Transferencia entre Ubicaciones"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-transfer"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="transfer-form"
            disabled={
              submitting ||
              !itemId ||
              !fromLocationId ||
              !toLocationId ||
              fromLocationId === toLocationId ||
              !quantity ||
              (Boolean(selectedItem?.lotTracked) && !lotId)
            }
            data-testid="submit-transfer"
          >
            {submitting ? 'Transfiriendo...' : 'Registrar Transferencia'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="transfer-error"
        >
          {error}
        </div>
      )}

      <form
        id="transfer-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="transfer-item" className="meca-warehouse-label">
            Artículo *
          </label>
          <MecaSelect
            id="transfer-item"
            value={itemId}
            onChange={(val) => {
              setItemId(val);
              setLotId('');
            }}
            required
            testId="select-transfer-item"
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
        </div>

        <div className="meca-warehouse-form-grid">
          <div className="meca-warehouse-field">
            <label htmlFor="transfer-from-loc" className="meca-warehouse-label">
              Ubicación Origen *
            </label>
            <MecaSelect
              id="transfer-from-loc"
              value={fromLocationId}
              onChange={setFromLocationId}
              required
              testId="select-transfer-from"
              options={[
                { value: '', label: '— Seleccione origen —' },
                ...locations
                  .filter((l) => l.active)
                  .map((loc) => ({
                    value: loc.id,
                    label: `${loc.code} — ${loc.name}`,
                  })),
              ]}
            />
          </div>

          <div className="meca-warehouse-field">
            <label htmlFor="transfer-to-loc" className="meca-warehouse-label">
              Ubicación Destino *
            </label>
            <MecaSelect
              id="transfer-to-loc"
              value={toLocationId}
              onChange={setToLocationId}
              required
              testId="select-transfer-to"
              options={[
                { value: '', label: '— Seleccione destino —' },
                ...locations
                  .filter((l) => l.active)
                  .map((loc) => ({
                    value: loc.id,
                    disabled: loc.id === fromLocationId,
                    label: `${loc.code} — ${loc.name}${loc.id === fromLocationId ? ' (Mismo origen)' : ''}`,
                  })),
              ]}
            />
          </div>
        </div>

        {fromLocationId && toLocationId && fromLocationId === toLocationId && (
          <span
            className="meca-warehouse-helper-text"
            style={{ color: 'var(--color-danger)' }}
          >
            ⚠ El origen y destino no pueden ser idénticos.
          </span>
        )}

        {selectedItem?.lotTracked && (
          <div className="meca-warehouse-field">
            <label htmlFor="transfer-lot" className="meca-warehouse-label">
              Lote * (Artículo con trazabilidad obligatoria)
            </label>
            <MecaSelect
              id="transfer-lot"
              value={lotId}
              onChange={setLotId}
              required
              testId="select-transfer-lot"
              options={[
                { value: '', label: '— Seleccione un lote —' },
                ...relevantLots.map((lot) => ({
                  value: lot.id,
                  label: `${lot.lotNumber}${lot.supplierLot ? ` (Prov: ${lot.supplierLot})` : ''}`,
                })),
              ]}
            />
          </div>
        )}

        <div className="meca-warehouse-field">
          <label htmlFor="transfer-qty" className="meca-warehouse-label">
            Cantidad a Transferir *{' '}
            {selectedItem ? `(${selectedItem.unitOfMeasure})` : ''}
          </label>
          <input
            id="transfer-qty"
            type="number"
            step="any"
            min="0.001"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-transfer-quantity"
            placeholder="ej. 10"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="transfer-notes" className="meca-warehouse-label">
            Notas de Transferencia
          </label>
          <textarea
            id="transfer-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-transfer-notes"
            placeholder="Reubicación por mantenimiento, optimización de espacio, etc..."
          />
        </div>
      </form>
    </Modal>
  );
};
