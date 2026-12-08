import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { AlertTriangle, Check, Cpu, Search, X } from 'lucide-react';
import {
  adminApi,
  type CapabilityCatalogItem,
  type ResourceCapabilities,
} from '../../api/adminApi';
import type { Workstation } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface WorkstationCapabilitiesModalProps {
  isOpen: boolean;
  workstation: Workstation | null;
  capabilities: CapabilityCatalogItem[];
  loadingCatalog: boolean;
  catalogError: string | null;
  canEdit: boolean;
  onClose: () => void;
  onSuccess: (result: ResourceCapabilities) => void;
}

export const WorkstationCapabilitiesModal: React.FC<
  WorkstationCapabilitiesModalProps
> = ({
  isOpen,
  workstation,
  capabilities,
  loadingCatalog,
  catalogError,
  canEdit,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [assignedState, setAssignedState] = useState<{
    resolvedKey: string | null;
    error: string | null;
  }>({
    resolvedKey: null,
    error: null,
  });
  const [retryCount, setRetryCount] = useState(0);
  const [selectedCodes, setSelectedCodes] = useState<string[]>([]);
  const [search, setSearch] = useState<string>('');
  const [saving, setSaving] = useState<boolean>(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const activeKey =
    isOpen && workstation ? `${workstation.id}:${retryCount}` : null;
  const loadingAssigned = Boolean(
    activeKey && assignedState.resolvedKey !== activeKey,
  );
  const assignedError = loadingAssigned ? null : assignedState.error;

  const sortedCapabilities = useMemo(
    () =>
      [...capabilities].sort((a, b) =>
        a.name.localeCompare(b.name, 'es', { sensitivity: 'base' }),
      ),
    [capabilities],
  );

  const filteredCapabilities = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return sortedCapabilities;
    return sortedCapabilities.filter(
      (cap) =>
        cap.name.toLowerCase().includes(q) ||
        cap.code.toLowerCase().includes(q) ||
        (cap.description ? cap.description.toLowerCase().includes(q) : false),
    );
  }, [sortedCapabilities, search]);

  const handleClose = useCallback(() => {
    if (saving) return;
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    setAssignedState({ resolvedKey: null, error: null });
    setSelectedCodes([]);
    setSearch('');
    setSaveError(null);
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, saving]);

  const handleRetryAssigned = useCallback(() => {
    setSaveError(null);
    setRetryCount((c) => c + 1);
  }, []);

  useEffect(() => {
    if (!activeKey || !workstation) return;

    let cancelled = false;

    adminApi
      .getWorkstationCapabilities(workstation.id)
      .then((res) => {
        if (!cancelled) {
          setAssignedState({ resolvedKey: activeKey, error: null });
          setSelectedCodes(
            Array.isArray(res?.capabilityCodes) ? res.capabilityCodes : [],
          );
          setSaveError(null);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setAssignedState({
            resolvedKey: activeKey,
            error: formatApiErrorMessage(
              err,
              'No se pudieron cargar las capacidades actuales de la estación.',
            ),
          });
          setSelectedCodes([]);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [activeKey, workstation]);

  useEffect(() => {
    if (!isOpen || !workstation) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    const focusTimer = window.setTimeout(() => {
      if (searchInputRef.current) {
        searchInputRef.current.focus();
      } else {
        closeIconRef.current?.focus();
      }
    }, 0);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, workstation, saving, handleClose]);

  const handleToggle = (code: string) => {
    if (!canEdit || saving || loadingAssigned || Boolean(assignedError)) return;
    setSaveError(null);
    setSelectedCodes((prev) =>
      prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code],
    );
  };

  const handleSave = async () => {
    if (
      !workstation ||
      !canEdit ||
      saving ||
      loadingCatalog ||
      catalogError ||
      loadingAssigned ||
      assignedError
    ) {
      return;
    }
    setSaving(true);
    setSaveError(null);
    try {
      const res = await adminApi.assignWorkstationCapabilities(
        workstation.id,
        selectedCodes,
      );
      const opener = previousFocusRef.current;
      previousFocusRef.current = null;
      setSelectedCodes([]);
      setSearch('');
      onClose();
      if (opener && typeof opener.focus === 'function') {
        window.setTimeout(() => {
          opener.focus();
        }, 0);
      }
      onSuccess(res);
    } catch (err: unknown) {
      setSaveError(
        formatApiErrorMessage(
          err,
          'Error al asignar capacidades a la estación',
        ),
      );
    } finally {
      setSaving(false);
    }
  };

  if (!isOpen || !workstation) return null;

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
        data-testid="ws-capabilities-panel"
      >
        <div className="meca-cpm-form-shell">
          <header className="meca-cpm-header">
            <div className="meca-cpm-header-main">
              <div className="meca-cpm-title-row">
                <span className="meca-cpm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-cpm-title">
                  Capacidades de estación
                </h2>
              </div>
              <p className="meca-cpm-subtitle">
                Asignar capacidades a {workstation.name} ({workstation.code})
              </p>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-cpm-close-icon"
              onClick={handleClose}
              disabled={saving}
              aria-label="Cerrar capacidades de estación"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-cpm-body">
            {saveError && (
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
                    No se pudieron guardar las capacidades
                  </p>
                  <p className="meca-cpm-error-message">{saveError}</p>
                </div>
              </div>
            )}

            <div
              className="meca-cpm-context-box"
              data-testid="ws-caps-target-context"
            >
              <Cpu size={16} aria-hidden="true" />
              <div className="meca-cpm-context-text">
                <span className="meca-cpm-context-label">
                  {canEdit
                    ? 'Los cambios se guardan al confirmar'
                    : 'Modo de solo lectura'}
                </span>
                <strong className="meca-cpm-context-value">
                  {workstation.name} ({workstation.code}) · Tipo:{' '}
                  {workstation.workstationType}
                </strong>
              </div>
            </div>

            {(loadingCatalog || loadingAssigned) && (
              <div
                className="meca-org-empty-state"
                role="status"
                aria-live="polite"
                data-testid="ws-caps-loading"
              >
                <p className="meca-org-empty-title">
                  {loadingCatalog
                    ? 'Cargando catálogo de capacidades...'
                    : 'Cargando capacidades actuales de la estación...'}
                </p>
              </div>
            )}

            {!loadingCatalog && catalogError && (
              <div className="meca-org-error-state" role="alert">
                <p className="meca-org-error-msg">{catalogError}</p>
              </div>
            )}

            {!loadingCatalog &&
              !catalogError &&
              !loadingAssigned &&
              assignedError && (
                <div
                  className="meca-org-error-state"
                  role="alert"
                  data-testid="ws-caps-load-error"
                >
                  <p className="meca-org-error-title">
                    No se pudieron cargar las capacidades asignadas
                  </p>
                  <p className="meca-org-error-msg">{assignedError}</p>
                  <div>
                    <button
                      type="button"
                      className="meca-org-btn meca-org-btn--sm"
                      onClick={handleRetryAssigned}
                      data-testid="ws-caps-retry-btn"
                    >
                      Reintentar
                    </button>
                  </div>
                </div>
              )}

            {!loadingCatalog &&
              !catalogError &&
              !loadingAssigned &&
              !assignedError &&
              capabilities.length === 0 && (
                <div
                  className="meca-org-empty-state"
                  data-testid="ws-caps-empty"
                >
                  <p className="meca-org-empty-title">Catálogo vacío</p>
                  <p className="meca-org-empty-msg">
                    No hay capacidades registradas en el catálogo.
                  </p>
                </div>
              )}

            {!loadingCatalog &&
              !catalogError &&
              !loadingAssigned &&
              !assignedError &&
              capabilities.length > 0 && (
                <section
                  className="meca-cpm-group"
                  aria-label="Catálogo de capacidades"
                >
                  <div className="meca-cpm-group-head">
                    <h3 className="meca-cpm-group-title">
                      Capacidades disponibles ({capabilities.length})
                    </h3>
                    <span className="meca-cpm-required-badge">
                      {selectedCodes.length} seleccionada(s)
                    </span>
                  </div>

                  <div className="meca-org-ws-search-wrap">
                    <Search
                      size={14}
                      className="meca-org-ws-search-icon"
                      aria-hidden="true"
                    />
                    <input
                      ref={searchInputRef}
                      type="search"
                      className="meca-cpm-input meca-org-ws-search-input"
                      placeholder="Buscar capacidad por nombre o código..."
                      aria-label="Buscar capacidad por nombre o código"
                      value={search}
                      onChange={(e) => setSearch(e.target.value)}
                      data-testid="ws-caps-search-input"
                    />
                    {search && (
                      <button
                        type="button"
                        className="meca-org-ws-search-clear"
                        onClick={() => setSearch('')}
                        aria-label="Limpiar búsqueda de capacidades"
                        data-testid="ws-caps-search-clear"
                      >
                        <X size={13} aria-hidden="true" />
                      </button>
                    )}
                  </div>

                  {filteredCapabilities.length === 0 ? (
                    <div
                      className="meca-org-empty-state"
                      data-testid="ws-caps-search-empty"
                    >
                      <p className="meca-org-empty-title">Sin coincidencias</p>
                      <p className="meca-org-empty-msg">
                        No hay capacidades que coincidan con «{search.trim()}».
                      </p>
                      <button
                        type="button"
                        className="meca-org-btn meca-org-btn--sm"
                        onClick={() => setSearch('')}
                      >
                        Limpiar búsqueda
                      </button>
                    </div>
                  ) : (
                    <div className="meca-org-caps-list">
                      {filteredCapabilities.map((cap) => {
                        const checked = selectedCodes.includes(cap.code);
                        return (
                          <label
                            key={cap.id}
                            className={`meca-org-cap-option ${checked ? 'is-selected' : ''} ${!canEdit ? 'is-readonly' : ''}`}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              disabled={!canEdit || saving}
                              onChange={() => handleToggle(cap.code)}
                              data-testid={`ws-cap-checkbox-${cap.code}`}
                            />
                            <span className="meca-org-cap-info">
                              <span className="meca-org-cap-head">
                                <span className="meca-org-cap-name">
                                  {cap.name}
                                </span>
                                <span className="meca-org-code meca-org-code--secondary">
                                  {cap.code}
                                </span>
                              </span>
                              {cap.description && (
                                <span className="meca-org-cap-desc">
                                  {cap.description}
                                </span>
                              )}
                            </span>
                            {checked && (
                              <span className="meca-org-cap-selected-tag">
                                <Check size={12} aria-hidden="true" />
                                <span>Seleccionada</span>
                              </span>
                            )}
                          </label>
                        );
                      })}
                    </div>
                  )}
                </section>
              )}
          </div>

          <footer className="meca-cpm-footer">
            <span className="meca-cpm-footer-hint">
              {canEdit
                ? 'Las capacidades seleccionadas reemplazarán la asignación al guardar.'
                : 'Solo lectura: no cuentas con permiso para editar capacidades.'}
            </span>
            <div className="meca-cpm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                disabled={saving}
                data-testid="cancel-ws-capabilities-btn"
                className="meca-cpm-btn-cancel"
              >
                {canEdit ? 'Cancelar' : 'Cerrar'}
              </button>
              {canEdit && (
                <button
                  type="button"
                  disabled={
                    saving ||
                    loadingCatalog ||
                    Boolean(catalogError) ||
                    loadingAssigned ||
                    Boolean(assignedError)
                  }
                  onClick={() => void handleSave()}
                  data-testid="save-ws-capabilities-btn"
                  className="meca-cpm-btn-confirm"
                >
                  {saving ? 'Guardando...' : 'Guardar capacidades'}
                </button>
              )}
            </div>
          </footer>
        </div>
      </div>
    </div>
  );
};
