import React, { useEffect, useRef, useState } from 'react';
import { AlertTriangle, Cpu, ShieldAlert, Wrench, X } from 'lucide-react';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type {
  FailureCategory,
  FailureReport,
  FailureSeverity,
  Machine,
} from '../../../api/types';
import {
  FAILURE_CATEGORY_LABELS,
  FAILURE_SEVERITY_LABELS,
} from '../maintenance.types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { MecaSelect } from '../../../components/common/MecaSelect';

export interface ReportFailureModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (created: FailureReport) => void;
  machines?: Machine[];
  lockedMachine?: {
    id: string;
    code: string;
    name?: string | null;
  } | null;
  plantId?: string | null;
  workstationLabel?: string | null;
  operationExecutionId?: string | null;
  downtimeEventId?: string | null;
}

const CATEGORIES = Object.keys(FAILURE_CATEGORY_LABELS) as FailureCategory[];
const SEVERITIES: FailureSeverity[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export const ReportFailureModal: React.FC<ReportFailureModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  machines = [],
  lockedMachine = null,
  plantId = null,
  workstationLabel = null,
  operationExecutionId = null,
  downtimeEventId = null,
}) => {
  const [machineId, setMachineId] = useState<string>(
    lockedMachine?.id || machines[0]?.id || '',
  );
  const [category, setCategory] = useState<FailureCategory>('MECANICA');
  const [severity, setSeverity] = useState<FailureSeverity>('HIGH');
  const [symptomDescription, setSymptomDescription] = useState<string>('');
  const [requiresMachineBlocking, setRequiresMachineBlocking] =
    useState<boolean>(true);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const wasOpenRef = useRef<boolean>(false);

  useEffect(() => {
    if (isOpen && !wasOpenRef.current) {
      setMachineId(lockedMachine?.id || machines[0]?.id || '');
      setCategory('MECANICA');
      setSeverity('HIGH');
      setSymptomDescription('');
      setRequiresMachineBlocking(true);
      setError(null);
    }
    wasOpenRef.current = isOpen;
  }, [isOpen, lockedMachine, machines]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen && !submitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen) return null;

  const effectiveMachineId = lockedMachine?.id || machineId;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;

    if (!effectiveMachineId) {
      setError('Seleccione una máquina física válida.');
      return;
    }
    if (!symptomDescription.trim()) {
      setError('Describa el síntoma observado antes de enviar el reporte.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const created = await maintenanceApi.reportFailure({
        machineId: effectiveMachineId,
        plantId: plantId || undefined,
        operationExecutionId: operationExecutionId || undefined,
        downtimeEventId: downtimeEventId || undefined,
        symptomDescription: symptomDescription.trim(),
        category,
        severity,
        requiresMachineBlocking,
      });
      onSuccess(created);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo registrar el reporte de falla.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      data-testid="modal-backdrop"
      className="meca-rfm-backdrop"
      onClick={(e) => {
        if (e.target === e.currentTarget && !submitting) {
          onClose();
        }
      }}
    >
      <div
        data-testid="modal-content"
        className="meca-rfm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="report-failure-modal-title"
      >
        <div className="meca-rfm-header">
          <div className="meca-rfm-title-wrap">
            <span className="meca-rfm-title-icon" aria-hidden="true">
              <Wrench size={18} />
            </span>
            <div>
              <span className="meca-rfm-eyebrow">Mantenimiento</span>
              <h3 id="report-failure-modal-title" className="meca-rfm-title">
                Reportar falla de máquina
              </h3>
            </div>
          </div>

          <button
            type="button"
            className="meca-rfm-close"
            onClick={onClose}
            disabled={submitting}
            data-testid="modal-close-button"
            aria-label="Cerrar modal"
          >
            <X size={18} aria-hidden="true" />
          </button>
        </div>

        <div className="meca-rfm-body">
          <form
            id="report-failure-form"
            className="meca-rfm-form"
            onSubmit={handleSubmit}
            data-testid="report-failure-form"
          >
            {error && (
              <div className="meca-rfm-error" role="alert">
                <AlertTriangle size={16} aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            {lockedMachine ? (
              <div
                className="meca-rfm-context"
                data-testid="report-failure-locked-context"
              >
                <div className="meca-rfm-context-main">
                  <span className="meca-rfm-context-icon" aria-hidden="true">
                    <Cpu size={16} />
                  </span>
                  <div className="meca-rfm-context-text">
                    <span className="meca-rfm-context-machine">
                      {lockedMachine.code}
                      {lockedMachine.name ? ` — ${lockedMachine.name}` : ''}
                    </span>
                    {workstationLabel && (
                      <span className="meca-rfm-context-station">
                        Puesto: {workstationLabel}
                      </span>
                    )}
                  </div>
                </div>
                {(operationExecutionId || downtimeEventId) && (
                  <div className="meca-rfm-context-pills">
                    {operationExecutionId && (
                      <span className="meca-rfm-context-pill">
                        Ejecución activa:{' '}
                        <span className="meca-mnt-code">
                          {operationExecutionId}
                        </span>
                      </span>
                    )}
                    {downtimeEventId && (
                      <span className="meca-rfm-context-pill">
                        Parada activa:{' '}
                        <span className="meca-mnt-code">{downtimeEventId}</span>
                      </span>
                    )}
                  </div>
                )}
              </div>
            ) : (
              <div className="meca-rfm-field">
                <label htmlFor="mnt-report-machine" className="meca-rfm-label">
                  Máquina *
                </label>
                <MecaSelect
                  id="mnt-report-machine"
                  value={machineId}
                  onChange={setMachineId}
                  disabled={submitting}
                  testId="report-failure-machine-select"
                  required
                  options={[
                    { value: '', label: 'Seleccione una máquina...' },
                    ...machines.map((m) => ({
                      value: m.id,
                      label: `${m.code} — ${m.name} (${m.operationalStatus})`,
                    })),
                  ]}
                />
              </div>
            )}

            <div className="meca-rfm-field-row">
              <div className="meca-rfm-field">
                <label htmlFor="mnt-report-category" className="meca-rfm-label">
                  Categoría *
                </label>
                <MecaSelect
                  id="mnt-report-category"
                  value={category}
                  onChange={(val) => setCategory(val as FailureCategory)}
                  disabled={submitting}
                  searchable={false}
                  testId="report-failure-category-select"
                  options={CATEGORIES.map((c) => ({
                    value: c,
                    label: FAILURE_CATEGORY_LABELS[c],
                  }))}
                />
              </div>

              <div className="meca-rfm-field">
                <label htmlFor="mnt-report-severity" className="meca-rfm-label">
                  Severidad *
                </label>
                <MecaSelect
                  id="mnt-report-severity"
                  value={severity}
                  onChange={(val) => setSeverity(val as FailureSeverity)}
                  disabled={submitting}
                  testId="report-failure-severity-select"
                  options={SEVERITIES.map((s) => ({
                    value: s,
                    label: FAILURE_SEVERITY_LABELS[s],
                  }))}
                />
              </div>
            </div>

            <div className="meca-rfm-field">
              <div className="meca-rfm-label-row">
                <label htmlFor="mnt-report-symptom" className="meca-rfm-label">
                  Síntoma observado *
                </label>
                <span className="meca-rfm-counter">
                  {symptomDescription.length}/500 caracteres
                </span>
              </div>
              <textarea
                id="mnt-report-symptom"
                className="meca-rfm-textarea"
                maxLength={500}
                value={symptomDescription}
                onChange={(e) => setSymptomDescription(e.target.value)}
                disabled={submitting}
                placeholder="Describe el ruido, vibración, alarma o falla observada..."
                data-testid="report-failure-symptom-input"
                required
              />
            </div>

            <label
              className={`meca-rfm-blocking-card ${
                requiresMachineBlocking ? 'meca-rfm-blocking-card--active' : ''
              }`}
            >
              <input
                type="checkbox"
                className="meca-rfm-blocking-checkbox"
                checked={requiresMachineBlocking}
                onChange={(e) => setRequiresMachineBlocking(e.target.checked)}
                disabled={submitting}
                data-testid="report-failure-blocking-checkbox"
              />
              <span className="meca-rfm-blocking-copy">
                <span className="meca-rfm-blocking-title">
                  <ShieldAlert size={15} aria-hidden="true" />
                  <span>Requiere bloqueo inmediato de máquina</span>
                </span>
                <span className="meca-rfm-blocking-desc">
                  Si esta opción está activa, la máquina pasará automáticamente
                  a estado MANTENIMIENTO al registrar el reporte cuando
                  corresponda.
                </span>
              </span>
            </label>
          </form>
        </div>

        <div className="meca-rfm-footer">
          <button
            type="button"
            className="meca-rfm-btn meca-rfm-btn--secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancelar
          </button>
          <button
            type="submit"
            form="report-failure-form"
            className="meca-rfm-btn meca-rfm-btn--attention"
            disabled={submitting}
            data-testid="submit-report-failure"
          >
            <AlertTriangle size={15} aria-hidden="true" />
            <span>{submitting ? 'Enviando...' : 'Reportar falla'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
