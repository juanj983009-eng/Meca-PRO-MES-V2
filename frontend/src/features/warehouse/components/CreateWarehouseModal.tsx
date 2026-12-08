import React, { useEffect, useId, useRef, useState } from 'react';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  CreateWarehouseRequest,
  Plant,
  WarehouseType,
} from '../../../api/types';
import { WAREHOUSE_TYPE_LABELS } from '../warehouse.types';
import { MecaSelect } from '../../../components/common/MecaSelect';

interface CreateWarehouseModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  plants: Plant[];
}

export const CreateWarehouseModal: React.FC<CreateWarehouseModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  plants,
}) => {
  const [plantId, setPlantId] = useState(plants.length > 0 ? plants[0].id : '');
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [warehouseType, setWarehouseType] = useState<WarehouseType>('GENERAL');
  const [active, setActive] = useState(true);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const effectivePlantId = plantId || (plants.length > 0 ? plants[0].id : '');

  useEffect(() => {
    if (!isOpen) {
      return;
    }

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    const focusTimer = window.setTimeout(() => {
      codeInputRef.current?.focus();
    }, 0);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !submitting) {
        event.preventDefault();
        setError(null);
        onClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
      if (
        previousFocusRef.current &&
        typeof previousFocusRef.current.focus === 'function'
      ) {
        previousFocusRef.current.focus();
      }
    };
  }, [isOpen, onClose, submitting]);

  if (!isOpen) {
    return null;
  }

  const handleClose = () => {
    if (submitting) {
      return;
    }
    setError(null);
    onClose();
  };

  const resetForm = () => {
    setCode('');
    setName('');
    setWarehouseType('GENERAL');
    setActive(true);
    setError(null);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) {
      return;
    }

    setError(null);

    if (!effectivePlantId) {
      setError('Debe seleccionar una planta.');
      return;
    }
    const trimmedCode = code.trim().toUpperCase();
    const trimmedName = name.trim();
    if (!trimmedCode) {
      setError('El código del almacén es obligatorio.');
      return;
    }
    if (!trimmedName) {
      setError('El nombre del almacén es obligatorio.');
      return;
    }

    const payload: CreateWarehouseRequest = {
      plantId: effectivePlantId,
      code: trimmedCode,
      name: trimmedName,
      warehouseType,
      active,
    };

    try {
      setSubmitting(true);
      await warehouseApi.createWarehouse(payload);
      resetForm();
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : 'Error al crear el almacén.',
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="meca-whm-backdrop"
      role="presentation"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-whm-dialog meca-whm-dialog--compact"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
      >
        <div className="meca-whm-header">
          <div className="meca-whm-title-wrap">
            <span className="meca-whm-eyebrow">
              <span className="meca-whm-dot" aria-hidden="true" />
              Almacén
            </span>
            <h2 id={titleId} className="meca-whm-title">
              Nuevo almacén
            </h2>
            <p className="meca-whm-subtitle">
              Crea un almacén físico o lógico asociado a una planta operativa.
            </p>
          </div>
          <button
            type="button"
            className="meca-whm-close"
            onClick={handleClose}
            disabled={submitting}
            aria-label="Cerrar modal"
          >
            <svg
              width="16"
              height="16"
              viewBox="0 0 16 16"
              fill="none"
              aria-hidden="true"
            >
              <path
                d="M4 4L12 12M12 4L4 12"
                stroke="currentColor"
                strokeWidth="1.75"
                strokeLinecap="round"
              />
            </svg>
          </button>
        </div>

        <form onSubmit={handleSubmit} className="meca-whm-form" noValidate>
          <div className="meca-whm-body">
            {error && (
              <div
                className="meca-whm-error"
                role="alert"
                data-testid="create-warehouse-error"
              >
                {error}
              </div>
            )}

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">
                  Planta y clasificación
                </h3>
              </div>

              <div className="meca-whm-grid">
                <div className="meca-whm-field meca-whm-field--full">
                  <label htmlFor="wh-plant" className="meca-whm-label">
                    Planta <span className="meca-whm-req">*</span>
                  </label>
                  <MecaSelect
                    id="wh-plant"
                    value={effectivePlantId}
                    onChange={setPlantId}
                    disabled={submitting}
                    testId="select-warehouse-plant"
                    options={
                      plants.length === 0
                        ? [{ value: '', label: 'No hay plantas disponibles' }]
                        : plants.map((p) => ({
                            value: p.id,
                            label: `${p.name} (${p.code})`,
                          }))
                    }
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="wh-code" className="meca-whm-label">
                    Código <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="wh-code"
                    type="text"
                    className="meca-whm-control meca-whm-control--code"
                    value={code}
                    onChange={(e) => setCode(e.target.value.toUpperCase())}
                    placeholder="Ej: ALM-MP"
                    maxLength={32}
                    required
                    disabled={submitting}
                    data-testid="input-warehouse-code"
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="wh-type" className="meca-whm-label">
                    Tipo de almacén <span className="meca-whm-req">*</span>
                  </label>
                  <MecaSelect
                    id="wh-type"
                    value={warehouseType}
                    onChange={(val) => setWarehouseType(val as WarehouseType)}
                    disabled={submitting}
                    testId="select-warehouse-type"
                    options={Object.entries(WAREHOUSE_TYPE_LABELS).map(
                      ([val, label]) => ({
                        value: val,
                        label,
                      }),
                    )}
                  />
                </div>

                <div className="meca-whm-field meca-whm-field--full">
                  <label htmlFor="wh-name" className="meca-whm-label">
                    Nombre <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    id="wh-name"
                    type="text"
                    className="meca-whm-control"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Ej: Almacén de Materia Prima"
                    maxLength={150}
                    required
                    disabled={submitting}
                    data-testid="input-warehouse-name"
                  />
                </div>
              </div>
            </section>

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">Estado inicial</h3>
              </div>

              <label
                htmlFor="wh-active"
                className={`meca-whm-choice-card ${active ? 'is-selected' : ''}`}
              >
                <input
                  id="wh-active"
                  type="checkbox"
                  checked={active}
                  onChange={(e) => setActive(e.target.checked)}
                  disabled={submitting}
                  data-testid="checkbox-warehouse-active"
                />
                <span className="meca-whm-choice-text">
                  <span className="meca-whm-choice-title">Almacén activo</span>
                  <span className="meca-whm-choice-desc">
                    Habilitado para crear ubicaciones y recibir inventario de
                    inmediato.
                  </span>
                </span>
              </label>
            </section>
          </div>

          <div className="meca-whm-footer">
            <span className="meca-whm-footer-note">* Campos obligatorios</span>
            <div className="meca-whm-footer-actions">
              <button
                type="button"
                className="meca-whm-btn meca-whm-btn--secondary"
                onClick={handleClose}
                disabled={submitting}
                data-testid="cancel-create-warehouse"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="meca-whm-btn meca-whm-btn--primary"
                disabled={submitting}
                data-testid="submit-create-warehouse"
              >
                {submitting ? 'Guardando...' : 'Crear almacén'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};
