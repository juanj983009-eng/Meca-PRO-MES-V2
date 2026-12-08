import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { AlertTriangle, X } from 'lucide-react';
import {
  adminApi,
  type CapabilityCatalogItem,
  type ResourceCapabilities,
} from '../../api/adminApi';
import type { Machine } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface MachineCapabilitiesModalProps {
  isOpen: boolean;
  machine: Machine | null;
  onClose: () => void;
  onSuccess: (result: ResourceCapabilities) => void;
}

export const MachineCapabilitiesModal: React.FC<
  MachineCapabilitiesModalProps
> = ({ isOpen, machine, onClose, onSuccess }) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [catalogState, setCatalogState] = useState<{
    resolvedKey: string | null;
    capabilities: CapabilityCatalogItem[];
    error: string | null;
  }>({
    resolvedKey: null,
    capabilities: [],
    error: null,
  });
  const [retryCount, setRetryCount] = useState(0);
  const [selectedCodes, setSelectedCodes] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const activeKey = isOpen && machine ? `${machine.id}:${retryCount}` : null;
  const loading = Boolean(activeKey && catalogState.resolvedKey !== activeKey);
  const capabilities = useMemo(
    () => (loading ? [] : catalogState.capabilities),
    [loading, catalogState.capabilities],
  );
  const loadError = loading ? null : catalogState.error;

  const handleClose = useCallback(() => {
    if (saving) return;
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    setCatalogState((prev) => ({ ...prev, resolvedKey: null }));
    setSelectedCodes([]);
    setSaveError(null);
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, saving]);

  const handleRetry = useCallback(() => {
    setSaveError(null);
    setRetryCount((c) => c + 1);
  }, []);

  useEffect(() => {
    if (!activeKey || !machine) {
      return;
    }

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    closeIconRef.current?.focus();

    let cancelled = false;

    adminApi
      .getAdminCapabilities()
      .then((caps) => {
        if (!cancelled) {
          setCatalogState({
            resolvedKey: activeKey,
            capabilities: Array.isArray(caps) ? caps : [],
            error: null,
          });
          setSelectedCodes([]);
          setSaveError(null);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setCatalogState({
            resolvedKey: activeKey,
            capabilities: [],
            error: formatApiErrorMessage(
              err,
              'Error al cargar catálogo de capacidades',
            ),
          });
        }
      });

    return () => {
      cancelled = true;
    };
  }, [activeKey, machine]);

  useEffect(() => {
    if (!isOpen) return;

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, saving, handleClose]);

  const handleToggle = (code: string) => {
    setSaveError(null);
    setSelectedCodes((prev) =>
      prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code],
    );
  };

  const handleSave = async () => {
    if (!machine || loading || Boolean(loadError)) return;
    setSaving(true);
    setSaveError(null);
    try {
      const res = await adminApi.assignMachineCapabilities(
        machine.id,
        selectedCodes,
      );
      const opener = previousFocusRef.current;
      previousFocusRef.current = null;
      setCatalogState((prev) => ({ ...prev, resolvedKey: null }));
      setSelectedCodes([]);
      onClose();
      if (opener && typeof opener.focus === 'function') {
        window.setTimeout(() => {
          opener.focus();
        }, 0);
      }
      onSuccess(res);
    } catch (err: unknown) {
      setSaveError(
        formatApiErrorMessage(err, 'Error al asignar capacidades a la máquina'),
      );
    } finally {
      setSaving(false);
    }
  };

  if (!isOpen || !machine) {
    return null;
  }

  const activeError = loadError || saveError;

  return (
    <div
      className="meca-mhm-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-mcm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <div
          data-testid="machine-capabilities-panel"
          style={{
            display: 'flex',
            flexDirection: 'column',
            flex: '1 1 auto',
            minHeight: 0,
          }}
        >
          <header className="meca-mhm-header">
            <div className="meca-mhm-header-main">
              <div className="meca-mhm-title-row">
                <span className="meca-mhm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-mhm-title">
                  Capacidades de máquina
                </h2>
              </div>
              <div className="meca-mhm-machine-bar">
                <span className="meca-mhm-machine-code">{machine.code}</span>
                <span className="meca-mhm-machine-name">{machine.name}</span>
                {!loading && !loadError && (
                  <span className="meca-mhm-count-pill">
                    {selectedCodes.length} seleccionadas
                  </span>
                )}
              </div>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-mhm-close-icon"
              onClick={handleClose}
              disabled={saving}
              aria-label="Cerrar capacidades de máquina"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div
            className="meca-mhm-body"
            style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
          >
            {loading && (
              <div
                className="meca-mhm-state-box"
                role="status"
                aria-live="polite"
                data-testid="machine-capabilities-loading"
              >
                <p className="meca-mhm-state-title">
                  Cargando catálogo de capacidades...
                </p>
                <p className="meca-mhm-state-desc">
                  Consultando las capacidades disponibles para asignar a{' '}
                  {machine.code}.
                </p>
              </div>
            )}

            {!loading && activeError && (
              <div
                className="meca-tmm-error-banner"
                role="alert"
                data-testid="machine-capabilities-error"
              >
                <AlertTriangle
                  size={18}
                  className="meca-tmm-error-icon"
                  aria-hidden="true"
                />
                <div className="meca-tmm-error-content">
                  <p className="meca-tmm-error-title">
                    {loadError
                      ? 'No se pudo cargar el catálogo de capacidades'
                      : 'No se pudieron guardar las capacidades'}
                  </p>
                  <p className="meca-tmm-error-message">{activeError}</p>
                  {loadError && (
                    <div style={{ marginTop: '6px' }}>
                      <button
                        type="button"
                        className="meca-mhm-page-btn"
                        onClick={handleRetry}
                      >
                        Reintentar
                      </button>
                    </div>
                  )}
                </div>
              </div>
            )}

            {!loading && !loadError && capabilities.length === 0 && (
              <div
                className="meca-mhm-state-box"
                data-testid="machine-capabilities-empty"
              >
                <p className="meca-mhm-state-title">
                  Sin capacidades en el catálogo
                </p>
                <p className="meca-mhm-state-desc">
                  No hay capacidades registradas en el catálogo.
                </p>
              </div>
            )}

            {!loading && !loadError && capabilities.length > 0 && (
              <>
                <p className="meca-mcm-note">
                  Selecciona las capacidades operativas que se asignarán a{' '}
                  <strong>{machine.code}</strong> al guardar.
                </p>
                <div className="meca-mcm-list">
                  {capabilities.map((cap) => {
                    const isChecked = selectedCodes.includes(cap.code);
                    return (
                      <label
                        key={cap.id}
                        className={`meca-mcm-item${isChecked ? ' meca-mcm-item--selected' : ''}`}
                      >
                        <input
                          type="checkbox"
                          className="meca-mcm-checkbox"
                          checked={isChecked}
                          disabled={saving}
                          onChange={() => handleToggle(cap.code)}
                          data-testid={`machine-cap-checkbox-${cap.code}`}
                        />
                        <span className="meca-mcm-item-text">
                          <span className="meca-mcm-item-name">{cap.name}</span>
                          <span className="meca-mcm-item-code">{cap.code}</span>
                          {cap.description && (
                            <span className="meca-mcm-item-desc">
                              {cap.description}
                            </span>
                          )}
                        </span>
                      </label>
                    );
                  })}
                </div>
              </>
            )}
          </div>

          <footer className="meca-tmm-footer">
            <span className="meca-tmm-footer-hint">
              Los cambios se aplican al pulsar «Guardar capacidades».
            </span>
            <div className="meca-tmm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                disabled={saving}
                className="meca-tmm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="button"
                disabled={
                  saving ||
                  loading ||
                  Boolean(loadError) ||
                  capabilities.length === 0
                }
                onClick={() => void handleSave()}
                data-testid="save-machine-capabilities-btn"
                className="meca-tmm-btn-confirm"
              >
                {saving ? 'Guardando...' : 'Guardar capacidades'}
              </button>
            </div>
          </footer>
        </div>
      </div>
    </div>
  );
};
