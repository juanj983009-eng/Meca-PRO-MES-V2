import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ClipboardList,
  History,
  Lock,
  Plus,
  RefreshCw,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import { useAuth } from '../../../context/useAuth';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { maintenanceApi } from '../../../api/maintenanceApi';
import { resourcesApi } from '../../../api/resources';
import type {
  FailureReport,
  FailureReportDetail,
  FailureReportStatus,
  FailureSeverity,
  Machine,
  MachineMaintenanceHistory,
  MaintenanceIntervention,
  MaintenanceTechnician,
} from '../../../api/types';
import { Button } from '../../../components/common/Button';
import { EmptyState } from '../../../components/common/EmptyState';
import { LoadingState } from '../../../components/common/LoadingState';
import { ErrorState } from '../../../components/common/ErrorState';
import type { MaintenanceTab } from '../maintenance.types';
import { FailureReportQueueTab } from '../components/FailureReportQueueTab';
import {
  InterventionsTab,
  type ActiveInterventionItem,
} from '../components/InterventionsTab';
import { MachineHistoryTab } from '../components/MachineHistoryTab';
import { ReportFailureModal } from '../components/ReportFailureModal';
import { AssignTechnicianModal } from '../components/AssignTechnicianModal';
import { StartInterventionModal } from '../components/StartInterventionModal';
import { FinishInterventionModal } from '../components/FinishInterventionModal';
import { ReleaseMachineModal } from '../components/ReleaseMachineModal';
import { CancelFailureReportModal } from '../components/CancelFailureReportModal';
import { FailureReportDetailModal } from '../components/FailureReportDetailModal';
import '../../../styles/maintenance.css';

