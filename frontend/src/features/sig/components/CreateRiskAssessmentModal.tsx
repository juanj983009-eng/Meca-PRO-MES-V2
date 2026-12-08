import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  Area,
  CreateRiskAssessmentRequest,
  Plant,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CreateRiskAssessmentModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  plants: Plant[];
  areas: Area[];
  companyId?: string;
  onPlantChange?: (plantId: string) => void;
}

export const CreateRiskAssessmentModal: React.FC<
  CreateRiskAssessmentModalProps
> = ({
  isOpen,
  onClose,
  onSuccess,
  plants,
  areas,
  companyId,
  onPlantChange,
}) => {
  const [plantId, setPlantId] = useState<string>(
    plants.length > 0 ? plants[0].id : '',
  );
  const [areaId, setAreaId] = useState<string>(
    areas.length > 0 ? areas[0].id : '',
  );
  const [code, setCode] = useState<string>('');
  const [name, setName] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handlePlantSelect = (e: React.ChangeEvent<HTMLSelectElement>) => {
    const pId = e.target.value;
    setPlantId(pId);
    if (onPlantChange) {
      onPlantChange(pId);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!plantId || !code.trim() || !name.trim()) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const selectedPlant = plants.find((p) => p.id === plantId);
      const effectiveCompanyId = companyId || selectedPlant?.companyId || '';
      if (!effectiveCompanyId) {
        setError(
          'No se pudo determinar la empresa asociada a la planta seleccionada.',
        );
        setSubmitting(false);
        return;
      }

      const payload: CreateRiskAssessmentRequest = {
        companyId: effectiveCompanyId,
        plantId,
        areaId: areaId || undefined,
        code: code.trim(),
        name: name.trim(),
      };

      await sigApi.createRiskAssessment(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al crear la matriz IPERC'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Nueva Matriz IPERC (Borrador v1)"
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
            form="create-sig-iperc-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-create-iperc"
          >
            {submitting ? 'Creando...' : 'Crear Borrador'}
          </Button>
        </div>
      }
    >
      <form
        id="create-sig-iperc-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="create-iperc-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="iperc-plant">
              Planta *
            </label>
            <MecaSelect
              id="iperc-plant"
              value={plantId}
              onChange={(val) =>
                handlePlantSelect({
                  target: { value: val },
                } as React.ChangeEvent<HTMLSelectElement>)
              }
              required
              testId="select-iperc-plant"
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
            <label className="meca-sig-label" htmlFor="iperc-area">
              Área *
            </label>
            <MecaSelect
              id="iperc-area"
              value={areaId}
              onChange={setAreaId}
              required
              testId="select-iperc-area"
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
          <label className="meca-sig-label" htmlFor="iperc-code">
            Código de la Matriz *
          </label>
          <input
            id="iperc-code"
            type="text"
            className="meca-sig-input"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            placeholder="Ej: IPERC-PLA01-MEC-2026"
            required
            data-testid="input-iperc-code"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="iperc-name">
            Nombre / Denominación de la Matriz *
          </label>
          <input
            id="iperc-name"
            type="text"
            className="meca-sig-input"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Ej: Matriz IPERC - Taller de Maquinado y Prensas 2026"
            required
            data-testid="input-iperc-name"
          />
        </div>
      </form>
    </Modal>
  );
};
