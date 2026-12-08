import React from 'react';
import { Wrench } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import type {
  FailureReportDetail,
  Machine,
  MaintenanceTechnician,
} from '../../../api/types';
import {
  FAILURE_CATEGORY_LABELS,
  FAILURE_SEVERITY_LABELS,
  FAILURE_STATUS_LABELS,
  INTERVENTION_RESULT_LABELS,
  formatMaintenanceDateTime,
} from '../maintenance.types';

export interface FailureReportDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  detail: FailureReportDetail | null;
  loading: boolean;
  machinesById: Record<string, Machine>;
  workersById: Record<string, MaintenanceTechnician>;
}

export const FailureReportDetailModal: React.FC<
  FailureReportDetailModalProps
> = ({ isOpen, onClose, detail, loading, machinesById, workersById }) => {
  const report = detail?.report;
  const machine = report ? machinesById[report.machineId] : undefined;
  const assignedWorker = report?.assignedToWorkerId
    ? workersById[report.assignedToWorkerId]
    : undefined;

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={report ? `Detalle de Falla — ${report.code}` : 'Detalle de Falla'}
      icon={<Wrench size={17} strokeWidth={1.9} />}
      footer={
        <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
          <Button type="button" variant="secondary" onClick={onClose}>
            Cerrar
          </Button>
        </div>
      }
    >
      <div className="meca-mnt-detail-shell">
        {loading && (
          <p className="meca-mnt-detail-loading" role="status">
            Cargando detalle de falla...
          </p>
        )}
        {!loading && detail && report && (
          <div
            className="meca-mnt-form meca-mnt-detail"
            data-testid="failure-report-detail"
          >
            <div className="meca-mnt-context-box">
              <div>
                <strong>Código:</strong>{' '}
                <span className="meca-mnt-code">{report.code}</span>
              </div>
              <div>
                <strong>Máquina:</strong>{' '}
                {machine
                  ? `${machine.code} — ${machine.name}`
                  : report.machineId}
              </div>
              <div>
                <strong>Estado:</strong> {FAILURE_STATUS_LABELS[report.status]}{' '}
                · <strong>Severidad:</strong>{' '}
                {FAILURE_SEVERITY_LABELS[report.severity]} ·{' '}
                <strong>Categoría:</strong>{' '}
                {FAILURE_CATEGORY_LABELS[report.category]}
              </div>
              <div>
                <strong>Bloqueo de máquina:</strong>{' '}
                {report.requiresMachineBlocking ? 'Sí (bloqueante)' : 'No'}
              </div>
              <div>
                <strong>Reportado el:</strong>{' '}
                {formatMaintenanceDateTime(report.reportedAt)}
              </div>
              {(report.assignedToWorkerDisplay || assignedWorker) && (
                <div>
                  <strong>Técnico asignado:</strong>{' '}
                  {report.assignedToWorkerDisplay ||
                    `${assignedWorker!.firstName} ${assignedWorker!.lastName} (${assignedWorker!.employeeCode})`}
                </div>
              )}
              {report.cancellationReason && (
                <div>
                  <strong>Motivo de cancelación:</strong>{' '}
                  {report.cancellationReason}
                </div>
              )}
            </div>

            <div className="meca-mnt-detail-symptom">
              <strong>Síntoma reportado</strong>
              <p>{report.symptomDescription}</p>
            </div>

            <div className="meca-mnt-detail-interventions">
              <strong>Intervenciones ({detail.interventions.length})</strong>
              {detail.interventions.length === 0 ? (
                <p className="meca-mnt-hint">
                  Sin intervenciones registradas aún.
                </p>
              ) : (
                <div className="meca-mnt-timeline" style={{ marginTop: '6px' }}>
                  {detail.interventions.map((iv) => {
                    const tech = workersById[iv.technicianWorkerId];
                    return (
                      <div key={iv.id} className="meca-mnt-timeline-card">
                        <div>
                          <strong>
                            {INTERVENTION_RESULT_LABELS[iv.result]}
                          </strong>{' '}
                          · Técnico:{' '}
                          {iv.technicianWorkerDisplay ||
                            (tech
                              ? `${tech.firstName} ${tech.lastName}`
                              : iv.technicianWorkerId)}
                        </div>
                        <div className="meca-mnt-hint">
                          Inicio: {formatMaintenanceDateTime(iv.startedAt)} ·
                          Fin: {formatMaintenanceDateTime(iv.endedAt)}
                        </div>
                        {iv.diagnosis && (
                          <div>
                            <strong>Diagnóstico:</strong> {iv.diagnosis}
                          </div>
                        )}
                        {iv.actionsPerformed && (
                          <div>
                            <strong>Acciones:</strong> {iv.actionsPerformed}
                          </div>
                        )}
                        {iv.observations && (
                          <div>
                            <strong>Observaciones:</strong> {iv.observations}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {detail.release && (
              <div className="meca-mnt-safety-notice">
                <div>
                  <strong>Liberación de Máquina autorizada</strong> el{' '}
                  {formatMaintenanceDateTime(detail.release.releasedAt)}
                </div>
                <div>
                  <strong>Verificación:</strong>{' '}
                  {detail.release.verificationNotes}
                </div>
                {detail.release.observations && (
                  <div>
                    <strong>Observaciones:</strong>{' '}
                    {detail.release.observations}
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </Modal>
  );
};
