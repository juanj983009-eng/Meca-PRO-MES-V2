import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ClipboardList,
  Clock,
  History,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { MecaSelect } from '../../../components/common/MecaSelect';
import type {
  Machine,
  MachineMaintenanceHistory,
  MaintenanceTechnician,
} from '../../../api/types';
import {
  FAILURE_CATEGORY_LABELS,
  FAILURE_SEVERITY_LABELS,
  FAILURE_STATUS_LABELS,
  INTERVENTION_RESULT_LABELS,
  formatMaintenanceDateTime,
} from '../maintenance.types';

export interface MachineHistoryTabProps {
  machines: Machine[];
  selectedMachineId: string;
  onSelectMachine: (machineId: string) => void;
  history: MachineMaintenanceHistory | null;
  loading: boolean;
  error: string | null;
  workersById: Record<string, MaintenanceTechnician>;
}

const PAGE_SIZE = 10;

export const MachineHistoryTab: React.FC<MachineHistoryTabProps> = ({
  machines,
  selectedMachineId,
  onSelectMachine,
  history,
  loading,
  error,
  workersById,
}) => {
  const [machineQuery, setMachineQuery] = useState<string>('');
  const [pageIndex, setPageIndex] = useState<number>(0);

  const filteredMachines = useMemo(() => {
    const q = machineQuery.trim().toLowerCase();
    if (!q) return machines;
    return machines.filter(
      (m) =>
        m.id === selectedMachineId ||
        `${m.code} ${m.name} ${m.operationalStatus}`.toLowerCase().includes(q),
    );
  }, [machines, machineQuery, selectedMachineId]);

  const selectedMachine = useMemo(
    () => machines.find((m) => m.id === selectedMachineId) || null,
    [machines, selectedMachineId],
  );

  const totalReports = history?.reports.length ?? 0;
  const pageCount = Math.max(1, Math.ceil(totalReports / PAGE_SIZE));
  const safePageIndex = Math.min(pageIndex, pageCount - 1);
  const start = totalReports === 0 ? 0 : safePageIndex * PAGE_SIZE + 1;
  const end = Math.min(totalReports, (safePageIndex + 1) * PAGE_SIZE);
  const visibleReports = useMemo(
    () =>
      history
        ? history.reports.slice(
            safePageIndex * PAGE_SIZE,
            (safePageIndex + 1) * PAGE_SIZE,
          )
        : [],
    [history, safePageIndex],
  );

  return (
    <section
      data-testid="maintenance-history-tab"
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: '14px',
      }}
    >
      <div
        className="meca-mnt-history-toolbar"
        role="region"
        aria-label="Selector de máquina para historial"
      >
        {machines.length > 8 && (
          <div className="meca-mnt-filter-group meca-mnt-history-search">
            <label
              htmlFor="mnt-history-machine-search"
              className="meca-mnt-filter-label"
            >
              Filtrar máquina
            </label>
            <input
              id="mnt-history-machine-search"
              type="search"
              className="meca-mnt-input"
              value={machineQuery}
              onChange={(e) => setMachineQuery(e.target.value)}
              placeholder="Código o nombre..."
              data-testid="history-machine-search"
            />
          </div>
        )}

        <div className="meca-mnt-filter-group meca-mnt-history-select-wrap">
          <label
            htmlFor="mnt-history-machine"
            className="meca-mnt-filter-label"
          >
            Máquina
          </label>
          <MecaSelect
            id="mnt-history-machine"
            size="sm"
            value={selectedMachineId}
            onChange={(val) => {
              setPageIndex(0);
              onSelectMachine(val);
            }}
            disabled={machines.length === 0}
            testId="history-machine-select"
            options={[
              {
                value: '',
                label:
                  machines.length === 0
                    ? 'Sin máquinas disponibles en este alcance'
                    : 'Seleccione una máquina...',
              },
              ...filteredMachines.map((m) => ({
                value: m.id,
                label: `${m.code} — ${m.name} (${m.operationalStatus})`,
              })),
            ]}
          />
        </div>

        {selectedMachine && (
          <div
            className="meca-mnt-history-selected-meta"
            data-testid="history-selected-machine-meta"
          >
            <span className="meca-mnt-id-chip">{selectedMachine.code}</span>
            <span>Estado actual: {selectedMachine.operationalStatus}</span>
            {!loading && history && (
              <span>
                · <strong>{totalReports}</strong>{' '}
                {totalReports === 1 ? 'registro' : 'registros'}
              </span>
            )}
          </div>
        )}
      </div>

      {error && (
        <div className="meca-mnt-error-box" role="alert">
          {error}
        </div>
      )}

      {!selectedMachineId && (
        <div
          className="meca-mnt-empty-state"
          data-testid="history-no-selection-state"
        >
          <History
            size={24}
            className="meca-mnt-empty-icon"
            aria-hidden="true"
          />
          <h3 className="meca-mnt-empty-title">Seleccione una máquina</h3>
          <p className="meca-mnt-empty-message">
            Elija una máquina en el selector superior para consultar su
            secuencia de fallas, intervenciones y liberaciones.
          </p>
        </div>
      )}

      {selectedMachineId && loading && (
        <div className="meca-mnt-empty-state" role="status" aria-live="polite">
          <p className="meca-mnt-empty-title">
            Cargando historial de máquina...
          </p>
        </div>
      )}

      {selectedMachineId &&
        !loading &&
        history &&
        history.reports.length === 0 && (
          <div
            className="meca-mnt-empty-state"
            data-testid="history-empty-state"
          >
            <ClipboardList
              size={24}
              className="meca-mnt-empty-icon"
              aria-hidden="true"
            />
            <h3 className="meca-mnt-empty-title">Sin historial registrado</h3>
            <p className="meca-mnt-empty-message">
              La máquina seleccionada no presenta reportes de falla ni
              intervenciones previas en el alcance actual.
            </p>
          </div>
        )}

      {selectedMachineId &&
        !loading &&
        history &&
        history.reports.length > 0 && (
          <>
            <div
              className="meca-mnt-timeline"
              data-testid="machine-history-timeline"
            >
              {visibleReports.map(({ report, interventions, release }) => (
                <article
                  key={report.id}
                  className="meca-mnt-timeline-card"
                  data-testid={`history-report-card-${report.id}`}
                >
                  <div className="meca-mnt-timeline-head">
                    <div className="meca-mnt-timeline-meta">
                      <span className="meca-mnt-id-chip" title={report.code}>
                        {report.code}
                      </span>
                      <strong style={{ color: '#152024', fontSize: '0.84rem' }}>
                        {FAILURE_CATEGORY_LABELS[report.category]}
                      </strong>
                      <span className="meca-mnt-date">
                        Reportado:{' '}
                        {formatMaintenanceDateTime(report.reportedAt)}
                      </span>
                    </div>

                    <div
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        flexWrap: 'wrap',
                        gap: '6px',
                      }}
                    >
                      <span
                        className={`meca-mnt-badge meca-mnt-badge--severity-${report.severity}`}
                      >
                        {report.severity === 'CRITICAL' ? (
                          <AlertCircle size={12} aria-hidden="true" />
                        ) : report.severity === 'HIGH' ? (
                          <AlertTriangle size={12} aria-hidden="true" />
                        ) : (
                          <span
                            className="meca-mnt-pill-dot"
                            aria-hidden="true"
                          />
                        )}
                        <span>{FAILURE_SEVERITY_LABELS[report.severity]}</span>
                      </span>

                      <span
                        className={`meca-mnt-badge meca-mnt-badge--status-${report.status}`}
                      >
                        {report.status === 'IN_PROGRESS' ? (
                          <Wrench size={12} aria-hidden="true" />
                        ) : report.status === 'RESOLVED' ||
                          report.status === 'CLOSED' ? (
                          <CheckCircle2 size={12} aria-hidden="true" />
                        ) : report.status === 'CANCELLED' ? (
                          <Ban size={12} aria-hidden="true" />
                        ) : (
                          <Clock size={12} aria-hidden="true" />
                        )}
                        <span>{FAILURE_STATUS_LABELS[report.status]}</span>
                      </span>
                    </div>
                  </div>

                  <div
                    className="meca-mnt-symptom"
                    style={{ maxWidth: 'none' }}
                  >
                    {report.symptomDescription}
                  </div>

                  {(report.resolvedAt || report.closedAt) && (
                    <div className="meca-mnt-hint">
                      {report.resolvedAt
                        ? `Resuelto: ${formatMaintenanceDateTime(report.resolvedAt)}`
                        : ''}
                      {report.resolvedAt && report.closedAt ? ' · ' : ''}
                      {report.closedAt
                        ? `Cerrado: ${formatMaintenanceDateTime(report.closedAt)}`
                        : ''}
                    </div>
                  )}

                  {(interventions.length > 0 || release) && (
                    <div className="meca-mnt-seq">
                      {interventions.map((iv) => {
                        const tech = workersById[iv.technicianWorkerId];
                        const techLabel =
                          iv.technicianWorkerDisplay ||
                          (tech
                            ? `${tech.firstName} ${tech.lastName}`
                            : iv.technicianWorkerId);
                        return (
                          <div key={iv.id} className="meca-mnt-seq-item">
                            <div className="meca-mnt-seq-item-head">
                              <strong>
                                Intervención ·{' '}
                                {INTERVENTION_RESULT_LABELS[iv.result]}
                              </strong>
                              <span className="meca-mnt-date">
                                {formatMaintenanceDateTime(iv.startedAt)}
                                {iv.endedAt
                                  ? ` → ${formatMaintenanceDateTime(iv.endedAt)}`
                                  : ''}
                              </span>
                            </div>
                            <div className="meca-mnt-hint">
                              Técnico: {techLabel}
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
                          </div>
                        );
                      })}

                      {release && (
                        <div className="meca-mnt-release-box">
                          <div className="meca-mnt-seq-item-head">
                            <span
                              style={{
                                display: 'inline-flex',
                                alignItems: 'center',
                                gap: '5px',
                                fontWeight: 750,
                              }}
                            >
                              <ShieldCheck size={14} aria-hidden="true" />
                              <span>Liberación de máquina</span>
                            </span>
                            <span className="meca-mnt-date">
                              {formatMaintenanceDateTime(release.releasedAt)}
                            </span>
                          </div>
                          <div>{release.verificationNotes}</div>
                        </div>
                      )}
                    </div>
                  )}
                </article>
              ))}
            </div>

            {totalReports > PAGE_SIZE && (
              <div
                className="meca-mnt-pagination"
                style={{
                  border: '1px solid #d1e1eb',
                  borderRadius: '14px',
                }}
                role="navigation"
                aria-label="Paginación de historial de máquina"
              >
                <span
                  className="meca-mnt-pagination-info"
                  data-testid="history-pagination-info"
                >
                  Mostrando{' '}
                  <strong>
                    {start}–{end}
                  </strong>{' '}
                  de <strong>{totalReports}</strong> · Página{' '}
                  <strong>{safePageIndex + 1}</strong> de{' '}
                  <strong>{pageCount}</strong>
                </span>
                <div className="meca-mnt-pagination-actions">
                  <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    data-testid="history-prev-page"
                    onClick={() =>
                      setPageIndex((prev) => Math.max(0, prev - 1))
                    }
                    disabled={safePageIndex === 0}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </Button>
                  <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    data-testid="history-next-page"
                    onClick={() =>
                      setPageIndex((prev) => Math.min(pageCount - 1, prev + 1))
                    }
                    disabled={safePageIndex >= pageCount - 1}
                  >
                    Siguiente
                    <ChevronRight size={14} aria-hidden="true" />
                  </Button>
                </div>
              </div>
            )}
          </>
        )}
    </section>
  );
};
