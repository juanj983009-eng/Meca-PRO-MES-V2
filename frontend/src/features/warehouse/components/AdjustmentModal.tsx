import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  AdjustmentRequest,
  AdjustmentType,
  Item,
  Lot,
  StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface AdjustmentModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  items: Item[];
  locations: StorageLocation[];
  lots: Lot[];
}

export const AdjustmentModal: React.FC<AdjustmentModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  items,
  locations,
  lots,
}) => {
  const [adjustmentType, setAdjustmentType] =
    useState<AdjustmentType>('ADJUSTMENT_IN');
  const [itemId, setItemId] = useState<string>('');
  const [locationId, setLocationId] = useState<string>('');
  const [lotId, setLotId] = useState<string>('');
  const [quantity, setQuantity] = useState<string>('');
  const [reason, setReason] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedItem = items.find((i) => i.id === itemId);
  const relevantLots = lots.filter((l) => l.itemId === itemId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemId || !locationId || !quantity || !reason.trim()) {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    if (reason.trim().length < 10) {
      setError('El motivo del ajuste debe tener al menos 10 caracteres.');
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
      const payload: AdjustmentRequest = {
        adjustmentType,
        itemId,
        locationId,
        quantity: qtyNum,
        reason: reason.trim(),
        lotId: lotId || undefined,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.adjustStock(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar ajuste de stock'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Ajuste Manual de Inventario"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-adjustment"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="adjustment-form"
            disabled={
              submitting ||
              !itemId ||
              !locationId ||
              !quantity ||
              reason.trim().length < 10 ||
              (Boolean(selectedItem?.lotTracked) && !lotId)
            }
            data-testid="submit-adjustment"
          >
            {submitting ? 'Ajustando...' : 'Registrar Ajuste'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="adjustment-error"
        >
          {error}
        </div>
      )}

      <form
        id="adjustment-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="adj-type" className="meca-warehouse-label">
            Sentido del Ajuste *
          </label>
          <MecaSelect
            id="adj-type"
            value={adjustmentType}
            onChange={(val) => setAdjustmentType(val as AdjustmentType)}
            required
            testId="select-adjustment-type"
            options={[
              {
                value: 'ADJUSTMENT_IN',
                label: 'ADJUSTMENT_IN — Entrada / Positivo (+)',
              },
              {
                value: 'ADJUSTMENT_OUT',
                label: 'ADJUSTMENT_OUT — Salida / Negativo (-)',
              },
            ]}
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="adj-item" className="meca-warehouse-label">
            Artículo *
          </label>
          <MecaSelect
            id="adj-item"
            value={itemId}
            onChange={(val) => {
              setItemId(val);
              setLotId('');
            }}
            required
            testId="select-adjustment-item"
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

        <div className="meca-warehouse-field">
          <label htmlFor="adj-loc" className="meca-warehouse-label">
            Ubicación *
          </label>
          <MecaSelect
            id="adj-loc"
            value={locationId}
            onChange={setLocationId}
            required
            testId="select-adjustment-location"
            options={[
              { value: '', label: '— Seleccione ubicación —' },
              ...locations
                .filter((l) => l.active)
                .map((loc) => ({
                  value: loc.id,
                  label: `${loc.code} — ${loc.name}`,
                })),
            ]}
          />
        </div>

        {selectedItem?.lotTracked && (
          <div className="meca-warehouse-field">
            <label htmlFor="adj-lot" className="meca-warehouse-label">
              Lote * (Artículo con trazabilidad obligatoria)
            </label>
            <MecaSelect
              id="adj-lot"
              value={lotId}
              onChange={setLotId}
              required
              testId="select-adjustment-lot"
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
          <label htmlFor="adj-qty" className="meca-warehouse-label">
            Cantidad * {selectedItem ? `(${selectedItem.unitOfMeasure})` : ''}
          </label>
          <input
            id="adj-qty"
            type="number"
            step="any"
            min="0.001"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-adjustment-quantity"
            placeholder="ej. 5"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="adj-reason" className="meca-warehouse-label">
            Motivo / Justificación * (mínimo 10 caracteres)
          </label>
          <textarea
            id="adj-reason"
            rows={2}
            minLength={10}
            maxLength={255}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            required
            className="meca-warehouse-textarea"
            data-testid="input-adjustment-reason"
            placeholder="Ejemplo: Conteo cíclico mensual con discrepancia física detectada..."
          />
          <span
            className="meca-warehouse-helper-text"
            style={{
              color:
                reason.trim().length > 0 && reason.trim().length < 10
                  ? 'var(--color-danger)'
                  : 'var(--color-text-secondary)',
            }}
          >
            {reason.trim().length}/10 caracteres mínimos requeridos.
          </span>
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="adj-notes" className="meca-warehouse-label">
            Notas Adicionales
          </label>
          <textarea
            id="adj-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-adjustment-notes"
            placeholder="Observaciones adicionales sobre el recuento o autorización..."
          />
        </div>
      </form>
    </Modal>
  );
};
