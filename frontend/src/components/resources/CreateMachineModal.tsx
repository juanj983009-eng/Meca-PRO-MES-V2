import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

export interface CreateMachineModalProps {
  isOpen: boolean;
  companyIds: string[];
  onClose: () => void;
  onSuccess: () => Promise<void> | void;
}

export const CreateMachineModal: React.FC<CreateMachineModalProps> = ({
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
  const [machineType, setMachineType] = useState<string>('');
  const [manufacturer, setManufacturer] = useState<string>('');
  const [model, setModel] = useState<string>('');
  const [serialNumber, setSerialNumber] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const effectiveCompanyId = companyId || companyIds[0] || '';

  const resetForm = useCallback(() => {
    setCompanyId('');
    setCode('');
    setName('');
    setMachineType('');
    setManufacturer('');
    setModel('');
    setSerialNumber('');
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
      !machineType.trim()
    ) {
      setError('Completa los campos obligatorios: código, nombre y tipo.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await adminApi.createMachine({
        companyId: effectiveCompanyId,
        code: code.trim(),
        name: name.trim(),
        machineType: machineType.trim(),
        manufacturer: manufacturer.trim() || undefined,
        model: model.trim() || undefined,
        serialNumber: serialNumber.trim() || undefined,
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
      setError(formatApiErrorMessage(err, 'Error al crear máquina'));
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div
      className="meca-tmm-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-cmm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="create-machine-form"
          className="meca-tmm-form-shell"
        >
          <header className="meca-tmm-header">
            <div className="meca-tmm-header-main">
              <div className="meca-tmm-title-row">
                <span className="meca-tmm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-tmm-title">
                  Nueva máquina
                </h2>
              </div>
              <p className="meca-cmm-subtitle">
                Registra una máquina operativa dentro de tu alcance autorizado.
              </p>
            </div>

            <button
              type="button"
              className="meca-tmm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar creación de máquina"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-tmm-body">
            {error && (
              <div
                className="meca-tmm-error-banner"
                role="alert"
                data-testid="resources-mutation-error"
              >
                <AlertTriangle
                  size={18}
                  className="meca-tmm-error-icon"
                  aria-hidden="true"
                />
                <div className="meca-tmm-error-content">
                  <p className="meca-tmm-error-title">
                    No se pudo crear la máquina
                  </p>
                  <p className="meca-tmm-error-message">{error}</p>
                </div>
              </div>
            )}

            <section
              className="meca-cmm-group"
              aria-label="Identificación obligatoria"
            >
              <div className="meca-cmm-group-head">
                <h3 className="meca-cmm-group-title">Identificación</h3>
                <span className="meca-tmm-required-badge">
                  Campos obligatorios *
                </span>
              </div>

              <div className="meca-cmm-grid">
                {companyIds.length > 1 && (
                  <div className="meca-cmm-field meca-cmm-field--full">
                    <label
                      htmlFor="create-machine-company"
                      className="meca-cmm-label"
                    >
                      Empresa<span className="meca-cmm-required">*</span>
                    </label>
                    <MecaSelect
                      id="create-machine-company"
                      value={effectiveCompanyId}
                      onChange={setCompanyId}
                      disabled={submitting}
                      testId="machine-company-select"
                      options={companyIds.map((cid) => ({
                        value: cid,
                        label: `Empresa ${cid}`,
                      }))}
                    />
                  </div>
                )}

                <div className="meca-cmm-field">
                  <label
                    htmlFor="create-machine-code"
                    className="meca-cmm-label"
                  >
                    Código<span className="meca-cmm-required">*</span>
                  </label>
                  <input
                    ref={codeInputRef}
                    id="create-machine-code"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: CNC-01"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-code-input"
                    required
                  />
                </div>

                <div className="meca-cmm-field">
                  <label
                    htmlFor="create-machine-type"
                    className="meca-cmm-label"
                  >
                    Tipo<span className="meca-cmm-required">*</span>
                  </label>
                  <input
                    id="create-machine-type"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: TORNO_CNC"
                    value={machineType}
                    onChange={(e) => setMachineType(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-type-input"
                    required
                  />
                </div>

                <div className="meca-cmm-field meca-cmm-field--full">
                  <label
                    htmlFor="create-machine-name"
                    className="meca-cmm-label"
                  >
                    Nombre de la máquina
                    <span className="meca-cmm-required">*</span>
                  </label>
                  <input
                    id="create-machine-name"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: Torno CNC Haas ST-20"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-name-input"
                    required
                  />
                </div>
              </div>
            </section>

            <section
              className="meca-cmm-group meca-cmm-group--optional"
              aria-label="Especificaciones técnicas opcionales"
            >
              <div className="meca-cmm-group-head">
                <h3 className="meca-cmm-group-title">
                  Especificaciones técnicas (opcional)
                </h3>
              </div>

              <div className="meca-cmm-grid">
                <div className="meca-cmm-field">
                  <label
                    htmlFor="create-machine-manufacturer"
                    className="meca-cmm-label"
                  >
                    Fabricante
                  </label>
                  <input
                    id="create-machine-manufacturer"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: Haas"
                    value={manufacturer}
                    onChange={(e) => setManufacturer(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-manufacturer-input"
                  />
                </div>

                <div className="meca-cmm-field">
                  <label
                    htmlFor="create-machine-model"
                    className="meca-cmm-label"
                  >
                    Modelo
                  </label>
                  <input
                    id="create-machine-model"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: VF-2YT"
                    value={model}
                    onChange={(e) => setModel(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-model-input"
                  />
                </div>

                <div className="meca-cmm-field meca-cmm-field--full">
                  <label
                    htmlFor="create-machine-serial"
                    className="meca-cmm-label"
                  >
                    Número de serie
                  </label>
                  <input
                    id="create-machine-serial"
                    type="text"
                    className="meca-cmm-input"
                    placeholder="Ej: SN-2026-001"
                    value={serialNumber}
                    onChange={(e) => setSerialNumber(e.target.value)}
                    disabled={submitting}
                    data-testid="machine-serial-input"
                  />
                </div>
              </div>
            </section>
          </div>

          <footer className="meca-tmm-footer">
            <span className="meca-tmm-footer-hint">
              Los campos marcados con * son obligatorios.
            </span>
            <div className="meca-tmm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                disabled={submitting}
                data-testid="cancel-create-machine-btn"
                className="meca-tmm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={submitting}
                data-testid="submit-create-machine-btn"
                className="meca-tmm-btn-confirm"
              >
                {submitting ? 'Guardando...' : 'Crear máquina'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
