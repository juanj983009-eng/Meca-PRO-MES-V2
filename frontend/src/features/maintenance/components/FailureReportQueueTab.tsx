import React, { useEffect, useMemo, useState } from 'react';
import {
  createColumnHelper,
  flexRender,
  getCoreRowModel,
  getPaginationRowModel,
  getSortedRowModel,
  type SortingState,
  useReactTable,
} from '@tanstack/react-table';
import {
  AlertCircle,
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Lock,
  Wrench,
} from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { EmptyState } from '../../../components/common/EmptyState';
import type {
  FailureReport,
  FailureReportStatus,
  FailureSeverity,
  Machine,
  MaintenanceTechnician,
} from '../../../api/types';
import {
  FAILURE_CATEGORY_LABELS,
  FAILURE_SEVERITY_LABELS,
  FAILURE_STATUS_LABELS,
  formatMaintenanceDateTime,
} from '../maintenance.types';

export interface FailureReportQueueTabProps {
  reports: FailureReport[];
  machines: Machine[];
  machinesById: Record<string, Machine>;
  workersById: Record<string, MaintenanceTechnician>;
  statusFilter: FailureReportStatus | '';
  severityFilter: FailureSeverity | '';
  machineFilter: string;
  searchText: string;
  onStatusFilterChange: (value: FailureReportStatus | '') => void;
  onSeverityFilterChange: (value: FailureSeverity | '') => void;
  onMachineFilterChange: (value: string) => void;
  onSearchTextChange: (value: string) => void;
  canView: boolean;
  canAssign: boolean;
  canIntervene: boolean;
  canClose: boolean;
  canRelease: boolean;
  actionLoadingId: string | null;
  onOpenDetail: (report: FailureReport) => void;
  onAcknowledge: (report: FailureReport) => void;
  onOpenAssign: (report: FailureReport) => void;
  onOpenStartIntervention: (report: FailureReport) => void;
  onOpenFinishInterventionForReport: (report: FailureReport) => void;
  onOpenRelease: (report: FailureReport) => void;
  onCloseReport: (report: FailureReport) => void;
  onOpenCancel: (report: FailureReport) => void;
}

const STATUS_OPTIONS: FailureReportStatus[] = [
  'REPORTED',
  'ACKNOWLEDGED',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'CLOSED',
  'CANCELLED',
];

const SEVERITY_OPTIONS: FailureSeverity[] = [
  'LOW',
  'MEDIUM',
  'HIGH',
  'CRITICAL',
];

const SEVERITY_WEIGHT: Record<FailureSeverity, number> = {
  LOW: 1,
  MEDIUM: 2,
  HIGH: 3,
  CRITICAL: 4,
};

const PAGE_SIZE = 10;
const colHelper = createColumnHelper<FailureReport>();

const SortIcon: React.FC<{ direction: false | 'asc' | 'desc' }> = ({
  direction,
}) => {
  if (direction === 'asc') {
    return <ArrowUp size={13} aria-hidden="true" />;
  }
  if (direction === 'desc') {
    return <ArrowDown size={13} aria-hidden="true" />;
  }
  return (
    <ArrowUpDown size={13} aria-hidden="true" className="meca-mnt-sort-idle" />
  );
};

