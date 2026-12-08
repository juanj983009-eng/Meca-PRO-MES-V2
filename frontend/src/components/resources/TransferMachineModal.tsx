import React, { useState, useEffect, useCallback, useRef, useId } from 'react';
import { AlertTriangle, ArrowRight, X } from 'lucide-react';
import { resourcesApi } from '../../api/resources';
import { organizationApi } from '../../api/organization';
import {
  ApiError,
  type Machine,
  type TransferImpactResponse,
  type Workstation,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaSelect } from '../common/MecaSelect';

export interface TransferMachineModalProps {
  isOpen: boolean;
  machine: Machine | null;
  onClose: () => void;
  onSuccess: () => void;
}

export const TransferMachineModal: React.FC<TransferMachineModalProps> = ({
  isOpen,
  machine,
  onClose,
  onSuccess,
}) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [targetWorkstationId, setTargetWorkstationId] = useState<string>('');
  const [reason, setReason] = useState<string>('');
  const [workstations, setWorkstations] = useState<
    { ws: Workstation; plantCode: string; areaCode: string }[]
  >([]);
  const [loadingStations, setLoadingStations] = useState<boolean>(false);
  const [loadingImpact, setLoadingImpact] = useState<boolean>(false);
  const [impact, setImpact] = useState<TransferImpactResponse | null>(null);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const impactRequestSeqRef = useRef<number>(0);

  // Load available workstations within user's authorized scope
  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    closeIconRef.current?.focus();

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
            formatApiErrorMessage(err, 'Error al cargar estaciones destino'),
          );
        }
      } finally {
        if (isMounted) {
          setLoadingStations(false);
        }
      }
    };

    void loadStations();
    return () => {
      isMounted = false;
    };
  }, [isOpen]);

  const loadImpactPreview = useCallback(
    async (
      machineId: string,
      wsId: string,
      options?: { preserveError?: boolean },
    ) => {
      const requestSeq = ++impactRequestSeqRef.current;
      setImpact(null);
      if (!wsId) {
        setLoadingImpact(false);
        return;
      }

      setLoadingImpact(true);
      if (!options?.preserveError) {
        setError(null);
      }

      try {
        const preview = await resourcesApi.getTransferImpact(machineId, wsId);
        if (impactRequestSeqRef.current !== requestSeq) {
          return;
        }
        setImpact(preview);
      } catch (err: unknown) {
        if (impactRequestSeqRef.current !== requestSeq) {
          return;
        }
        setImpact(null);
        setError(
          formatApiErrorMessage(
            err,
            'Error al calcular el impacto del traslado',
          ),
        );
      } finally {
        if (impactRequestSeqRef.current === requestSeq) {
          setLoadingImpact(false);
        }
      }
    },
    [],
  );

  const handleTargetChange = (nextWsId: string) => {
    setTargetWorkstationId(nextWsId);
    if (machine) {
      void loadImpactPreview(machine.id, nextWsId);
    }
  };

  const handleClose = useCallback(() => {
    if (submitting) return;
    impactRequestSeqRef.current += 1;
    setTargetWorkstationId('');
    setReason('');
    setImpact(null);
    setLoadingImpact(false);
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
    if (!machine || !targetWorkstationId || !reason.trim() || !impact) {
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      await resourcesApi.transferMachine(machine.id, {
        targetWorkstationId,
        reason: reason.trim(),
        expectUnassigned: impact.expectUnassigned,
        expectedAssignmentId: impact.expectedAssignmentId,
        expectedImpactDigest: impact.impactDigest,
      });
      impactRequestSeqRef.current += 1;
      setTargetWorkstationId('');
      setReason('');
      setImpact(null);
      setLoadingImpact(false);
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
      const problemCode =
        err instanceof ApiError ? err.code || err.problem?.code : undefined;
      setError(
        formatApiErrorMessage(err, 'Error al ejecutar traslado de máquina'),
      );
      if (problemCode === 'IMPACT_CHANGED') {
        await loadImpactPreview(machine.id, targetWorkstationId, {
          preserveError: true,
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen || !machine) return null;

  const isConfirmDisabled =
    submitting ||
    loadingImpact ||
    !impact ||
    !targetWorkstationId ||
    !reason.trim();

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
        className="meca-tmm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          onSubmit={handleSubmit}
          data-testid="transfer-machine-form"
          className="meca-tmm-form-shell"
        >
          <header className="meca-tmm-header">
            <div className="meca-tmm-header-main">
              <div className="meca-tmm-title-row">
                <span className="meca-tmm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-tmm-title">
                  Trasladar máquina
                </h2>
              </div>
              <div className="meca-tmm-machine-bar">
                <span className="meca-tmm-machine-code">{machine.code}</span>
                <span className="meca-tmm-machine-name">{machine.name}</span>
              </div>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-tmm-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar traslado de máquina"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-tmm-body">
            <div className="meca-tmm-route-grid">
              <div className="meca-tmm-route-card">
                <div className="meca-tmm-card-label-row">
                  <span className="meca-tmm-card-label">
                    Ubicación actual (Origen)
                  </span>
                </div>
                {machine.currentLocation ? (
                  <div>
                    <div className="meca-tmm-origin-code">
                      {machine.currentLocation.workstationCode}
                      {machine.currentLocation.workstationName
                        ? ` — ${machine.currentLocation.workstationName}`
                        : ''}
                    </div>
                    <div className="meca-tmm-origin-meta">
                      {machine.currentLocation.plantCode} /{' '}
                      {machine.currentLocation.areaCode}
                    </div>
                  </div>
                ) : (
                  <div>
                    <div className="meca-tmm-origin-code">
                      Sin estación asignada
                    </div>
                    <div className="meca-tmm-origin-meta">
                      La máquina no tiene una asignación vigente
                    </div>
                  </div>
                )}
              </div>

              <div className="meca-tmm-route-arrow" aria-hidden="true">
                <ArrowRight size={18} />
              </div>

              <div className="meca-tmm-route-card meca-tmm-route-card--target">
                <div className="meca-tmm-card-label-row">
                  <label
                    htmlFor="target-workstation-select"
                    className="meca-tmm-card-label"
                  >
                    Estación destino
                  </label>
                  <span className="meca-tmm-required-badge">Obligatorio</span>
                </div>
                <MecaSelect
                  id="target-workstation-select"
                  testId="target-workstation-select"
                  value={targetWorkstationId}
                  onChange={handleTargetChange}
                  disabled={loadingStations || submitting}
                  required
                  options={[
                    {
                      value: '',
                      label: loadingStations
                        ? '-- Cargando estaciones autorizadas --'
                        : '-- Seleccione estación destino --',
                    },
                    ...workstations.map(({ ws, plantCode, areaCode }) => ({
                      value: ws.id,
                      label: `${ws.code} - ${ws.name} (${plantCode} / ${areaCode})`,
                    })),
                  ]}
                />
              </div>
            </div>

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
                    No se pudo completar el traslado
                  </p>
                  <p className="meca-tmm-error-message">{error}</p>
                </div>
              </div>
            )}

            {loadingImpact && (
              <div
                className="meca-tmm-impact-loading"
                data-testid="transfer-impact-loading"
                role="status"
                aria-live="polite"
              >
                Analizando impacto operativo del traslado...
              </div>
            )}

            {impact && !loadingImpact && (
              <section
                className="meca-tmm-impact-panel"
                data-testid="transfer-impact-panel"
                aria-label="Vista previa de impacto operativo"
              >
                <div className="meca-tmm-impact-header">
                  <h3 className="meca-tmm-impact-title">
                    Vista previa de impacto operativo
                  </h3>
                </div>

                <div
                  className="meca-tmm-impact-warning"
                  data-testid="transfer-impact-warning"
                >
                  <AlertTriangle
                    size={16}
                    aria-hidden="true"
                    style={{ flexShrink: 0, marginTop: 2 }}
                  />
                  <span>
                    Advertencia operativa: Los dispositivos (DeviceAssignment) y
                    las operaciones programadas (OperationSchedule) permanecen
                    en sus estaciones actuales y no se trasladan
                    automáticamente.
                  </span>
                </div>

                <div className="meca-tmm-impact-grid">
                  <div className="meca-tmm-impact-item">
                    <span className="meca-tmm-impact-item-label">Destino</span>
                    <span className="meca-tmm-impact-item-value">
                      {impact.targetWorkstation.code} —{' '}
                      {impact.targetWorkstation.name}
                    </span>
                  </div>

                  <div className="meca-tmm-impact-item">
                    <span className="meca-tmm-impact-item-label">
                      Dispositivo en estación origen
                    </span>
                    <span className="meca-tmm-impact-item-value">
                      {impact.deviceOnSource
                        ? `${impact.deviceOnSource.code} (${impact.deviceOnSource.name}) — ${impact.deviceOnSource.note}`
                        : 'Ninguno'}
                    </span>
                  </div>

                  <div className="meca-tmm-impact-item">
                    <span className="meca-tmm-impact-item-label">
                      Programaciones en origen (
                      {impact.originScheduledOperations.length})
                    </span>
                    <span className="meca-tmm-impact-item-value">
                      {impact.originScheduledOperations.length === 0
                        ? 'Sin operaciones programadas'
                        : impact.originScheduledOperations
                            .map(
                              (op) =>
                                `${op.operationCode} (${op.scheduledDate} / ${op.shiftCode} #${op.queuePosition})`,
                            )
                            .join(', ')}
                    </span>
                  </div>

                  <div className="meca-tmm-impact-item">
                    <span className="meca-tmm-impact-item-label">
                      Programaciones en destino (
                      {impact.targetScheduledOperations.length})
                    </span>
                    <span className="meca-tmm-impact-item-value">
                      {impact.targetScheduledOperations.length === 0
                        ? 'Sin operaciones programadas'
                        : impact.targetScheduledOperations
                            .map(
                              (op) =>
                                `${op.operationCode} (${op.scheduledDate} / ${op.shiftCode} #${op.queuePosition})`,
                            )
                            .join(', ')}
                    </span>
                  </div>
                </div>
              </section>
            )}

            <div className="meca-tmm-field">
              <div className="meca-tmm-field-header">
                <label
                  htmlFor="transfer-reason"
                  className="meca-tmm-field-label"
                >
                  Motivo del traslado
                </label>
                <span className="meca-tmm-required-badge">Obligatorio</span>
              </div>
              <textarea
                id="transfer-reason"
                data-testid="transfer-reason-input"
                className="meca-tmm-textarea"
                rows={3}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                disabled={submitting}
                placeholder="Ej: Reubicación por mantenimiento programado o balanceo de línea"
                required
              />
            </div>
          </div>

          <footer className="meca-tmm-footer">
            <span className="meca-tmm-footer-hint">
              Revisa la vista previa de impacto antes de confirmar.
            </span>
            <div className="meca-tmm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                data-testid="cancel-transfer-button"
                disabled={submitting}
                className="meca-tmm-btn-cancel"
              >
                Cancelar
              </button>
              <button
                type="submit"
                data-testid="confirm-transfer-button"
                disabled={isConfirmDisabled}
                className="meca-tmm-btn-confirm"
              >
                {submitting ? 'Trasladando...' : 'Confirmar traslado'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
