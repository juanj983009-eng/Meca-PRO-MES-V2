import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { CreateWasteTypeRequest } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CreateWasteTypeModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  companyId?: string;
}

export const CreateWasteTypeModal: React.FC<CreateWasteTypeModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  companyId = '',
}) => {
  const [code, setCode] = useState<string>('');
  const [name, setName] = useState<string>('');
  const [unitOfMeasure, setUnitOfMeasure] = useState<string>('KG');
  const [hazardous, setHazardous] = useState<boolean>(false);
  const [active, setActive] = useState<boolean>(true);

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!code.trim() || !name.trim() || !unitOfMeasure.trim()) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: CreateWasteTypeRequest = {
        companyId,
        code: code.trim().toUpperCase(),
        name: name.trim(),
        hazardous,
        unitOfMeasure: unitOfMeasure.trim().toUpperCase(),
        active,
      };

      await sigApi.createWasteType(payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar el tipo de residuo'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Nuevo Tipo de Residuo (Catálogo)"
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
            form="create-sig-waste-type-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-create-waste-type"
          >
            {submitting ? 'Guardando...' : 'Crear Tipo de Residuo'}
          </Button>
        </div>
      }
    >
      <form
        id="create-sig-waste-type-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="create-waste-type-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="waste-type-code">
              Código Único *
            </label>
            <input
              id="waste-type-code"
              type="text"
              className="meca-sig-input"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="Ej: RES-VIR-01"
              required
              data-testid="input-waste-type-code"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="waste-type-name">
              Nombre / Descripción *
            </label>
            <input
              id="waste-type-name"
              type="text"
              className="meca-sig-input"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Ej: Virutas y rebabas metálicas de acero"
              required
              data-testid="input-waste-type-name"
            />
          </div>
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="waste-type-uom">
              Unidad de Medida *
            </label>
            <input
              id="waste-type-uom"
              type="text"
              className="meca-sig-input"
              value={unitOfMeasure}
              onChange={(e) => setUnitOfMeasure(e.target.value)}
              placeholder="KG, L, M3, TON, UND..."
              required
              data-testid="input-waste-type-uom"
            />
          </div>

          <div className="meca-sig-field" style={{ justifyContent: 'center' }}>
            <label
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
                cursor: 'pointer',
                marginTop: '1.25rem',
              }}
            >
              <input
                type="checkbox"
                checked={hazardous}
                onChange={(e) => setHazardous(e.target.checked)}
                data-testid="checkbox-waste-hazardous"
              />
              <span className="meca-sig-label" style={{ margin: 0 }}>
                ¿Es Residuo Peligroso (HAZMAT)?
              </span>
            </label>
          </div>
        </div>

        <div style={{ marginTop: '0.5rem' }}>
          <label
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              cursor: 'pointer',
            }}
          >
            <input
              type="checkbox"
              checked={active}
              onChange={(e) => setActive(e.target.checked)}
              data-testid="checkbox-waste-active"
            />
            <span style={{ fontSize: '0.875rem' }}>
              Tipo de residuo Activo en catálogo
            </span>
          </label>
        </div>
      </form>
    </Modal>
  );
};
