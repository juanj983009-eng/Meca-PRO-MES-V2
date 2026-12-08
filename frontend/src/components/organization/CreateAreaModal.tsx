import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, Building2, X } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import type { AreaType, Plant } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

const AREA_TYPES: AreaType[] = [
  'MECANIZADO',
  'HIDRAULICA',
  'CALIDAD',
  'ALMACEN',
  'SIG',
  'MANTENIMIENTO',
  'ACABADOS',
];

export interface CreateAreaModalProps {
  isOpen: boolean;
  plant: Plant | null;
  onClose: () => void;
  onSuccess: () => Promise<void> | void;
}

export const CreateAreaModal: React.FC<CreateAreaModalProps> = ({
  isOpen,
  plant,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [code, setCode] = useState<string>('');
  const [name, setName] = useState<string>('');
  const [areaType, setAreaType] = useState<AreaType>('MECANIZADO');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const resetForm = useCallback(() => {
    setCode('');
    setName('');
    setAreaType('MECANIZADO');
    setError(null);
  }, []);

  const handleClose = useCallback(() => {
    if (submitting) return;
    resetForm();
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, resetForm, submitting]);

  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    codeInputRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !submitting) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, submitting, handleClose]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!plant || !code.trim() || !name.trim()) {
      setError('Completa los campos obligatorios: código y nombre del área.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await adminApi.createArea(plant.id, {
        code: code.trim(),
        name: name.trim(),
        areaType,
      });
      resetForm();
      const opener = previousFocusRef.current;
      previousFocusRef.current = null;
      onClose();
      if (opener && typeof opener.focus === 'function') {
        window.setTimeout(() => {
          opener.focus();
        }, 0);
      }
      await onSuccess();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al crear área'));
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen || !plant) return null;

  return (
    <div
      className="meca-cpm-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-cpm-dialog meca-cpm-dialog--sm"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="create-area-form"
          className="meca-cpm-form-shell"
          noValidate
        >
          <header className="meca-cpm-header">
            <div className="meca-cpm-header-main">
              <div className="meca-cpm-title-row">
                <span className="meca-cpm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-cpm-title">
                  Nueva área
                </h2>
              </div>
              <p className="meca-cpm-subtitle">
                Registra un área operativa dentro de la planta seleccionada.
              </p>
            </div>

            <button
              type="button"
              className="meca-cpm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar creación de área"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-cpm-body">
            {error && (
              <div
                className="meca-cpm-error-banner"
                role="alert"
                data-testid="org-mutation-error"
              >
                <AlertTriangle
                  size={18}
                  className="meca-cpm-error-icon"
                  aria-hidden="true"
                />
                <div className="meca-cpm-error-content">
                  <p className="meca-cpm-error-title">
                    No se pudo crear el área
                  </p>
                  <p className="meca-cpm-error-message">{error}</p>
                </div>
              </div>
            )}

            <div
              className="meca-cpm-context-box"
              data-testid="area-plant-context"
            >
              <Building2 size={16} aria-hidden="true" />
              <div className="meca-cpm-context-text">
                <span className="meca-cpm-context-label">Planta destino</span>
                <strong className="meca-cpm-context-value">
                  {plant.name} ({plant.code})
                </strong>
              </div>
            </div>

            <section className="meca-cpm-group" aria-label="Datos del área">
              <div className="meca-cpm-group-head">
                <h3 className="meca-cpm-group-title">Identificación y tipo</h3>
                <span className="meca-cpm-required-badge">
                  Campos obligatorios *
                </span>
              </div>

              <div className="meca-cpm-grid">
                <div className="meca-cpm-field">
                  <label htmlFor="create-area-code" className="meca-cpm-label">
                    Código<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="create-area-code"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: ARE-01"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    disabled={submitting}
                    data-testid="area-code-input"
                    required
                  />
                </div>

                <div className="meca-cpm-field">
                  <label htmlFor="create-area-type" className="meca-cpm-label">
                    Tipo de área<span className="meca-cpm-required">*</span>
                  </label>
                  <MecaSelect
                    id="create-area-type"
                    value={areaType}
                    onChange={(val) => setAreaType(val as AreaType)}
                    disabled={submitting}
                    testId="area-type-select"
                    options={AREA_TYPES.map((t) => ({
                      value: t,
                      label: t,
                    }))}
                  />
                </div>

                <div className="meca-cpm-field meca-cpm-field--full">
                  <label htmlFor="create-area-name" className="meca-cpm-label">
                    Nombre del área<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-area-name"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Mecanizado CNC"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    disabled={submitting}
                    data-testid="area-name-input"
                    required
                  />
                </div>
              </div>
            </section>
          </div>

          <footer className="meca-cpm-footer">
            <span className="meca-cpm-footer-hint">
              Los campos marcados con * son obligatorios.
            </span>
            <div className="meca-cpm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                disabled={submitting}
                data-testid="cancel-create-area-btn"
                className="meca-cpm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={submitting}
                data-testid="submit-create-area-btn"
                className="meca-cpm-btn-confirm"
              >
                {submitting ? 'Guardando...' : 'Crear área'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