export const MaintenanceWorkspacePage: React.FC = () => {
  const { user, activeScope, hasPermission } = useAuth();

  const canView = hasPermission('MANTENIMIENTO_VER');
  const canReport = hasPermission('MANTENIMIENTO_REPORTAR');
  const canAssign = hasPermission('MANTENIMIENTO_ASIGNAR');
  const canIntervene = hasPermission('MANTENIMIENTO_INTERVENIR');
  const canClose = hasPermission('MANTENIMIENTO_CERRAR');
  const canRelease = hasPermission('MANTENIMIENTO_LIBERAR');

  const [activeTab, setActiveTab] = useState<MaintenanceTab>('queue');

  // Data state
  const [reports, setReports] = useState<FailureReport[]>([]);
  const [machines, setMachines] = useState<Machine[]>([]);
  const [activeInterventions, setActiveInterventions] = useState<
    ActiveInterventionItem[]
  >([]);

  // Loading & errors
  const [loading, setLoading] = useState<boolean>(true);
  const [refreshing, setRefreshing] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionLoadingId, setActionLoadingId] = useState<string | null>(null);

  // Queue filters
  const [statusFilter, setStatusFilter] = useState<FailureReportStatus | ''>(
    '',
  );
  const [severityFilter, setSeverityFilter] = useState<FailureSeverity | ''>(
    '',
  );
  const [machineFilter, setMachineFilter] = useState<string>('');
  const [searchText, setSearchText] = useState<string>('');

  // History tab state
  const [historyMachineId, setHistoryMachineId] = useState<string>('');
  const [machineHistory, setMachineHistory] =
    useState<MachineMaintenanceHistory | null>(null);
  const [historyLoading, setHistoryLoading] = useState<boolean>(false);
  const [historyError, setHistoryError] = useState<string | null>(null);

  // Modals state
  const [isReportModalOpen, setIsReportModalOpen] = useState<boolean>(false);
  const [assignReport, setAssignReport] = useState<FailureReport | null>(null);
  const [startInterventionReport, setStartInterventionReport] =
    useState<FailureReport | null>(null);
  const [finishTarget, setFinishTarget] = useState<{
    intervention: MaintenanceIntervention;
    reportCode: string;
  } | null>(null);
  const [releaseReport, setReleaseReport] = useState<FailureReport | null>(
    null,
  );
  const [cancelReportTarget, setCancelReportTarget] =
    useState<FailureReport | null>(null);

  const [isDetailOpen, setIsDetailOpen] = useState<boolean>(false);
  const [detailLoading, setDetailLoading] = useState<boolean>(false);
  const [detailData, setDetailData] = useState<FailureReportDetail | null>(
    null,
  );

  // Sync tab with URL
  useEffect(() => {
    const syncTab = () => {
      const path = window.location.pathname;
      if (path.startsWith('/maintenance/interventions')) {
        setActiveTab('interventions');
      } else if (path.startsWith('/maintenance/history')) {
        setActiveTab('history');
      } else if (path.startsWith('/maintenance')) {
        setActiveTab('queue');
      }
    };
    syncTab();
    window.addEventListener('popstate', syncTab);
    return () => window.removeEventListener('popstate', syncTab);
  }, []);

  const handleSelectTab = (tab: MaintenanceTab) => {
    setActiveTab(tab);
    let path = '/maintenance';
    if (tab === 'interventions') path = '/maintenance/interventions';
    else if (tab === 'history') path = '/maintenance/history';
    if (typeof window !== 'undefined' && window.history) {
      window.history.pushState({}, '', path);
    }
  };

  const machinesById = useMemo(() => {
    const map: Record<string, Machine> = {};
    for (const m of machines) map[m.id] = m;
    return map;
  }, [machines]);

  const workersById = useMemo<Record<string, MaintenanceTechnician>>(
    () => ({}),
    [],
  );

  const fetchWorkspaceData = useCallback(async () => {
    const companyId =
      activeScope?.companyId ||
      user?.scopes?.find((s) => Boolean(s.companyId))?.companyId ||
      undefined;
    const plantId =
      activeScope?.scopeType === 'PLANT' && activeScope.plantId
        ? activeScope.plantId
        : undefined;
    const areaId =
      activeScope?.scopeType === 'AREA' && activeScope.areaId
        ? activeScope.areaId
        : undefined;

    const [reportsRes, machinesRes] = await Promise.all([
      canView
        ? maintenanceApi.listFailureReports({
            companyId,
            plantId,
            areaId,
          })
        : Promise.resolve([] as FailureReport[]),
      resourcesApi.getMachines().catch(() => [] as Machine[]),
    ]);

    const inProgressReports = reportsRes.filter(
      (r) => r.status === 'IN_PROGRESS',
    );
    let activeList: ActiveInterventionItem[] = [];
    if (inProgressReports.length > 0) {
      const details = await Promise.all(
        inProgressReports.map((r) =>
          maintenanceApi.getFailureReportDetail(r.id).catch(() => null),
        ),
      );
      activeList = inProgressReports.map((r, idx) => {
        const detail = details[idx];
        const openIv =
          detail?.interventions.find((iv) => !iv.endedAt) ||
          detail?.interventions[detail.interventions.length - 1] ||
          null;
        return { report: r, intervention: openIv };
      });
    }

    return { reportsRes, machinesRes, activeList };
  }, [activeScope, canView, user]);

  const loadData = useCallback(
    async (silent: boolean = false) => {
      if (!canView && !canReport) {
        setLoading(false);
        return;
      }
      if (!silent) {
        setLoading(true);
      } else {
        setRefreshing(true);
      }
      setError(null);

      try {
        const res = await fetchWorkspaceData();
        setReports(res.reportsRes);
        setMachines(res.machinesRes);
        setActiveInterventions(res.activeList);
      } catch (err: unknown) {
        setError(
          formatApiErrorMessage(
            err,
            'No se pudieron cargar los datos de mantenimiento.',
          ),
        );
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [canView, canReport, fetchWorkspaceData],
  );

  useEffect(() => {
    let mounted = true;
    const run = async () => {
      if (!canView && !canReport) {
        if (mounted) setLoading(false);
        return;
      }
      try {
        const res = await fetchWorkspaceData();
        if (!mounted) return;
        setReports(res.reportsRes);
        setMachines(res.machinesRes);
        setActiveInterventions(res.activeList);
      } catch (err: unknown) {
        if (!mounted) return;
        setError(
          formatApiErrorMessage(
            err,
            'No se pudieron cargar los datos de mantenimiento.',
          ),
        );
      } finally {
        if (mounted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    };
    void run();
    return () => {
      mounted = false;
    };
  }, [canView, canReport, fetchWorkspaceData]);

  const handleSelectHistoryMachine = async (machineId: string) => {
    setHistoryMachineId(machineId);
    setMachineHistory(null);
    setHistoryError(null);
    if (!machineId) return;

    setHistoryLoading(true);
    try {
      const res = await maintenanceApi.getMachineHistory(machineId);
      setMachineHistory(res);
    } catch (err: unknown) {
      setHistoryError(
        formatApiErrorMessage(
          err,
          'No se pudo cargar el historial de mantenimiento de la máquina.',
        ),
      );
    } finally {
      setHistoryLoading(false);
    }
  };

  const handleOpenDetail = async (report: FailureReport) => {
    setIsDetailOpen(true);
    setDetailLoading(true);
    setDetailData(null);
    try {
      const detail = await maintenanceApi.getFailureReportDetail(report.id);
      setDetailData(detail);
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo cargar el detalle del reporte.'),
      );
      setIsDetailOpen(false);
    } finally {
      setDetailLoading(false);
    }
  };

  const handleAcknowledge = async (report: FailureReport) => {
    setActionLoadingId(report.id);
    setError(null);
    try {
      await maintenanceApi.acknowledgeReport(report.id);
      setFeedback(`Reporte ${report.code} marcado como recibido.`);
      await loadData(true);
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'No se pudo confirmar recepción.'));
    } finally {
      setActionLoadingId(null);
    }
  };

  const handleCloseReport = async (report: FailureReport) => {
    setActionLoadingId(report.id);
    setError(null);
    try {
      await maintenanceApi.closeReport(report.id);
      setFeedback(`Caso ${report.code} cerrado correctamente.`);
      await loadData(true);
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'No se pudo cerrar el reporte.'));
    } finally {
      setActionLoadingId(null);
    }
  };

  const handleOpenFinishForReport = async (report: FailureReport) => {
    const existing = activeInterventions.find(
      (item) => item.report.id === report.id && item.intervention,
    );
    if (existing?.intervention) {
      setFinishTarget({
        intervention: existing.intervention,
        reportCode: report.code,
      });
      return;
    }

    setActionLoadingId(report.id);
    try {
      const detail = await maintenanceApi.getFailureReportDetail(report.id);
      const openIv =
        detail.interventions.find((iv) => !iv.endedAt) ||
        detail.interventions[detail.interventions.length - 1];
      if (!openIv) {
        setError('No se encontró una intervención activa para finalizar.');
        return;
      }
      setFinishTarget({ intervention: openIv, reportCode: report.code });
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo obtener la intervención activa.',
        ),
      );
    } finally {
      setActionLoadingId(null);
    }
  };

  if (!canView && !canReport) {
    return (
      <div data-testid="maintenance-access-denied" className="meca-empty-state">
        <h3>Acceso denegado</h3>
        <p>No tiene permisos asignados para el módulo de Mantenimiento.</p>
      </div>
    );
  }

  if (loading) {
    return <LoadingState message="Cargando módulo de mantenimiento..." />;
  }

  const openReportsCount = reports.filter(
    (r) =>
      r.status === 'REPORTED' ||
      r.status === 'ACKNOWLEDGED' ||
      r.status === 'ASSIGNED',
  ).length;
  const inProgressCount = reports.filter(
    (r) => r.status === 'IN_PROGRESS',
  ).length;
  const pendingReleaseCount = reports.filter(
    (r) => r.status === 'RESOLVED',
  ).length;
  const machinesInMaintenanceCount = machines.filter(
    (m) =>
      m.operationalStatus === 'MANTENIMIENTO' ||
      m.operationalStatus === 'FUERA_DE_SERVICIO',
  ).length;

  return (
    <div
      className="meca-mnt-workspace"
      data-testid="maintenance-workspace-page"
    >
      <header className="meca-mnt-header">
        <div className="meca-mnt-header-top">
          <div className="meca-mnt-title-group">
            <span className="meca-mnt-eyebrow">
              <span className="meca-mnt-eyebrow-dot" aria-hidden="true" />
              <span>Gestión de Activos y Confiabilidad</span>
            </span>
            <h1 className="meca-mnt-title" data-testid="maintenance-title">
              Mantenimiento Industrial
            </h1>
            <p className="meca-mnt-subtitle">
              Gestión de fallas correctivas, intervenciones técnicas y
              liberación segura de máquinas
            </p>
          </div>

          <div className="meca-mnt-header-actions">
            <Button
              type="button"
              variant="secondary"
              onClick={() => void loadData(true)}
              disabled={refreshing}
              data-testid="maintenance-refresh-button"
            >
              <RefreshCw
                size={15}
                className={refreshing ? 'meca-mnt-spin' : undefined}
                aria-hidden="true"
              />
              <span>{refreshing ? 'Actualizando...' : 'Actualizar'}</span>
            </Button>

            {canReport && (
              <Button
                type="button"
                variant="primary"
                onClick={() => setIsReportModalOpen(true)}
                data-testid="btn-open-report-failure"
              >
                <Plus size={15} strokeWidth={2.3} aria-hidden="true" />
                <span>Reportar Falla</span>
              </Button>
            )}
          </div>
        </div>

        {canView && (
          <nav className="meca-mnt-nav" aria-label="Secciones de mantenimiento">
            <button
              type="button"
              className={`meca-mnt-nav-tab ${activeTab === 'queue' ? 'meca-mnt-nav-tab--active' : ''}`}
              onClick={() => handleSelectTab('queue')}
              data-testid="tab-maintenance-queue"
            >
              <ClipboardList size={15} aria-hidden="true" />
              <span>Bandeja de Fallas</span>
              <span className="meca-mnt-tab-count">{reports.length}</span>
            </button>

            <button
              type="button"
              className={`meca-mnt-nav-tab ${activeTab === 'interventions' ? 'meca-mnt-nav-tab--active' : ''}`}
              onClick={() => handleSelectTab('interventions')}
              data-testid="tab-maintenance-interventions"
            >
              <Wrench size={15} aria-hidden="true" />
              <span>Intervenciones Activas</span>
              <span className="meca-mnt-tab-count">{inProgressCount}</span>
            </button>

            <button
              type="button"
              className={`meca-mnt-nav-tab ${activeTab === 'history' ? 'meca-mnt-nav-tab--active' : ''}`}
              onClick={() => handleSelectTab('history')}
              data-testid="tab-maintenance-history"
            >
              <History size={15} aria-hidden="true" />
              <span>Historial de Máquinas</span>
            </button>
          </nav>
        )}
      </header>

      {feedback && (
        <div
          className="meca-mnt-feedback"
          role="status"
          data-testid="maintenance-feedback-banner"
        >
          ✓ {feedback}
        </div>
      )}

      {error && (
        <ErrorState message={error} onRetry={() => void loadData(false)} />
      )}

      {canView ? (
        <>
          <div className="meca-mnt-kpis">
            <div className="meca-mnt-kpi-card meca-mnt-kpi-card--primary">
              <div className="meca-mnt-kpi-head">
                <span className="meca-mnt-kpi-label">
                  <span className="meca-mnt-kpi-dot" aria-hidden="true" />
                  <span>Fallas Abiertas</span>
                </span>
                <ClipboardList
                  size={16}
                  className="meca-mnt-kpi-icon"
                  aria-hidden="true"
                />
              </div>
              <span
                className={`meca-mnt-kpi-value ${openReportsCount === 0 ? 'zero' : ''}`}
                data-testid="kpi-open-reports"
              >
                {openReportsCount}
              </span>
              <p className="meca-mnt-kpi-subtext">
                Reportadas, recibidas o asignadas
              </p>
            </div>

            <div className="meca-mnt-kpi-card meca-mnt-kpi-card--slate">
              <div className="meca-mnt-kpi-head">
                <span className="meca-mnt-kpi-label">En Intervención</span>
                <Wrench
                  size={16}
                  className="meca-mnt-kpi-icon"
                  aria-hidden="true"
                />
              </div>
              <span
                className={`meca-mnt-kpi-value ${inProgressCount === 0 ? 'zero' : 'warning'}`}
                data-testid="kpi-in-progress-reports"
              >
                {inProgressCount}
              </span>
              <p className="meca-mnt-kpi-subtext">
                Órdenes técnicas en ejecución
              </p>
            </div>

            <div
              className={`meca-mnt-kpi-card ${pendingReleaseCount > 0 ? 'meca-mnt-kpi-card--alert' : 'meca-mnt-kpi-card--soft'}`}
            >
              <div className="meca-mnt-kpi-head">
                <span className="meca-mnt-kpi-label">
                  Pendientes de Liberación
                </span>
                <ShieldCheck
                  size={16}
                  className="meca-mnt-kpi-icon"
                  aria-hidden="true"
                />
              </div>
              <span
                className={`meca-mnt-kpi-value ${pendingReleaseCount === 0 ? 'zero' : 'warning'}`}
                data-testid="kpi-pending-release"
              >
                {pendingReleaseCount}
              </span>
              <p className="meca-mnt-kpi-subtext">
                Resueltas por habilitar o cerrar
              </p>
            </div>

            <div className="meca-mnt-kpi-card meca-mnt-kpi-card--charcoal">
              <div className="meca-mnt-kpi-head">
                <span className="meca-mnt-kpi-label">Máquinas Bloqueadas</span>
                <Lock
                  size={16}
                  className="meca-mnt-kpi-icon"
                  aria-hidden="true"
                />
              </div>
              <span
                className={`meca-mnt-kpi-value ${machinesInMaintenanceCount === 0 ? 'zero' : ''}`}
                data-testid="kpi-blocked-machines"
              >
                {machinesInMaintenanceCount}
              </span>
              <p className="meca-mnt-kpi-subtext">
                En mantenimiento o fuera de servicio
              </p>
            </div>
          </div>

          {activeTab === 'queue' && (
            <FailureReportQueueTab
              reports={reports}
              machines={machines}
              machinesById={machinesById}
              workersById={workersById}
              statusFilter={statusFilter}
              severityFilter={severityFilter}
              machineFilter={machineFilter}
              searchText={searchText}
              onStatusFilterChange={setStatusFilter}
              onSeverityFilterChange={setSeverityFilter}
              onMachineFilterChange={setMachineFilter}
              onSearchTextChange={setSearchText}
              canView={canView}
              canAssign={canAssign}
              canIntervene={canIntervene}
              canClose={canClose}
              canRelease={canRelease}
              actionLoadingId={actionLoadingId}
              onOpenDetail={(r) => void handleOpenDetail(r)}
              onAcknowledge={(r) => void handleAcknowledge(r)}
              onOpenAssign={(r) => setAssignReport(r)}
              onOpenStartIntervention={(r) => setStartInterventionReport(r)}
              onOpenFinishInterventionForReport={(r) =>
                void handleOpenFinishForReport(r)
              }
              onOpenRelease={(r) => setReleaseReport(r)}
              onCloseReport={(r) => void handleCloseReport(r)}
              onOpenCancel={(r) => setCancelReportTarget(r)}
            />
          )}

          {activeTab === 'interventions' && (
            <InterventionsTab
              items={activeInterventions}
              machinesById={machinesById}
              workersById={workersById}
              canIntervene={canIntervene}
              onFinishIntervention={(intervention, report) =>
                setFinishTarget({ intervention, reportCode: report.code })
              }
              onOpenDetail={(r) => void handleOpenDetail(r)}
            />
          )}

          {activeTab === 'history' && (
            <MachineHistoryTab
              machines={machines}
              selectedMachineId={historyMachineId}
              onSelectMachine={(id) => void handleSelectHistoryMachine(id)}
              history={machineHistory}
              loading={historyLoading}
              error={historyError}
              workersById={workersById}
            />
          )}
        </>
      ) : (
        <EmptyState
          title="Reporte de fallas habilitado"
          message="Use el botón «Reportar Falla» para registrar incidencias. No cuenta con permiso MANTENIMIENTO_VER para consultar la bandeja."
        />
      )}

      <ReportFailureModal
        isOpen={isReportModalOpen}
        onClose={() => setIsReportModalOpen(false)}
        onSuccess={(created) => {
          setFeedback(`Falla ${created.code} reportada correctamente.`);
          void loadData(true);
        }}
        machines={machines}
      />

      <AssignTechnicianModal
        key={assignReport?.id || 'assign-none'}
        isOpen={Boolean(assignReport)}
        onClose={() => setAssignReport(null)}
        onSuccess={(updated) => {
          setFeedback(`Técnico asignado al reporte ${updated.code}.`);
          void loadData(true);
        }}
        report={assignReport}
      />

      <StartInterventionModal
        key={startInterventionReport?.id || 'start-none'}
        isOpen={Boolean(startInterventionReport)}
        onClose={() => setStartInterventionReport(null)}
        onSuccess={() => {
          setFeedback('Intervención técnica iniciada.');
          void loadData(true);
        }}
        report={startInterventionReport}
      />

      <FinishInterventionModal
        key={finishTarget?.intervention.id || 'finish-none'}
        isOpen={Boolean(finishTarget)}
        onClose={() => setFinishTarget(null)}
        onSuccess={() => {
          setFeedback('Intervención finalizada.');
          void loadData(true);
        }}
        intervention={finishTarget?.intervention || null}
        reportCode={finishTarget?.reportCode}
      />

      <ReleaseMachineModal
        key={releaseReport?.id || 'release-none'}
        isOpen={Boolean(releaseReport)}
        onClose={() => setReleaseReport(null)}
        onSuccess={() => {
          setFeedback('Máquina liberada y habilitada conforme a protocolo.');
          void loadData(true);
        }}
        report={releaseReport}
      />

      <CancelFailureReportModal
        key={cancelReportTarget?.id || 'cancel-none'}
        isOpen={Boolean(cancelReportTarget)}
        onClose={() => setCancelReportTarget(null)}
        onSuccess={(updated) => {
          setFeedback(`Reporte ${updated.code} cancelado.`);
          void loadData(true);
        }}
        report={cancelReportTarget}
      />

      <FailureReportDetailModal
        isOpen={isDetailOpen}
        onClose={() => setIsDetailOpen(false)}
        detail={detailData}
        loading={detailLoading}
        machinesById={machinesById}
        workersById={workersById}
      />
    </div>
  );
};
