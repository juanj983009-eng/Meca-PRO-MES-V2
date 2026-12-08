import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  Item,
  Lot,
  ProductionConsumptionRequest,
  StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ProductionConsumptionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  items: Item[];
  locations: StorageLocation[];
  lots: Lot[];
}

export const ProductionConsumptionModal: React.FC<
  ProductionConsumptionModalProps
> = ({ isOpen, onClose, onSuccess, items, locations, lots }) => {
  const [hpId, setHpId] = useState<string>('');
  const [itemId, setItemId] = useState<string>('');
  const [sourceLocationId, setSourceLocationId] = useState<string>('');
  const [lotId, setLotId] = useState<string>('');
  const [quantity, setQuantity] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const uuidRegex =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

  // Allowed item types for consumption: RAW_MATERIAL, COMPONENT, WIP, CONSUMABLE
  const consumableItems = items.filter(
    (i) =>
      i.active &&
      (i.itemType === 'RAW_MATERIAL' ||
        i.itemType === 'COMPONENT' ||
        i.itemType === 'WIP' ||
        i.itemType === 'CONSUMABLE'),
  );

  const selectedItem = items.find((i) => i.id === itemId);
  const relevantLots = lots.filter((l) => l.itemId === itemId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!hpId.trim() || !itemId || !sourceLocationId || !quantity) {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    if (!uuidRegex.test(hpId.trim())) {
      setError(
        'El identificador de Hoja de Proceso (HP) debe tener formato UUID válido.',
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
      const payload: ProductionConsumptionRequest = {
        hpId: hpId.trim(),
        itemId,
        sourceLocationId,
        quantity: qtyNum,
        lotId: lotId || undefined,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.consumeForProduction(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar consumo de producción'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Consumo de Material para Producción (HP)"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-prod-consumption"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="prod-consumption-form"
            disabled={
              submitting ||
              !hpId.trim() ||
              !itemId ||
              !sourceLocationId ||
              !quantity ||
              (Boolean(selectedItem?.lotTracked) && !lotId)
            }
            data-testid="submit-prod-consumption"
          >
            {submitting ? 'Consumiendo...' : 'Registrar Consumo'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="prod-consumption-error"
        >
          {error}
        </div>
      )}

      <form
        id="prod-consumption-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="prod-cons-hp-id" className="meca-warehouse-label">
            ID de Hoja de Proceso (HP ID) *
          </label>
          <input
            id="prod-cons-hp-id"
            type="text"
            value={hpId}
            onChange={(e) => setHpId(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-prod-consumption-hp-id"
            placeholder="ej. f47ac10b-58cc-4372-a567-0e02b2c3d479"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="prod-cons-item" className="meca-warehouse-label">
            Artículo / Material a Consumir *
          </label>
          <MecaSelect
            id="prod-cons-item"
            value={itemId}
            onChange={(val) => {
              setItemId(val);
              setLotId('');
            }}
            required
            testId="select-prod-consumption-item"
            options={[
              { value: '', label: '— Seleccione un artículo —' },
              ...consumableItems.map((i) => ({
                value: i.id,
                label: `${i.code} — ${i.name} (${i.unitOfMeasure})`,
              })),
            ]}
          />
        </div>

        <div className="meca-warehouse-field">
          <label
            htmlFor="prod-cons-source-loc"
            className="meca-warehouse-label"
          >
            Ubicación Origen *
          </label>
          <MecaSelect
            id="prod-cons-source-loc"
            value={sourceLocationId}
            onChange={setSourceLocationId}
            required
            testId="select-prod-consumption-source"
            options={[
              { value: '', label: '— Seleccione ubicación origen —' },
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
            <label htmlFor="prod-cons-lot" className="meca-warehouse-label">
              Lote * (Artículo con trazabilidad obligatoria)
            </label>
            <MecaSelect
              id="prod-cons-lot"
              value={lotId}
              onChange={setLotId}
              required
              testId="select-prod-consumption-lot"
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
          <label htmlFor="prod-cons-qty" className="meca-warehouse-label">
            Cantidad a Consumir *{' '}
            {selectedItem ? `(${selectedItem.unitOfMeasure})` : ''}
          </label>
          <input
            id="prod-cons-qty"
            type="number"
            step="any"
            min="0.001"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-prod-consumption-quantity"
            placeholder="ej. 8"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="prod-cons-notes" className="meca-warehouse-label">
            Notas
          </label>
          <textarea
            id="prod-cons-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-prod-consumption-notes"
            placeholder="Observaciones de consumo en línea de producción..."
          />
        </div>
      </form>
    </Modal>
  );
};
