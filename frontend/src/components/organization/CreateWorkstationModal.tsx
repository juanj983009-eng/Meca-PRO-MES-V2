import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, Layers, X } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import type { Area, Plant, WorkstationType } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

const WORKSTATION_TYPES: WorkstationType[] = [
  'MAQUINA',
  'BANCO',
  'INSPECCION',
  'ENSAMBLE',
  'ALMACEN',
];

export interface CreateWorkstationModalProps {
  isOpen: boolean;
  plant: Plant | null;
  area: Area | null;
  onClose: () => void;
  onSuccess: () => Promise<void> | void;
}

export const CreateWorkstationModal: React.FC<CreateWorkstationModalProps> = ({
  isOpen,
  plant,
  area,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [code, setCode] = useState<string>('');
  const [name, setName] = useState<string>('');
  const [workstationType, setWorkstationType] =
    useState<WorkstationType>('MAQUINA');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const resetForm = useCallback(() => {
    setCode('');
    setName('');
    setWorkstationType('MAQUINA');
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
    if (!area || !code.trim() || !name.trim()) {
      setError(
        'Completa los campos obligatorios: código y nombre de la estación.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await adminApi.createWorkstation({
        areaId: area.id,
        code: code.trim(),
        name: name.trim(),
        workstationType,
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
      setError(
        formatApiErrorMessage(err, 'Error al crear estación de trabajo'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen || !area) return null;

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
          data-testid="create-workstation-form"
          className="meca-cpm-form-shell"
          noValidate
        >
          <header className="meca-cpm-header">
            <div className="meca-cpm-header-main">
              <div className="meca-cpm-title-row">
                <span className="meca-cpm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-cpm-title">
                  Nueva estación
                </h2>
              </div>
              <p className="meca-cpm-subtitle">
                Registra una estación de trabajo dentro del área seleccionada.
              </p>
            </div>

            <button
              type="button"
              className="meca-cpm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar creación de estación"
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
                    No se pudo crear la estación
                  </p>
                  <p className="meca-cpm-error-message">{error}</p>
                </div>
              </div>
            )}

            <div
              className="meca-cpm-context-box"
              data-testid="workstation-target-context"
            >
              <Layers size={16} aria-hidden="true" />
              <div className="meca-cpm-context-text">
                <span className="meca-cpm-context-label">
                  {plant
                    ? `Planta: ${plant.name} (${plant.code})`
                    : 'Área destino'}
                </span>
                <strong className="meca-cpm-context-value">
                  Área: {area.name} ({area.code})
                </strong>
              </div>
            </div>

            <section
              className="meca-cpm-group"
              aria-label="Datos de la estación"
            >
              <div className="meca-cpm-group-head">
                <h3 className="meca-cpm-group-title">Identificación y tipo</h3>
                <span className="meca-cpm-required-badge">
                  Campos obligatorios *
                </span>
              </div>

              <div className="meca-cpm-grid">
                <div className="meca-cpm-field">
                  <label htmlFor="create-ws-code" className="meca-cpm-label">
                    Código<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="create-ws-code"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: EST-01"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    disabled={submitting}
                    data-testid="workstation-code-input"
                    required
                  />
                </div>

                <div className="meca-cpm-field">
                  <label htmlFor="create-ws-type" className="meca-cpm-label">
                    Tipo de estación<span className="meca-cpm-required">*</span>
                  </label>
                  <MecaSelect
                    id="create-ws-type"
                    value={workstationType}
                    onChange={(val) =>
                      setWorkstationType(val as WorkstationType)
                    }
                    disabled={submitting}
                    testId="workstation-type-select"
                    options={WORKSTATION_TYPES.map((t) => ({
                      value: t,
                      label: t,
                    }))}
                  />
                </div>

                <div className="meca-cpm-field meca-cpm-field--full">
                  <label htmlFor="create-ws-name" className="meca-cpm-label">
                    Nombre de la estación
                    <span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-ws-name"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Torno CNC 01"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    disabled={submitting}
                    data-testid="workstation-name-input"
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
                data-testid="cancel-create-workstation-btn"
                className="meca-cpm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={submitting}
                data-testid="submit-create-workstation-btn"
                className="meca-cpm-btn-confirm"
              >
                {submitting ? 'Guardando...' : 'Crear estación'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
