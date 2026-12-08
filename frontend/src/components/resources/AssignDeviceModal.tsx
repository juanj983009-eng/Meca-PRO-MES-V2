import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { AlertTriangle, Search, X } from 'lucide-react';
import { resourcesApi } from '../../api/resources';
import { organizationApi } from '../../api/organization';
import type { Device, Workstation } from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

export interface AssignDeviceModalProps {
  isOpen: boolean;
  device: Device | null;
  onClose: () => void;
  onSuccess: () => void;
}

export const AssignDeviceModal: React.FC<AssignDeviceModalProps> = ({
  isOpen,
  device,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const stationSelectRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [workstationId, setWorkstationId] = useState<string>('');
  const [stationQuery, setStationQuery] = useState<string>('');
  const [reason, setReason] = useState<string>('');
  const [workstations, setWorkstations] = useState<
    { ws: Workstation; plantCode: string; areaCode: string }[]
  >([]);
  const [loadingStations, setLoadingStations] = useState<boolean>(false);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleClose = useCallback(() => {
    if (submitting) return;
    setWorkstationId('');
    setStationQuery('');
    setReason('');
    setError(null);
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, submitting]);

  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    stationSelectRef.current?.focus();

    let isMounted = true;
    const loadStations = async () => {
      setLoadingStations(true);
      setError(null);
      try {
        const plants = await organizationApi.getPlants();
        const stationList: {
          ws: Workstation;
          plantCode: string;
          areaCode: string;
        }[] = [];

        for (const p of plants) {
          const areas = await organizationApi.getPlantAreas(p.id);
          for (const a of areas) {
            const wss = await organizationApi.getAreaWorkstations(a.id);
            for (const ws of wss) {
              stationList.push({
                ws,
                plantCode: p.code,
                areaCode: a.code,
              });
            }
          }
        }

        if (isMounted) {
          setWorkstations(stationList);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(
            formatApiErrorMessage(
              err,
              'Error al cargar estaciones disponibles',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setLoadingStations(false);
        }
      }
    };

    void loadStations();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !submitting) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      isMounted = false;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, submitting, handleClose]);

  const filteredWorkstations = useMemo(() => {
    const q = stationQuery.trim().toLowerCase();
    if (!q) return workstations;
    return workstations.filter(
      ({ ws, plantCode, areaCode }) =>
        ws.id === workstationId ||
        ws.code.toLowerCase().includes(q) ||
        ws.name.toLowerCase().includes(q) ||
        plantCode.toLowerCase().includes(q) ||
        areaCode.toLowerCase().includes(q),
    );
  }, [workstations, stationQuery, workstationId]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!device || !workstationId || !reason.trim()) {
      setError('Selecciona una estación de trabajo e indica el motivo.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await resourcesApi.assignDeviceWorkstation(device.id, {
        workstationId,
        reason: reason.trim(),
      });
      setWorkstationId('');
      setStationQuery('');
      setReason('');
      setError(null);
      const opener = previousFocusRef.current;
      previousFocusRef.current = null;
      onClose();
      if (opener && typeof opener.focus === 'function') {
        window.setTimeout(() => {
          opener.focus();
        }, 0);
      }
      onSuccess();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al asignar estación a dispositivo'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen || !device) return null;

  const isConfirmDisabled =
    submitting || loadingStations || !workstationId || !reason.trim();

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
        className="meca-adm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="assign-device-form"
          className="meca-tmm-form-shell"
          noValidate
        >
          <header className="meca-tmm-header">
            <div className="meca-tmm-header-main">
              <div className="meca-tmm-title-row">
                <span className="meca-tmm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-tmm-title">
                  Asignar estación
                </h2>
              </div>
              <div className="meca-tmm-machine-bar">
                <span className="meca-tmm-machine-code">{device.code}</span>
                <span className="meca-tmm-machine-name">{device.name}</span>
                {device.currentWorkstation && (
                  <span className="meca-tmm-status-pill">
                    Actual: {device.currentWorkstation.code}
                  </span>
                )}
              </div>
            </div>

            <button
              type="button"
              className="meca-tmm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar asignación de estación"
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
                data-testid="error-state"
              >
                <AlertTriangle
                  size={18}
                  className="meca-tmm-error-icon"
                  aria-hidden="true"
                />
                <div className="meca-tmm-error-content">
                  <p className="meca-tmm-error-title">
                    No se pudo completar la asignación
                  </p>
                  <p className="meca-tmm-error-message">{error}</p>
                </div>
              </div>
            )}

            <div className="meca-adm-section">
              <div className="meca-tmm-field-header">
                <label
                  htmlFor="device-target-workstation"
                  className="meca-tmm-field-label"
                >
                  Estación de trabajo
                </label>
                <span className="meca-tmm-required-badge">Obligatorio</span>
              </div>

              {workstations.length > 6 && (
                <div className="meca-adm-search-wrap">
                  <Search
                    size={15}
                    className="meca-adm-search-icon"
                    aria-hidden="true"
                  />
                  <input
                    type="search"
                    className="meca-adm-search-input"
                    value={stationQuery}
                    onChange={(e) => setStationQuery(e.target.value)}
                    placeholder="Filtrar estación por código, nombre, planta o área..."
                    aria-label="Filtrar estaciones de trabajo"
                    disabled={loadingStations || submitting}
                    data-testid="device-workstation-search"
                  />
                </div>
              )}

              <MecaSelect
                triggerRef={stationSelectRef}
                id="device-target-workstation"
                testId="device-workstation-select"
                value={workstationId}
                onChange={setWorkstationId}
                disabled={loadingStations || submitting}
                required
                options={[
                  {
                    value: '',
                    label: loadingStations
                      ? '-- Cargando estaciones --'
                      : workstations.length === 0
                        ? 'Sin estaciones disponibles en tu alcance'
                        : '-- Seleccione estación --',
                  },
                  ...filteredWorkstations.map(
                    ({ ws, plantCode, areaCode }) => ({
                      value: ws.id,
                      label: `${ws.code} - ${ws.name} (${plantCode} / ${areaCode})`,
                    }),
                  ),
                ]}
              />
            </div>

            <div className="meca-tmm-field">
              <div className="meca-tmm-field-header">
                <label htmlFor="assign-reason" className="meca-tmm-field-label">
                  Motivo de asignación
                </label>
                <span className="meca-tmm-required-badge">Obligatorio</span>
              </div>
              <textarea
                id="assign-reason"
                data-testid="assign-device-reason-input"
                className="meca-tmm-textarea"
                rows={3}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                disabled={submitting}
                placeholder="Ej: Despliegue de tablet en puesto de torneado CNC"
                required
              />
              <p className="meca-adm-hint">
                Registra el motivo operativo de esta asignación para
                trazabilidad.
              </p>
            </div>
          </div>

          <footer className="meca-tmm-footer">
            <span className="meca-tmm-footer-hint">
              Estación y motivo son obligatorios.
            </span>
            <div className="meca-tmm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                data-testid="cancel-assign-device-button"
                disabled={submitting}
                className="meca-tmm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                data-testid="confirm-assign-device-button"
                disabled={isConfirmDisabled}
                className="meca-tmm-btn-confirm"
              >
                {submitting ? 'Asignando...' : 'Confirmar asignación'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
