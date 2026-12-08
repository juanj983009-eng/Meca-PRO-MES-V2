import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import type { Plant } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

export interface CreatePlantModalProps {
  isOpen: boolean;
  companyIds: string[];
  onClose: () => void;
  onSuccess: (created: Plant) => Promise<void> | void;
}

export const CreatePlantModal: React.FC<CreatePlantModalProps> = ({
  isOpen,
  companyIds,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const codeInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [companyId, setCompanyId] = useState<string>('');
  const [code, setCode] = useState<string>('');
  const [name, setName] = useState<string>('');
  const [location, setLocation] = useState<string>('');
  const [description, setDescription] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const effectiveCompanyId = companyId || companyIds[0] || '';

  const resetForm = useCallback(() => {
    setCompanyId('');
    setCode('');
    setName('');
    setLocation('');
    setDescription('');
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
    if (!effectiveCompanyId || !code.trim() || !name.trim()) {
      setError(
        'Completa los campos obligatorios: código y nombre de la planta.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const created = await adminApi.createPlant({
        companyId: effectiveCompanyId,
        code: code.trim(),
        name: name.trim(),
        location: location.trim() || undefined,
        description: description.trim() || undefined,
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
      await onSuccess(created);
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al crear planta'));
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen) return null;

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
        className="meca-cpm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="create-plant-form"
          className="meca-cpm-form-shell"
        >
          <header className="meca-cpm-header">
            <div className="meca-cpm-header-main">
              <div className="meca-cpm-title-row">
                <span className="meca-cpm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-cpm-title">
                  Nueva planta
                </h2>
              </div>
              <p className="meca-cpm-subtitle">
                Registra una planta productiva dentro de tu alcance autorizado.
              </p>
            </div>

            <button
              type="button"
              className="meca-cpm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar creación de planta"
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
                    No se pudo crear la planta
                  </p>
                  <p className="meca-cpm-error-message">{error}</p>
                </div>
              </div>
            )}

            <section
              className="meca-cpm-group"
              aria-label="Identificación obligatoria"
            >
              <div className="meca-cpm-group-head">
                <h3 className="meca-cpm-group-title">Identificación</h3>
                <span className="meca-cpm-required-badge">
                  Campos obligatorios *
                </span>
              </div>

              <div className="meca-cpm-grid">
                {companyIds.length > 1 && (
                  <div className="meca-cpm-field meca-cpm-field--full">
                    <label
                      htmlFor="create-plant-company"
                      className="meca-cpm-label"
                    >
                      Empresa<span className="meca-cpm-required">*</span>
                    </label>
                    <MecaSelect
                      id="create-plant-company"
                      value={effectiveCompanyId}
                      onChange={setCompanyId}
                      disabled={submitting}
                      testId="plant-company-select"
                      options={companyIds.map((cid) => ({
                        value: cid,
                        label: `Empresa ${cid}`,
                      }))}
                    />
                  </div>
                )}

                <div className="meca-cpm-field">
                  <label htmlFor="create-plant-code" className="meca-cpm-label">
                    Código<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="create-plant-code"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: PL-05"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    disabled={submitting}
                    data-testid="plant-code-input"
                    required
                  />
                </div>

                <div className="meca-cpm-field">
                  <label htmlFor="create-plant-name" className="meca-cpm-label">
                    Nombre de la planta
                    <span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-plant-name"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Planta Norte"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    disabled={submitting}
                    data-testid="plant-name-input"
                    required
                  />
                </div>
              </div>
            </section>

            <section
              className="meca-cpm-group meca-cpm-group--optional"
              aria-label="Detalles adicionales opcionales"
            >
              <div className="meca-cpm-group-head">
                <h3 className="meca-cpm-group-title">
                  Detalles adicionales (opcional)
                </h3>
              </div>

              <div className="meca-cpm-grid">
                <div className="meca-cpm-field">
                  <label
                    htmlFor="create-plant-location"
                    className="meca-cpm-label"
                  >
                    Ubicación
                  </label>
                  <input
                    id="create-plant-location"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Zona Industrial Norte"
                    value={location}
                    onChange={(e) => setLocation(e.target.value)}
                    disabled={submitting}
                    data-testid="plant-location-input"
                  />
                </div>

                <div className="meca-cpm-field">
                  <label
                    htmlFor="create-plant-description"
                    className="meca-cpm-label"
                  >
                    Descripción
                  </label>
                  <input
                    id="create-plant-description"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Mecanizado y ensamble"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    disabled={submitting}
                    data-testid="plant-description-input"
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
                data-testid="cancel-create-plant-btn"
                className="meca-cpm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={submitting}
                data-testid="submit-create-plant-btn"
                className="meca-cpm-btn-confirm"
              >
                {submitting ? 'Guardando...' : 'Crear planta'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
