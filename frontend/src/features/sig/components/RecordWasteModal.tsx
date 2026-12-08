import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  Area,
  Plant,
  RecordWasteRequest,
  SigWasteType,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface RecordWasteModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  wasteTypes: SigWasteType[];
  plants: Plant[];
  areas: Area[];
  onPlantChange?: (plantId: string) => void;
  companyId?: string;
}

export const RecordWasteModal: React.FC<RecordWasteModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  wasteTypes,
  plants,
  areas,
  onPlantChange,
  companyId = '',
}) => {
  const [wasteTypeId, setWasteTypeId] = useState<string>(
    wasteTypes.length > 0 ? wasteTypes[0].id : '',
  );
  const [plantId, setPlantId] = useState<string>(
    plants.length > 0 ? plants[0].id : '',
  );
  const [areaId, setAreaId] = useState<string>(
    areas.length > 0 ? areas[0].id : '',
  );
  const [quantity, setQuantity] = useState<number>(10);
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const selectedType = wasteTypes.find((w) => w.id === wasteTypeId);

  const handlePlantSelect = (e: React.ChangeEvent<HTMLSelectElement>) => {
    const pId = e.target.value;
    setPlantId(pId);
    if (onPlantChange) {
      onPlantChange(pId);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!wasteTypeId || !plantId || quantity <= 0) {
      setError(
        'Complete todos los campos obligatorios (*). La cantidad debe ser mayor a 0.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const effectiveCompanyId = companyId || selectedType?.companyId || '';
      const payload: RecordWasteRequest = {
        companyId: effectiveCompanyId,
        plantId,
        areaId: areaId || undefined,
        wasteTypeId,
        quantity,
        notes: notes.trim() || undefined,
      };

      await sigApi.recordWaste(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al registrar la generación de residuos',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Registrar Generación de Residuos"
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
            form="record-sig-waste-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-record-waste"
          >
            {submitting ? 'Guardando...' : 'Registrar Residuo'}
          </Button>
        </div>
      }
    >
      <form
        id="record-sig-waste-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="record-waste-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="waste-type-select">
            Tipo de Residuo *
          </label>
          <MecaSelect
            id="waste-type-select"
            value={wasteTypeId}
            onChange={setWasteTypeId}
            required
            testId="select-record-waste-type"
            options={[
              { value: '', label: '-- Seleccione Tipo de Residuo --' },
              ...wasteTypes
                .filter((w) => w.active)
                .map((w) => ({
                  value: w.id,
                  label: `${w.code} - ${w.name} (${w.unitOfMeasure})${w.hazardous ? ' ⚠️ PELIGROSO' : ''}`,
                })),
            ]}
          />
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="waste-plant">
              Planta de Origen *
            </label>
            <MecaSelect
              id="waste-plant"
              value={plantId}
              onChange={(val) =>
                handlePlantSelect({
                  target: { value: val },
                } as React.ChangeEvent<HTMLSelectElement>)
              }
              required
              testId="select-record-waste-plant"
              options={[
                { value: '', label: '-- Seleccione Planta --' },
                ...plants.map((p) => ({
                  value: p.id,
                  label: `${p.name} (${p.code})`,
                })),
              ]}
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="waste-area">
              Área de Generación *
            </label>
            <MecaSelect
              id="waste-area"
              value={areaId}
              onChange={setAreaId}
              required
              testId="select-record-waste-area"
              options={[
                { value: '', label: '-- Seleccione Área --' },
                ...areas.map((a) => ({
                  value: a.id,
                  label: `${a.name} (${a.code})`,
                })),
              ]}
            />
          </div>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="waste-qty">
            Cantidad Generada ({selectedType?.unitOfMeasure || 'UOM'}) *
          </label>
          <input
            id="waste-qty"
            type="number"
            step="any"
            min="0.01"
            className="meca-sig-input"
            value={quantity}
            onChange={(e) => setQuantity(Number(e.target.value))}
            required
            data-testid="input-record-waste-qty"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="waste-notes">
            Observaciones / Proceso Generador
          </label>
          <textarea
            id="waste-notes"
            className="meca-sig-textarea"
            rows={2}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Lote de procedencia, turno, contenedor utilizado..."
            data-testid="input-record-waste-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
