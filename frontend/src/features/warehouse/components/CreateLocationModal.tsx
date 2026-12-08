import React, { useEffect, useId, useRef, useState } from 'react';
import { warehouseApi } from '../../../api/warehouseApi';
import type {
  CreateStorageLocationRequest,
  Warehouse,
} from '../../../api/types';
import { MecaSelect } from '../../../components/common/MecaSelect';

interface CreateLocationModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  warehouses: Warehouse[];
}

export const CreateLocationModal: React.FC<CreateLocationModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  warehouses,
}) => {
  const [warehouseId, setWarehouseId] = useState(
    warehouses.length > 0 ? warehouses[0].id : '',
  );
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [active, setActive] = useState(true);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const effectiveWarehouseId =
    warehouseId || (warehouses.length > 0 ? warehouses[0].id : '');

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
    setActive(true);
    setError(null);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) {
      return;
    }

    setError(null);

    if (!effectiveWarehouseId) {
      setError('Debe seleccionar un almacén.');
      return;
    }
    const trimmedCode = code.trim().toUpperCase();
    const trimmedName = name.trim();
    if (!trimmedCode) {
      setError('El código de la ubicación es obligatorio.');
      return;
    }
    if (!trimmedName) {
      setError('El nombre de la ubicación es obligatorio.');
      return;
    }

    const payload: CreateStorageLocationRequest = {
      warehouseId: effectiveWarehouseId,
      code: trimmedCode,
      name: trimmedName,
      active,
    };

    try {
      setSubmitting(true);
      await warehouseApi.createLocation(payload);
      resetForm();
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : 'Error al crear la ubicación.',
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
              Nueva ubicación
            </h2>
            <p className="meca-whm-subtitle">
              Define una posición, estantería o zona dentro de un almacén
              existente.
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
                data-testid="create-location-error"
              >
                {error}
              </div>
            )}

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">
                  Almacén e identificación
                </h3>
              </div>

              <div className="meca-whm-grid">
                <div className="meca-whm-field meca-whm-field--full">
                  <label htmlFor="loc-warehouse" className="meca-whm-label">
                    Almacén <span className="meca-whm-req">*</span>
                  </label>
                  <MecaSelect
                    id="loc-warehouse"
                    value={effectiveWarehouseId}
                    onChange={setWarehouseId}
                    disabled={submitting}
                    testId="select-location-warehouse"
                    options={
                      warehouses.length === 0
                        ? [{ value: '', label: 'No hay almacenes disponibles' }]
                        : warehouses.map((w) => ({
                            value: w.id,
                            label: `${w.name} (${w.code})`,
                          }))
                    }
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="loc-code" className="meca-whm-label">
                    Código <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="loc-code"
                    type="text"
                    className="meca-whm-control meca-whm-control--code"
                    value={code}
                    onChange={(e) => setCode(e.target.value.toUpperCase())}
                    placeholder="Ej: EST-A1"
                    maxLength={32}
                    required
                    disabled={submitting}
                    data-testid="input-location-code"
                  />
                </div>

                <div className="meca-whm-field">
                  <label htmlFor="loc-name" className="meca-whm-label">
                    Nombre <span className="meca-whm-req">*</span>
                  </label>
                  <input
                    id="loc-name"
                    type="text"
                    className="meca-whm-control"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Ej: Estantería A Nivel 1"
                    maxLength={150}
                    required
                    disabled={submitting}
                    data-testid="input-location-name"
                  />
                </div>
              </div>
            </section>

            <section className="meca-whm-section">
              <div className="meca-whm-section-head">
                <h3 className="meca-whm-section-title">Estado inicial</h3>
              </div>

              <label
                htmlFor="loc-active"
                className={`meca-whm-choice-card ${active ? 'is-selected' : ''}`}
              >
                <input
                  id="loc-active"
                  type="checkbox"
                  checked={active}
                  onChange={(e) => setActive(e.target.checked)}
                  disabled={submitting}
                  data-testid="checkbox-location-active"
                />
                <span className="meca-whm-choice-text">
                  <span className="meca-whm-choice-title">
                    Ubicación activa
                  </span>
                  <span className="meca-whm-choice-desc">
                    Habilitada para recibir y almacenar inventario de inmediato.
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
                data-testid="cancel-create-location"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="meca-whm-btn meca-whm-btn--primary"
                disabled={submitting}
                data-testid="submit-create-location"
              >
                {submitting ? 'Guardando...' : 'Crear ubicación'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};
