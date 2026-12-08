import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  DeliverPpeRequest,
  Item,
  SigPpeDefinition,
  StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface DeliverPpeModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  definitions: SigPpeDefinition[];
  locations: StorageLocation[];
  companyId?: string;
  warehouseItems?: Item[];
}

export const DeliverPpeModal: React.FC<DeliverPpeModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  definitions,
  locations,
  companyId = '',
  warehouseItems = [],
}) => {
  const [ppeDefinitionId, setPpeDefinitionId] = useState<string>(
    definitions.length > 0 ? definitions[0].id : '',
  );
  const [workerId, setWorkerId] = useState<string>('');
  const [sourceLocationId, setSourceLocationId] = useState<string>(
    locations.length > 0 ? locations[0].id : '',
  );
  const [quantity, setQuantity] = useState<number>(1);
  const [lotId, setLotId] = useState<string>('');
  const [expiresAt, setExpiresAt] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedDef = definitions.find((d) => d.id === ppeDefinitionId);

  // Auto-fill expiration if replacementDays is defined
  const handleDefinitionChange = (defId: string) => {
    setPpeDefinitionId(defId);
    const def = definitions.find((d) => d.id === defId);
    if (def?.replacementDays) {
      const expDate = new Date(
        Date.now() + def.replacementDays * 24 * 3600 * 1000,
      );
      setExpiresAt(expDate.toISOString().slice(0, 10));
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (
      !ppeDefinitionId ||
      !workerId.trim() ||
      !sourceLocationId ||
      quantity < 1
    ) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const effectiveCompanyId = companyId || selectedDef?.companyId || '';
      const payload: DeliverPpeRequest = {
        companyId: effectiveCompanyId,
        ppeDefinitionId,
        workerId: workerId.trim(),
        sourceLocationId,
        quantity,
        lotId: lotId.trim() || undefined,
        expiresAt: expiresAt ? `${expiresAt}T23:59:59Z` : undefined,
        notes: notes.trim() || undefined,
      };

      await sigApi.deliverPpe(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al registrar entrega de EPP. Verifique stock en la ubicación de origen seleccionada.',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  const getDefLabel = (def: SigPpeDefinition) => {
    const item = warehouseItems.find((i) => i.id === def.itemId);
    return item
      ? `${item.code} - ${item.name}`
      : `EPP (${def.itemId.slice(0, 8)})`;
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Entrega de EPP a Trabajador"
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
            Cancelar
          </Button>
          <Button
            type="submit"
            form="deliver-sig-ppe-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-deliver-ppe"
          >
            {submitting ? 'Despachando...' : 'Confirmar Entrega'}
          </Button>
        </div>
      }
    >
      <form
        id="deliver-sig-ppe-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="deliver-ppe-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="deliver-def">
            Tipo de EPP a Entregar *
          </label>
          <MecaSelect
            id="deliver-def"
            value={ppeDefinitionId}
            onChange={handleDefinitionChange}
            required
            testId="select-deliver-ppe-def"
            options={[
              { value: '', label: '-- Seleccione Tipo de EPP --' },
              ...definitions
                .filter((d) => d.active)
                .map((d) => ({
                  value: d.id,
                  label: getDefLabel(d),
                })),
            ]}
          />
          {selectedDef && (
            <span className="meca-sig-helper-text">
              Artículo de almacén asociado: <code>{selectedDef.itemId}</code>
              {selectedDef.replacementDays
                ? ` | Reemplazo cada ${selectedDef.replacementDays} días`
                : ''}
            </span>
          )}
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="deliver-worker">
            Trabajador Receptor (ID o UUID) *
          </label>
          <input
            id="deliver-worker"
            type="text"
            className="meca-sig-input"
            value={workerId}
            onChange={(e) => setWorkerId(e.target.value)}
            placeholder="Identificador del trabajador que asume la custodia"
            required
            data-testid="input-deliver-worker"
          />
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="deliver-loc">
              Ubicación de Salida (Almacén) *
            </label>
            <MecaSelect
              id="deliver-loc"
              value={sourceLocationId}
              onChange={setSourceLocationId}
              required
              testId="select-deliver-location"
              options={[
                { value: '', label: '-- Seleccione Ubicación --' },
                ...locations.map((loc) => ({
                  value: loc.id,
                  label: `${loc.code} (${loc.name})`,
                })),
              ]}
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="deliver-qty">
              Cantidad Entregada *
            </label>
            <input
              id="deliver-qty"
              type="number"
              min="1"
              className="meca-sig-input"
              value={quantity}
              onChange={(e) => setQuantity(Number(e.target.value))}
              required
              data-testid="input-deliver-qty"
            />
          </div>
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="deliver-lot">
              Lote de Fabricación (Opcional)
            </label>
            <input
              id="deliver-lot"
              type="text"
              className="meca-sig-input"
              value={lotId}
              onChange={(e) => setLotId(e.target.value)}
              placeholder="Número o UUID de lote"
              data-testid="input-deliver-lot"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="deliver-expires">
              Fecha de Vencimiento / Inspección
            </label>
            <MecaDatePicker
              id="deliver-expires"
              value={expiresAt}
              onChange={setExpiresAt}
              testId="input-deliver-expires"
            />
          </div>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="deliver-notes">
            Observaciones de la Entrega
          </label>
          <textarea
            id="deliver-notes"
            className="meca-sig-textarea"
            rows={2}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Talla, ajuste, condición o recomendaciones particulares..."
            data-testid="input-deliver-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
