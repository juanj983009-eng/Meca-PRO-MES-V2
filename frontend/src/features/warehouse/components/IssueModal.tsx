import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  IssueRequest,
  Item,
  Lot,
  StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface IssueModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  items: Item[];
  locations: StorageLocation[];
  lots: Lot[];
}

export const IssueModal: React.FC<IssueModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  items,
  locations,
  lots,
}) => {
  const [itemId, setItemId] = useState<string>('');
  const [sourceLocationId, setSourceLocationId] = useState<string>('');
  const [lotId, setLotId] = useState<string>('');
  const [quantity, setQuantity] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedItem = items.find((i) => i.id === itemId);
  const relevantLots = lots.filter((l) => l.itemId === itemId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemId || !sourceLocationId || !quantity) {
      setError('Complete todos los campos obligatorios.');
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
      const payload: IssueRequest = {
        itemId,
        sourceLocationId,
        quantity: qtyNum,
        lotId: lotId || undefined,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.issueStock(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al registrar despacho'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Despacho de Materiales / Salida de Stock"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-issue"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="issue-form"
            disabled={
              submitting ||
              !itemId ||
              !sourceLocationId ||
              !quantity ||
              (Boolean(selectedItem?.lotTracked) && !lotId)
            }
            data-testid="submit-issue"
          >
            {submitting ? 'Despachando...' : 'Registrar Despacho'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="issue-error"
        >
          {error}
        </div>
      )}

      <form
        id="issue-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="issue-item" className="meca-warehouse-label">
            Artículo *
          </label>
          <MecaSelect
            id="issue-item"
            value={itemId}
            onChange={(val) => {
              setItemId(val);
              setLotId('');
            }}
            required
            testId="select-issue-item"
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
          <label htmlFor="issue-source-loc" className="meca-warehouse-label">
            Ubicación Origen *
          </label>
          <MecaSelect
            id="issue-source-loc"
            value={sourceLocationId}
            onChange={setSourceLocationId}
            required
            testId="select-issue-source"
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
            <label htmlFor="issue-lot" className="meca-warehouse-label">
              Lote * (Artículo con trazabilidad obligatoria)
            </label>
            <MecaSelect
              id="issue-lot"
              value={lotId}
              onChange={setLotId}
              required
              testId="select-issue-lot"
              options={[
                { value: '', label: '— Seleccione un lote —' },
                ...relevantLots.map((lot) => ({
                  value: lot.id,
                  label: `${lot.lotNumber}${lot.supplierLot ? ` (Prov: ${lot.supplierLot})` : ''}`,
                })),
              ]}
            />
            {relevantLots.length === 0 && (
              <span
                className="meca-warehouse-helper-text"
                style={{ color: 'var(--color-warning)' }}
              >
                No hay lotes registrados para este artículo.
              </span>
            )}
          </div>
        )}

        <div className="meca-warehouse-field">
          <label htmlFor="issue-qty" className="meca-warehouse-label">
            Cantidad a Despachar *{' '}
            {selectedItem ? `(${selectedItem.unitOfMeasure})` : ''}
          </label>
          <input
            id="issue-qty"
            type="number"
            step="any"
            min="0.001"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-issue-quantity"
            placeholder="ej. 15"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="issue-notes" className="meca-warehouse-label">
            Notas / Referencia de Despacho
          </label>
          <textarea
            id="issue-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-issue-notes"
            placeholder="Destino interno, orden de entrega, etc..."
          />
        </div>
      </form>
    </Modal>
  );
};
