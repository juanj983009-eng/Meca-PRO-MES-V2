import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

export interface CreateShiftModalProps {
  isOpen: boolean;
  companyIds: string[];
  onClose: () => void;
  onSuccess: () => Promise<void> | void;
}

export const CreateShiftModal: React.FC<CreateShiftModalProps> = ({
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
  const [startTime, setStartTime] = useState<string>('06:00');
  const [endTime, setEndTime] = useState<string>('14:00');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const effectiveCompanyId = companyId || companyIds[0] || '';

  const resetForm = useCallback(() => {
    setCompanyId('');
    setCode('');
    setName('');
    setStartTime('06:00');
    setEndTime('14:00');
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
    if (
      !effectiveCompanyId ||
      !code.trim() ||
      !name.trim() ||
      !startTime.trim() ||
      !endTime.trim()
    ) {
      setError(
        'Completa los campos obligatorios: código, nombre y horario del turno.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await adminApi.createShift({
        companyId: effectiveCompanyId,
        code: code.trim(),
        name: name.trim(),
        startTime,
        endTime,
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
      setError(formatApiErrorMessage(err, 'Error al crear turno'));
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
        className="meca-cpm-dialog meca-cpm-dialog--sm"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="create-shift-form"
          className="meca-cpm-form-shell"
          noValidate
        >
          <header className="meca-cpm-header">
            <div className="meca-cpm-header-main">
              <div className="meca-cpm-title-row">
                <span className="meca-cpm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-cpm-title">
                  Nuevo turno
                </h2>
              </div>
              <p className="meca-cpm-subtitle">
                Define un turno operativo y su horario de referencia para la
                empresa.
              </p>
            </div>

            <button
              type="button"
              className="meca-cpm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar creación de turno"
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
                    No se pudo crear el turno
                  </p>
                  <p className="meca-cpm-error-message">{error}</p>
                </div>
              </div>
            )}

            <section
              className="meca-cpm-group"
              aria-label="Identificación del turno"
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
                      htmlFor="create-shift-company"
                      className="meca-cpm-label"
                    >
                      Empresa<span className="meca-cpm-required">*</span>
                    </label>
                    <MecaSelect
                      id="create-shift-company"
                      value={effectiveCompanyId}
                      onChange={setCompanyId}
                      disabled={submitting}
                      testId="shift-company-select"
                      options={companyIds.map((cid) => ({
                        value: cid,
                        label: `Empresa ${cid}`,
                      }))}
                    />
                  </div>
                )}

                <div className="meca-cpm-field">
                  <label htmlFor="create-shift-code" className="meca-cpm-label">
                    Código<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="create-shift-code"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: T2"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    disabled={submitting}
                    data-testid="shift-code-input"
                    required
                  />
                </div>

                <div className="meca-cpm-field">
                  <label htmlFor="create-shift-name" className="meca-cpm-label">
                    Nombre del turno<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-shift-name"
                    type="text"
                    className="meca-cpm-input"
                    placeholder="Ej: Turno Tarde"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    disabled={submitting}
                    data-testid="shift-name-input"
                    required
                  />
                </div>
              </div>
            </section>

            <section className="meca-cpm-group" aria-label="Horario del turno">
              <div className="meca-cpm-group-head">
                <h3 className="meca-cpm-group-title">Horario</h3>
              </div>

              <div className="meca-cpm-grid">
                <div className="meca-cpm-field">
                  <label
                    htmlFor="create-shift-start"
                    className="meca-cpm-label"
                  >
                    Hora de inicio<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-shift-start"
                    type="time"
                    className="meca-cpm-input"
                    value={startTime}
                    onChange={(e) => setStartTime(e.target.value)}
                    disabled={submitting}
                    data-testid="shift-start-input"
                    required
                  />
                </div>

                <div className="meca-cpm-field">
                  <label htmlFor="create-shift-end" className="meca-cpm-label">
                    Hora de fin<span className="meca-cpm-required">*</span>
                  </label>
                  <input
                    id="create-shift-end"
                    type="time"
                    className="meca-cpm-input"
                    value={endTime}
                    onChange={(e) => setEndTime(e.target.value)}
                    disabled={submitting}
                    data-testid="shift-end-input"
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
                data-testid="cancel-create-shift-btn"
                className="meca-cpm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={submitting}
                data-testid="submit-create-shift-btn"
                className="meca-cpm-btn-confirm"
              >
                {submitting ? 'Guardando...' : 'Crear turno'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
