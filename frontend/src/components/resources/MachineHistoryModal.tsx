import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { resourcesApi } from '../../api/resources';
import type { Machine, MachineAssignmentHistoryItem } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

const HISTORY_PAGE_SIZE = 8;

interface MachineHistoryModalProps {
  isOpen: boolean;
  machine: Machine | null;
  onClose: () => void;
}

function formatHistoryDate(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString('es-ES', {
    dateStyle: 'short',
    timeStyle: 'short',
  });
}

export const MachineHistoryModal: React.FC<MachineHistoryModalProps> = ({
  isOpen,
  machine,
  onClose,
}) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [state, setState] = useState<{
    resolvedKey: string | null;
    history: MachineAssignmentHistoryItem[];
    error: string | null;
  }>({
    resolvedKey: null,
    history: [],
    error: null,
  });
  const [retryCount, setRetryCount] = useState(0);
  const [page, setPage] = useState(1);

  const activeKey = isOpen && machine ? `${machine.id}:${retryCount}` : null;
  const loading = Boolean(activeKey && state.resolvedKey !== activeKey);
  const history = useMemo(
    () => (loading ? [] : state.history),
    [loading, state.history],
  );
  const error = loading ? null : state.error;

  const handleClose = useCallback(() => {
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    setState((prev) => ({ ...prev, resolvedKey: null }));
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose]);

  const loadHistory = useCallback(() => {
    setRetryCount((c) => c + 1);
  }, []);

  useEffect(() => {
    if (!activeKey || !machine) {
      return;
    }

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    closeIconRef.current?.focus();

    let cancelled = false;

    resourcesApi
      .getMachine(machine.id)
      .then((detail) => {
        if (!cancelled) {
          setState({
            resolvedKey: activeKey,
            history: Array.isArray(detail.history) ? detail.history : [],
            error: null,
          });
          setPage(1);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setState({
            resolvedKey: activeKey,
            history: [],
            error: formatApiErrorMessage(
              err,
              'Error al cargar historial de traslados',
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
      if (event.key === 'Escape') {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, handleClose]);

  const totalPages = Math.max(1, Math.ceil(history.length / HISTORY_PAGE_SIZE));
  const safePage = Math.min(page, totalPages);

  const visibleHistory = useMemo(() => {
    const start = (safePage - 1) * HISTORY_PAGE_SIZE;
    return history.slice(start, start + HISTORY_PAGE_SIZE);
  }, [history, safePage]);

  if (!isOpen || !machine) {
    return null;
  }

  const startIndex = (safePage - 1) * HISTORY_PAGE_SIZE + 1;
  const endIndex = Math.min(safePage * HISTORY_PAGE_SIZE, history.length);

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
        className="meca-mhm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <div
          data-testid="machine-history-modal"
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
                  Historial de traslados
                </h2>
              </div>
              <div className="meca-mhm-machine-bar">
                <span className="meca-mhm-machine-code">{machine.code}</span>
                <span className="meca-mhm-machine-name">{machine.name}</span>
                {!loading && !error && history.length > 0 && (
                  <span className="meca-mhm-count-pill">
                    {history.length}{' '}
                    {history.length === 1 ? 'registro' : 'registros'}
                  </span>
                )}
              </div>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-mhm-close-icon"
              onClick={handleClose}
              aria-label="Cerrar historial de traslados"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-mhm-body">
            {loading && (
              <div
                className="meca-mhm-state-box"
                role="status"
                aria-live="polite"
              >
                <p className="meca-mhm-state-title">
                  Cargando historial de traslados...
                </p>
                <p className="meca-mhm-state-desc">
                  Consultando las asignaciones registradas para esta máquina.
                </p>
              </div>
            )}

            {!loading && error && (
              <div
                className="meca-mhm-state-box meca-mhm-state-box--error"
                role="alert"
              >
                <p className="meca-mhm-state-title">
                  No se pudo cargar el historial
                </p>
                <p className="meca-mhm-state-desc">{error}</p>
                <button
                  type="button"
                  className="meca-mhm-page-btn"
                  onClick={loadHistory}
                >
                  Reintentar
                </button>
              </div>
            )}

            {!loading && !error && history.length === 0 && (
              <div className="meca-mhm-state-box">
                <p className="meca-mhm-state-title">
                  Sin traslados registrados
                </p>
                <p className="meca-mhm-state-desc">
                  Esta máquina no tiene historial de asignaciones registrado.
                </p>
              </div>
            )}

            {!loading && !error && history.length > 0 && (
              <>
                <div className="meca-mhm-table-wrap">
                  <table
                    className="meca-mhm-table"
                    data-testid="machine-history-table"
                  >
                    <thead>
                      <tr>
                        <th scope="col">Estación</th>
                        <th scope="col">Desde</th>
                        <th scope="col">Hasta</th>
                        <th scope="col">Motivo</th>
                        <th scope="col">Asignado por</th>
                      </tr>
                    </thead>
                    <tbody>
                      {visibleHistory.map((item) => {
                        const stationTitle =
                          item.workstationName || item.workstationCode;
                        const showStationCode =
                          Boolean(item.workstationName) &&
                          item.workstationName !== item.workstationCode;

                        return (
                          <tr key={item.id}>
                            <td>
                              <div className="meca-mhm-station">
                                <span className="meca-mhm-station-name">
                                  {stationTitle}
                                </span>
                                {showStationCode && (
                                  <span className="meca-mhm-station-code">
                                    {item.workstationCode}
                                  </span>
                                )}
                              </div>
                            </td>
                            <td className="meca-mhm-date">
                              {formatHistoryDate(item.validFrom)}
                            </td>
                            <td>
                              {item.validTo ? (
                                <span className="meca-mhm-date">
                                  {formatHistoryDate(item.validTo)}
                                </span>
                              ) : (
                                <span className="meca-mhm-vigente-pill">
                                  <span
                                    className="meca-mhm-vigente-dot"
                                    aria-hidden="true"
                                  />
                                  Vigente
                                </span>
                              )}
                            </td>
                            <td className="meca-mhm-reason">
                              {item.reason || 'Sin motivo especificado'}
                            </td>
                            <td className="meca-mhm-actor">
                              {item.assignedBy || 'Sistema'}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>

                {history.length > HISTORY_PAGE_SIZE && (
                  <nav
                    className="meca-mhm-pagination"
                    aria-label="Paginación del historial de traslados"
                  >
                    <span className="meca-mhm-pagination-info">
                      Mostrando {startIndex}-{endIndex} de {history.length}{' '}
                      registros
                    </span>
                    <div className="meca-mhm-pagination-actions">
                      <button
                        type="button"
                        className="meca-mhm-page-btn"
                        disabled={safePage <= 1}
                        onClick={() => setPage((p) => Math.max(1, p - 1))}
                      >
                        <ChevronLeft size={14} aria-hidden="true" />
                        Anterior
                      </button>
                      <button
                        type="button"
                        className="meca-mhm-page-btn"
                        disabled={safePage >= totalPages}
                        onClick={() =>
                          setPage((p) => Math.min(totalPages, p + 1))
                        }
                      >
                        Siguiente
                        <ChevronRight size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </nav>
                )}
              </>
            )}
          </div>

          <footer className="meca-mhm-footer">
            <button
              type="button"
              className="meca-mhm-close-btn"
              onClick={handleClose}
              data-testid="close-history-modal-button"
            >
              Cerrar
            </button>
          </footer>
        </div>
      </div>
    </div>
  );
};
