import React, { useEffect, useId, useRef, useState } from 'react';
import { warehouseApi } from '../../../api/warehouseApi';
import type { CreateItemRequest, ItemType } from '../../../api/types';
import { ITEM_TYPE_LABELS } from '../warehouse.types';
import { MecaSelect } from '../../../components/common/MecaSelect';

interface CreateItemModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
}

export const CreateItemModal: React.FC<CreateItemModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
}) => {
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [itemType, setItemType] = useState<ItemType>('RAW_MATERIAL');
  const [unitOfMeasure, setUnitOfMeasure] = useState('UND');
  const [lotTracked, setLotTracked] = useState(false);
  const [minStock, setMinStock] = useState('0');
  const [active, setActive] = useState(true);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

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
    setDescription('');
    setItemType('RAW_MATERIAL');
    setUnitOfMeasure('UND');
    setLotTracked(false);
    setMinStock('0');
    setActive(true);
    setError(null);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) {
      return;
    }

    setError(null);

    const trimmedCode = code.trim().toUpperCase();
    const trimmedName = name.trim();
    const trimmedUom = unitOfMeasure.trim().toUpperCase();
    const parsedMinStock = Number(minStock);

    if (!trimmedCode) {
      setError('El código del artículo es obligatorio.');
      return;
    }
    if (!trimmedName) {
      setError('El nombre del artículo es obligatorio.');
      return;
    }
    if (!trimmedUom) {
      setError('La unidad de medida es obligatoria.');
      return;
    }
    if (Number.isNaN(parsedMinStock) || parsedMinStock < 0) {
      setError('El stock mínimo debe ser un número mayor o igual a cero.');
      return;
    }

    const payload: CreateItemRequest = {
      code: trimmedCode,
      name: trimmedName,
      description: description.trim() || undefined,
      itemType,
      unitOfMeasure: trimmedUom,
      lotTracked,
      minStock: parsedMinStock,
      active: Boolean(active),
    };

    try {
      setSubmitting(true);
      await warehouseApi.createItem(payload);
      resetForm();
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : 'Error al crear el artículo.',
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
        className="meca-whm-dialog"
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
              Nuevo artículo
            </h2>
            <p className="meca-whm-subtitle">
              Registra un material, componente o producto en el maestro de
              inventario.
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
                data-testid="create-item-error"
              >
                {error}
              </div>
            )}

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">
                  Identificación y clasificación
                </h3>
              </div>

              <div className="meca-whm-grid">
                <div className="meca-whm-field">
                  <label htmlFor="item-code" className="meca-whm-label">
                    Código <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="item-code"
                    type="text"
                    className="meca-whm-control meca-whm-control--code"
                    value={code}
                    onChange={(e) => setCode(e.target.value.toUpperCase())}
                    placeholder="Ej: MAT-001"
                    maxLength={32}
                    required
                    disabled={submitting}
                    data-testid="input-item-code"
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="item-type" className="meca-whm-label">
                    Tipo de artículo <span className="meca-whm-req">*</span>
                  </label>
                  <MecaSelect
                    id="item-type"
                    value={itemType}
                    onChange={(val) => setItemType(val as ItemType)}
                    disabled={submitting}
                    testId="select-item-type"
                    options={Object.entries(ITEM_TYPE_LABELS).map(
                      ([val, label]) => ({
                        value: val,
                        label,
                      }),
                    )}
                  />
                </div>

                <div className="meca-whm-field meca-whm-field--full">
                  <label htmlFor="item-name" className="meca-whm-label">
                    Nombre <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    id="item-name"
                    type="text"
                    className="meca-whm-control"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Ej: Barra de acero AISI 1045"
                    maxLength={150}
                    required
                    disabled={submitting}
                    data-testid="input-item-name"
                  />
                </div>

                <div className="meca-whm-field meca-whm-field--full">
                  <label htmlFor="item-description" className="meca-whm-label">
                    Descripción <span className="meca-whm-opt">(Opcional)</span>
                  </label>
                  <textarea
                    id="item-description"
                    className="meca-whm-control meca-whm-textarea"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="Especificaciones técnicas o detalles adicionales..."
                    maxLength={255}
                    rows={2}
                    disabled={submitting}
                    data-testid="input-item-description"
                  />
                </div>
              </div>
            </section>

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">Unidades y stock</h3>
              </div>

              <div className="meca-whm-grid">
                <div className="meca-whm-field">
                  <label htmlFor="item-uom" className="meca-whm-label">
                    Unidad de medida <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    id="item-uom"
                    type="text"
                    className="meca-whm-control meca-whm-control--code"
                    value={unitOfMeasure}
                    onChange={(e) =>
                      setUnitOfMeasure(e.target.value.toUpperCase())
                    }
                    placeholder="Ej: KG, UND, MT"
                    maxLength={16}
                    required
                    disabled={submitting}
                    data-testid="input-item-uom"
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="item-min-stock" className="meca-whm-label">
                    Stock mínimo
                  </label>
                  <input
                    id="item-min-stock"
                    type="number"
                    min="0"
                    step="0.01"
                    className="meca-whm-control"
                    value={minStock}
                    onChange={(e) => setMinStock(e.target.value)}
                    disabled={submitting}
                    data-testid="input-item-min-stock"
                  />
                </div>
              </div>
            </section>

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">
                  Seguimiento y estado inicial
                </h3>
              </div>

              <label
                htmlFor="item-lot-tracked"
                className={`meca-whm-choice-card ${lotTracked ? 'is-selected' : ''}`}
              >
                <input
                  id="item-lot-tracked"
                  type="checkbox"
                  checked={lotTracked}
                  onChange={(e) => setLotTracked(e.target.checked)}
                  disabled={submitting}
                  data-testid="checkbox-item-lot-tracked"
                />
                <span className="meca-whm-choice-text">
                  <span className="meca-whm-choice-title">
                    Requiere seguimiento por lote
                  </span>
                  <span className="meca-whm-choice-desc">
                    Exige código de lote en recepciones, traslados y consumos de
                    planta.
                  </span>
                </span>
              </label>

              <div className="meca-whm-field">
                <span className="meca-whm-label">
                  Estado inicial <span className="meca-whm-req">*</span>
                </span>
                <div className="meca-whm-radio-group">
                  <label
                    className={`meca-whm-choice-card ${active ? 'is-selected' : ''}`}
                  >
                    <input
                      type="radio"
                      name="item-active"
                      checked={active === true}
                      onChange={() => setActive(true)}
                      disabled={submitting}
                      data-testid="radio-item-active-true"
                    />
                    <span className="meca-whm-choice-text">
                      <span className="meca-whm-choice-title">Activo</span>
                      <span className="meca-whm-choice-desc">
                        Disponible para movimientos y órdenes.
                      </span>
                    </span>
                  </label>
                  <label
                    className={`meca-whm-choice-card ${!active ? 'is-selected' : ''}`}
                  >
                    <input
                      type="radio"
                      name="item-active"
                      checked={active === false}
                      onChange={() => setActive(false)}
                      disabled={submitting}
                      data-testid="radio-item-active-false"
                    />
                    <span className="meca-whm-choice-text">
                      <span className="meca-whm-choice-title">Inactivo</span>
                      <span className="meca-whm-choice-desc">
                        Registrado sin habilitarlo en operación.
                      </span>
                    </span>
                  </label>
                </div>
              </div>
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
                data-testid="cancel-create-item"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="meca-whm-btn meca-whm-btn--primary"
                disabled={submitting}
                data-testid="submit-create-item"
              >
                {submitting ? 'Guardando...' : 'Crear artículo'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};