export const FailureReportQueueTab: React.FC<FailureReportQueueTabProps> = ({
  reports,
  machines,
  machinesById,
  workersById,
  statusFilter,
  severityFilter,
  machineFilter,
  searchText,
  onStatusFilterChange,
  onSeverityFilterChange,
  onMachineFilterChange,
  onSearchTextChange,
  canView,
  canAssign,
  canIntervene,
  canClose,
  canRelease,
  actionLoadingId,
  onOpenDetail,
  onAcknowledge,
  onOpenAssign,
  onOpenStartIntervention,
  onOpenFinishInterventionForReport,
  onOpenRelease,
  onCloseReport,
  onOpenCancel,
}) => {
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const filteredReports = useMemo(() => {
    const q = searchText.trim().toLowerCase();
    return reports.filter((r) => {
      if (statusFilter && r.status !== statusFilter) return false;
      if (severityFilter && r.severity !== severityFilter) return false;
      if (machineFilter && r.machineId !== machineFilter) return false;
      if (q) {
        const machine = machinesById[r.machineId];
        const matchCode = r.code.toLowerCase().includes(q);
        const matchSymptom = r.symptomDescription.toLowerCase().includes(q);
        const matchMachine =
          machine &&
          `${machine.code} ${machine.name}`.toLowerCase().includes(q);
        if (!matchCode && !matchSymptom && !matchMachine) return false;
      }
      return true;
    });
  }, [
    reports,
    statusFilter,
    severityFilter,
    machineFilter,
    searchText,
    machinesById,
  ]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [statusFilter, severityFilter, machineFilter, searchText]);

  const hasActiveFilters = Boolean(
    searchText.trim() || statusFilter || severityFilter || machineFilter,
  );

  const handleClearFilters = () => {
    onSearchTextChange('');
    onStatusFilterChange('');
    onSeverityFilterChange('');
    onMachineFilterChange('');
  };

  const columns = useMemo(
    () => [
      colHelper.accessor(
        (row) => {
          const m = machinesById[row.machineId];
          return m ? `${m.name} ${m.code}` : row.machineId;
        },
        {
          id: 'machine',
          header: 'Máquina',
          cell: (info) => {
            const report = info.row.original;
            const machine = machinesById[report.machineId];
            return machine ? (
              <div className="meca-mnt-machine-cell">
                <span className="meca-mnt-machine-name">{machine.name}</span>
                <span className="meca-mnt-machine-code">{machine.code}</span>
              </div>
            ) : (
              <span className="meca-mnt-id-chip">{report.machineId}</span>
            );
          },
        },
      ),
      colHelper.accessor('symptomDescription', {
        header: 'Síntoma y Falla',
        cell: (info) => {
          const report = info.row.original;
          const isTerminal =
            report.status === 'CLOSED' || report.status === 'CANCELLED';
          return (
            <div className="meca-mnt-symptom">
              <div>{info.getValue()}</div>
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  flexWrap: 'wrap',
                  gap: '6px',
                  marginTop: '4px',
                }}
              >
                <span className="meca-mnt-id-chip" title={report.code}>
                  {report.code}
                </span>
                {report.requiresMachineBlocking && !isTerminal && (
                  <span
                    className="meca-mnt-blocking-tag"
                    title="Esta falla bloquea la máquina hasta su liberación"
                  >
                    <Lock size={10} aria-hidden="true" />
                    <span>Bloqueante</span>
                  </span>
                )}
              </div>
            </div>
          );
        },
      }),
      colHelper.accessor('category', {
        header: 'Categoría',
        cell: (info) => <span>{FAILURE_CATEGORY_LABELS[info.getValue()]}</span>,
      }),
      colHelper.accessor((row) => SEVERITY_WEIGHT[row.severity] ?? 0, {
        id: 'severity',
        header: 'Severidad',
        cell: (info) => {
          const sev = info.row.original.severity;
          return (
            <span className={`meca-mnt-badge meca-mnt-badge--severity-${sev}`}>
              {sev === 'CRITICAL' ? (
                <AlertCircle size={12} aria-hidden="true" />
              ) : sev === 'HIGH' ? (
                <AlertTriangle size={12} aria-hidden="true" />
              ) : (
                <span className="meca-mnt-pill-dot" aria-hidden="true" />
              )}
              <span>{FAILURE_SEVERITY_LABELS[sev]}</span>
            </span>
          );
        },
      }),
      colHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => {
          const st = info.getValue();
          return (
            <span className={`meca-mnt-badge meca-mnt-badge--status-${st}`}>
              {st === 'IN_PROGRESS' ? (
                <Wrench size={12} aria-hidden="true" />
              ) : st === 'RESOLVED' || st === 'CLOSED' ? (
                <CheckCircle2 size={12} aria-hidden="true" />
              ) : st === 'CANCELLED' ? (
                <Ban size={12} aria-hidden="true" />
              ) : (
                <Clock size={12} aria-hidden="true" />
              )}
              <span>{FAILURE_STATUS_LABELS[st]}</span>
            </span>
          );
        },
      }),
      colHelper.accessor(
        (row) => {
          const worker = row.assignedToWorkerId
            ? workersById[row.assignedToWorkerId]
            : undefined;
          return (
            row.assignedToWorkerDisplay ||
            (worker ? `${worker.firstName} ${worker.lastName}` : '')
          );
        },
        {
          id: 'technician',
          header: 'Técnico',
          cell: (info) => {
            const report = info.row.original;
            const worker = report.assignedToWorkerId
              ? workersById[report.assignedToWorkerId]
              : undefined;
            if (report.assignedToWorkerDisplay) {
              return <span>{report.assignedToWorkerDisplay}</span>;
            }
            if (worker) {
              return <span>{`${worker.firstName} ${worker.lastName}`}</span>;
            }
            if (report.assignedToWorkerId) {
              return <span>{report.assignedToWorkerId}</span>;
            }
            return <span className="meca-mnt-muted-value">Sin asignar</span>;
          },
        },
      ),
      colHelper.accessor('reportedAt', {
        header: 'Reportado',
        cell: (info) => (
          <span className="meca-mnt-date">
            {formatMaintenanceDateTime(info.getValue())}
          </span>
        ),
      }),
      colHelper.display({
        id: 'actions',
        header: 'Acciones',
        cell: (info) => {
          const report = info.row.original;
          const isBusy = actionLoadingId === report.id;
          const canAcknowledge = canView && report.status === 'REPORTED';
          const canAssignReport =
            canAssign &&
            (report.status === 'REPORTED' ||
              report.status === 'ACKNOWLEDGED' ||
              report.status === 'ASSIGNED');
          const canStartInt =
            canIntervene &&
            (report.status === 'REPORTED' ||
              report.status === 'ACKNOWLEDGED' ||
              report.status === 'ASSIGNED');
          const canFinishInt = canIntervene && report.status === 'IN_PROGRESS';
          const canReleaseMachine = canRelease && report.status === 'RESOLVED';
          const canCloseCase = canClose && report.status === 'RESOLVED';
          const canCancelCase =
            canClose &&
            (report.status === 'REPORTED' ||
              report.status === 'ACKNOWLEDGED' ||
              report.status === 'ASSIGNED');

          return (
            <div className="meca-mnt-actions-cell">
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={() => onOpenDetail(report)}
                data-testid={`btn-detail-${report.id}`}
              >
                Detalle
              </Button>
              {canAcknowledge && (
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onAcknowledge(report)}
                  data-testid={`btn-ack-${report.id}`}
                >
                  Recibir
                </Button>
              )}
              {canAssignReport && (
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onOpenAssign(report)}
                  data-testid={`btn-assign-${report.id}`}
                >
                  Asignar
                </Button>
              )}
              {canStartInt && (
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onOpenStartIntervention(report)}
                  data-testid={`btn-start-int-${report.id}`}
                >
                  Intervenir
                </Button>
              )}
              {canFinishInt && (
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onOpenFinishInterventionForReport(report)}
                  data-testid={`btn-finish-int-${report.id}`}
                >
                  Finalizar
                </Button>
              )}
              {canReleaseMachine && (
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onOpenRelease(report)}
                  data-testid={`btn-release-${report.id}`}
                >
                  Liberar
                </Button>
              )}
              {canCloseCase && (
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onCloseReport(report)}
                  data-testid={`btn-close-${report.id}`}
                >
                  Cerrar
                </Button>
              )}
              {canCancelCase && (
                <Button
                  type="button"
                  variant="danger"
                  size="sm"
                  disabled={isBusy}
                  onClick={() => onOpenCancel(report)}
                  data-testid={`btn-cancel-${report.id}`}
                >
                  Cancelar
                </Button>
              )}
            </div>
          );
        },
      }),
    ],
    [
      actionLoadingId,
      canAssign,
      canClose,
      canIntervene,
      canRelease,
      canView,
      machinesById,
      onAcknowledge,
      onCloseReport,
      onOpenAssign,
      onOpenCancel,
      onOpenDetail,
      onOpenFinishInterventionForReport,
      onOpenRelease,
      onOpenStartIntervention,
      workersById,
    ],
  );

  const table = useReactTable({
    data: filteredReports,
    columns,
    state: {
      sorting,
      pagination,
    },
    onSortingChange: setSorting,
    onPaginationChange: setPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const pageRows = table.getRowModel().rows;
  const total = filteredReports.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const start = total === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const end = Math.min(total, (currentPage + 1) * pagination.pageSize);

  return (
    <section
      data-testid="maintenance-queue-tab"
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: '14px',
      }}
    >
      <div
        className="meca-mnt-queue-toolbar"
        role="region"
        aria-label="Filtros de bandeja de fallas"
      >
        <div className="meca-mnt-queue-filters">
          <div className="meca-mnt-filter-group meca-mnt-filter-group--search">
            <label
              htmlFor="mnt-filter-search"
              className="meca-mnt-filter-label"
            >
              Buscar
            </label>
            <input
              id="mnt-filter-search"
              type="search"
              className="meca-mnt-input"
              value={searchText}
              onChange={(e) => onSearchTextChange(e.target.value)}
              placeholder="Código, síntoma o máquina..."
              data-testid="queue-filter-search"
            />
          </div>

          <div className="meca-mnt-filter-group meca-mnt-filter-group--compact">
            <label
              htmlFor="mnt-filter-status"
              className="meca-mnt-filter-label"
            >
              Estado
            </label>
            <MecaSelect
              id="mnt-filter-status"
              size="sm"
              value={statusFilter}
              onChange={(val) =>
                onStatusFilterChange(val as FailureReportStatus | '')
              }
              testId="queue-filter-status"
              options={[
                { value: '', label: 'Todos los estados' },
                ...STATUS_OPTIONS.map((s) => ({
                  value: s,
                  label: FAILURE_STATUS_LABELS[s],
                })),
              ]}
            />
          </div>

          <div className="meca-mnt-filter-group meca-mnt-filter-group--compact">
            <label
              htmlFor="mnt-filter-severity"
              className="meca-mnt-filter-label"
            >
              Severidad
            </label>
            <MecaSelect
              id="mnt-filter-severity"
              size="sm"
              value={severityFilter}
              onChange={(val) =>
                onSeverityFilterChange(val as FailureSeverity | '')
              }
              testId="queue-filter-severity"
              options={[
                { value: '', label: 'Todas las severidades' },
                ...SEVERITY_OPTIONS.map((sev) => ({
                  value: sev,
                  label: FAILURE_SEVERITY_LABELS[sev],
                })),
              ]}
            />
          </div>

          <div className="meca-mnt-filter-group meca-mnt-filter-group--machine">
            <label
              htmlFor="mnt-filter-machine"
              className="meca-mnt-filter-label"
            >
              Máquina
            </label>
            <MecaSelect
              id="mnt-filter-machine"
              size="sm"
              value={machineFilter}
              onChange={onMachineFilterChange}
              testId="queue-filter-machine"
              options={[
                { value: '', label: 'Todas las máquinas' },
                ...machines.map((m) => ({
                  value: m.id,
                  label: `${m.code} — ${m.name}`,
                })),
              ]}
            />
          </div>

          {hasActiveFilters && (
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={handleClearFilters}
              data-testid="queue-clear-filters"
            >
              Limpiar
            </Button>
          )}
        </div>

        <div
          className="meca-mnt-summary"
          data-testid="queue-summary"
          aria-live="polite"
        >
          {total === 0 ? (
            <span>0 reportes</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {start}–{end}
              </strong>{' '}
              de <strong>{total}</strong>
              {hasActiveFilters && reports.length !== total
                ? ` (total: ${reports.length})`
                : ''}
            </span>
          )}
        </div>
      </div>

      {filteredReports.length === 0 ? (
        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: '10px',
          }}
        >
          <EmptyState
            title="Sin reportes de falla"
            message={
              reports.length === 0
                ? 'No hay reportes de falla registrados en este alcance.'
                : 'No existen reportes que coincidan con los filtros seleccionados.'
            }
          />
          {hasActiveFilters && (
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={handleClearFilters}
            >
              Restablecer filtros
            </Button>
          )}
        </div>
      ) : (
        <div className="meca-mnt-table-card">
          <table
            className="meca-mnt-table"
            data-testid="failure-reports-table"
            aria-label="Bandeja de fallas"
          >
            <thead>
              {table.getHeaderGroups().map((hg) => (
                <tr key={hg.id}>
                  {hg.headers.map((header) => {
                    const canSort = header.column.getCanSort();
                    const sortDir = header.column.getIsSorted();
                    const ariaSort =
                      sortDir === 'asc'
                        ? 'ascending'
                        : sortDir === 'desc'
                          ? 'descending'
                          : 'none';
                    return (
                      <th
                        key={header.id}
                        scope="col"
                        aria-sort={canSort ? ariaSort : undefined}
                      >
                        {canSort ? (
                          <button
                            type="button"
                            className={`meca-mnt-sort-btn ${sortDir ? 'is-sorted' : ''}`}
                            onClick={header.column.getToggleSortingHandler()}
                          >
                            <span>
                              {flexRender(
                                header.column.columnDef.header,
                                header.getContext(),
                              )}
                            </span>
                            <SortIcon direction={sortDir} />
                          </button>
                        ) : (
                          flexRender(
                            header.column.columnDef.header,
                            header.getContext(),
                          )
                        )}
                      </th>
                    );
                  })}
                </tr>
              ))}
            </thead>
            <tbody>
              {pageRows.map((row) => (
                <tr
                  key={row.id}
                  data-testid={`failure-report-row-${row.original.id}`}
                >
                  {row.getVisibleCells().map((cell) => (
                    <td key={cell.id}>
                      {flexRender(
                        cell.column.columnDef.cell,
                        cell.getContext(),
                      )}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>

          {total > pagination.pageSize && (
            <div
              className="meca-mnt-pagination"
              role="navigation"
              aria-label="Paginación de bandeja de fallas"
            >
              <span className="meca-mnt-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-mnt-pagination-actions">
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  data-testid="queue-prev-page"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  data-testid="queue-next-page"
                  onClick={() => table.nextPage()}
                  disabled={!table.getCanNextPage()}
                >
                  Siguiente
                  <ChevronRight size={14} aria-hidden="true" />
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
};
