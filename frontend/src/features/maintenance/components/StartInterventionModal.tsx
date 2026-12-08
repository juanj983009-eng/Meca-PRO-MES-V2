import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type {
  FailureReport,
  MaintenanceIntervention,
  MaintenanceTechnician,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { useReportTechnicians } from '../hooks/useReportTechnicians';

export interface StartInterventionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (intervention: MaintenanceIntervention) => void;
  report: FailureReport | null;
  workers?: MaintenanceTechnician[];
  defaultWorkerId?: string | null;
}

export const StartInterventionModal: React.FC<StartInterventionModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  report,
  workers = [],
  defaultWorkerId = null,
}) => {
  const { technicians, loading, loadError, reload } = useReportTechnicians(
    isOpen,
    report,
  );
  const effectiveWorkers =
    technicians.length > 0 || isOpen ? technicians : workers;

  const [prevKey, setPrevKey] = useState<string>('');
  const [technicianWorkerId, setTechnicianWorkerId] = useState<string>(
    report?.assignedToWorkerId || defaultWorkerId || '',
  );
  const [observations, setObservations] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const currentKey = isOpen && report ? report.id : '';
  if (currentKey !== prevKey) {
    setPrevKey(currentKey);
    setTechnicianWorkerId(report?.assignedToWorkerId || defaultWorkerId || '');
    setObservations('');
    setError(null);
  }

  if (!report) return null;

  const effectiveTechnicianId =
    technicianWorkerId ||
    (!report.assignedToWorkerId && !defaultWorkerId
      ? (effectiveWorkers[0]?.id ?? '')
      : '');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!effectiveTechnicianId.trim()) {
      setError('Seleccione o ingrese el identificador del técnico.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const created = await maintenanceApi.startIntervention(report.id, {
        technicianWorkerId: effectiveTechnicianId.trim(),
        observations: observations.trim() || undefined,
      });
      onSuccess(created);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo iniciar la intervención.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Iniciar Intervención — ${report.code}`}
      footer={
        <div
          style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}
        >
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            form="start-intervention-form"
            variant="primary"
            disabled={submitting || loading || Boolean(loadError)}
            data-testid="submit-start-intervention"
          >
            {submitting ? 'Iniciando...' : 'Iniciar Intervención'}
          </Button>
        </div>
      }
    >
      <form
        id="start-intervention-form"
        className="meca-mnt-form"
        onSubmit={handleSubmit}
        data-testid="start-intervention-form"
      >
        {error && (
          <div className="meca-mnt-error-box" role="alert">
            {error}
          </div>
        )}

        <div className="meca-mnt-context-box">
          <div>
            <strong>Reporte:</strong>{' '}
            <span className="meca-mnt-code">{report.code}</span>
          </div>
          <div>
            <strong>Síntoma:</strong> {report.symptomDescription}
          </div>
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-start-tech" className="meca-mnt-label">
            Técnico ejecutor *
          </label>
          {loading ? (
            <div className="meca-mnt-hint" data-testid="technicians-loading">
              Cargando técnicos elegibles...
            </div>
          ) : loadError ? (
            <div
              className="meca-mnt-error-box"
              role="alert"
              data-testid="technicians-load-error"
            >
              <div>{loadError}</div>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={reload}
              >
                Reintentar
              </Button>
            </div>
          ) : effectiveWorkers.length > 0 || report.assignedToWorkerId ? (
            <MecaSelect
              id="mnt-start-tech"
              value={effectiveTechnicianId}
              onChange={setTechnicianWorkerId}
              testId="start-intervention-worker-select"
              required
              options={[
                { value: '', label: 'Seleccione técnico...' },
                ...(report.assignedToWorkerId &&
                !effectiveWorkers.some(
                  (w) => w.id === report.assignedToWorkerId,
                )
                  ? [
                      {
                        value: report.assignedToWorkerId,
                        label:
                          report.assignedToWorkerDisplay ||
                          report.assignedToWorkerId,
                      },
                    ]
                  : []),
                ...effectiveWorkers.map((w) => ({
                  value: w.id,
                  label: `${w.employeeCode} — ${w.firstName} ${w.lastName}`,
                })),
              ]}
            />
          ) : (
            <input
              id="mnt-start-tech"
              type="text"
              className="meca-mnt-input"
              value={technicianWorkerId}
              onChange={(e) => setTechnicianWorkerId(e.target.value)}
              placeholder="UUID del trabajador técnico"
              data-testid="start-intervention-worker-input"
              required
            />
          )}
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-start-obs" className="meca-mnt-label">
            Observaciones iniciales
          </label>
          <textarea
            id="mnt-start-obs"
            className="meca-mnt-textarea"
            maxLength={500}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
            placeholder="Notas de inspección preliminar o bloqueo LOTO..."
            data-testid="start-intervention-observations-input"
          />
        </div>
      </form>
    </Modal>
  );
};
