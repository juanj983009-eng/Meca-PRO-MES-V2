import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type { FailureReport, MaintenanceTechnician } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { useReportTechnicians } from '../hooks/useReportTechnicians';

export interface AssignTechnicianModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (updated: FailureReport) => void;
  report: FailureReport | null;
  workers?: MaintenanceTechnician[];
}

export const AssignTechnicianModal: React.FC<AssignTechnicianModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  report,
  workers = [],
}) => {
  const { technicians, loading, loadError, reload } = useReportTechnicians(
    isOpen,
    report,
  );
  const effectiveWorkers =
    technicians.length > 0 || isOpen ? technicians : workers;

  const [prevKey, setPrevKey] = useState<string>('');
  const [technicianWorkerId, setTechnicianWorkerId] = useState<string>(
    report?.assignedToWorkerId || '',
  );
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const currentKey = isOpen && report ? report.id : '';
  if (currentKey !== prevKey) {
    setPrevKey(currentKey);
    setTechnicianWorkerId(report?.assignedToWorkerId || '');
    setError(null);
  }

  if (!report) return null;

  const effectiveTechnicianId =
    technicianWorkerId ||
    (!report.assignedToWorkerId ? (effectiveWorkers[0]?.id ?? '') : '');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!effectiveTechnicianId.trim()) {
      setError('Seleccione un técnico de mantenimiento.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const updated = await maintenanceApi.assignTechnician(report.id, {
        technicianWorkerId: effectiveTechnicianId.trim(),
      });
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'No se pudo asignar el técnico.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Asignar Técnico — ${report.code}`}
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
            form="assign-technician-form"
            variant="primary"
            disabled={submitting || loading || Boolean(loadError)}
            data-testid="submit-assign-technician"
          >
            {submitting ? 'Asignando...' : 'Asignar Técnico'}
          </Button>
        </div>
      }
    >
      <form
        id="assign-technician-form"
        className="meca-mnt-form"
        onSubmit={handleSubmit}
      >
        {error && (
          <div className="meca-mnt-error-box" role="alert">
            {error}
          </div>
        )}
        <div className="meca-mnt-field">
          <label htmlFor="mnt-assign-tech" className="meca-mnt-label">
            Técnico asignado *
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
              id="mnt-assign-tech"
              value={effectiveTechnicianId}
              onChange={setTechnicianWorkerId}
              testId="assign-technician-worker-select"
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
              id="mnt-assign-tech"
              type="text"
              className="meca-mnt-input"
              value={technicianWorkerId}
              onChange={(e) => setTechnicianWorkerId(e.target.value)}
              placeholder="UUID del trabajador técnico"
              required
            />
          )}
        </div>
      </form>
    </Modal>
  );
};
