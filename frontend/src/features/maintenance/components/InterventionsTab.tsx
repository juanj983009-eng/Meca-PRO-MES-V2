import React, { useMemo, useState } from 'react';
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
  ChevronLeft,
  ChevronRight,
  Clock,
} from 'lucide-react';
import { Button } from '../../../components/common/Button';
import { EmptyState } from '../../../components/common/EmptyState';
import type {
  FailureReport,
  FailureSeverity,
  Machine,
  MaintenanceIntervention,
  MaintenanceTechnician,
} from '../../../api/types';
import {
  FAILURE_SEVERITY_LABELS,
  formatElapsedSince,
  formatMaintenanceDateTime,
} from '../maintenance.types';

export interface ActiveInterventionItem {
  report: FailureReport;
  intervention: MaintenanceIntervention | null;
}

export interface InterventionsTabProps {
  items: ActiveInterventionItem[];
  machinesById: Record<string, Machine>;
  workersById: Record<string, MaintenanceTechnician>;
  canIntervene: boolean;
  onFinishIntervention: (
    intervention: MaintenanceIntervention,
    report: FailureReport,
  ) => void;
  onOpenDetail: (report: FailureReport) => void;
}

const SEVERITY_WEIGHT: Record<FailureSeverity, number> = {
  LOW: 1,
  MEDIUM: 2,
  HIGH: 3,
  CRITICAL: 4,
};

const PAGE_SIZE = 10;
const colHelper = createColumnHelper<ActiveInterventionItem>();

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

export const InterventionsTab: React.FC<InterventionsTabProps> = ({
  items,
  machinesById,
  workersById,
  canIntervene,
  onFinishIntervention,
  onOpenDetail,
}) => {
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const columns = useMemo(
    () => [
      colHelper.accessor((row) => row.report.symptomDescription, {
        id: 'report',
        header: 'Falla y Reporte',
        cell: (info) => {
          const { report } = info.row.original;
          return (
            <div className="meca-mnt-symptom">
              <div>{report.symptomDescription}</div>
              <div style={{ marginTop: '4px' }}>
                <span className="meca-mnt-id-chip" title={report.code}>
                  {report.code}
                </span>
              </div>
            </div>
          );
        },
      }),
      colHelper.accessor(
        (row) => {
          const m = machinesById[row.report.machineId];
          return m ? `${m.name} ${m.code}` : row.report.machineId;
        },
        {
          id: 'machine',
          header: 'Máquina',
          cell: (info) => {
            const { report } = info.row.original;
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
      colHelper.accessor((row) => SEVERITY_WEIGHT[row.report.severity] ?? 0, {
        id: 'severity',
        header: 'Severidad',
        cell: (info) => {
          const sev = info.row.original.report.severity;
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
      colHelper.accessor(
        (row) => {
          const workerId =
            row.intervention?.technicianWorkerId ||
            row.report.assignedToWorkerId;
          const worker = workerId ? workersById[workerId] : undefined;
          return (
            row.intervention?.technicianWorkerDisplay ||
            row.report.assignedToWorkerDisplay ||
            (worker ? `${worker.firstName} ${worker.lastName}` : '')
          );
        },
        {
          id: 'technician',
          header: 'Técnico',
          cell: (info) => {
            const { report, intervention } = info.row.original;
            const workerId =
              intervention?.technicianWorkerId || report.assignedToWorkerId;
            const worker = workerId ? workersById[workerId] : undefined;
            const display =
              intervention?.technicianWorkerDisplay ||
              report.assignedToWorkerDisplay ||
              (worker ? `${worker.firstName} ${worker.lastName}` : null);

            return display ? (
              <div className="meca-mnt-technician-cell">{display}</div>
            ) : (
              <span className="meca-mnt-muted-value">
                {workerId || 'Sin asignar'}
              </span>
            );
          },
        },
      ),
      colHelper.accessor((row) => row.intervention?.startedAt || '', {
        id: 'startedAt',
        header: 'Inicio',
        cell: (info) => (
          <span className="meca-mnt-date">
            {formatMaintenanceDateTime(
              info.row.original.intervention?.startedAt,
            )}
          </span>
        ),
      }),
      colHelper.accessor((row) => row.intervention?.startedAt || '', {
        id: 'elapsed',
        header: 'Tiempo transcurrido',
        cell: (info) => (
          <span className="meca-mnt-elapsed">
            <Clock size={12} aria-hidden="true" />
            <span>
              {formatElapsedSince(info.row.original.intervention?.startedAt)}
            </span>
          </span>
        ),
      }),
      colHelper.display({
        id: 'actions',
        header: 'Acciones',
        cell: (info) => {
          const { report, intervention } = info.row.original;
          return (
            <div className="meca-mnt-actions-cell">
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={() => onOpenDetail(report)}
              >
                Detalle
              </Button>
              {canIntervene && intervention && (
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={() => onFinishIntervention(intervention, report)}
                  data-testid={`btn-tab-finish-${intervention.id}`}
                >
                  Finalizar
                </Button>
              )}
            </div>
          );
        },
      }),
    ],
    [
      canIntervene,
      machinesById,
      onFinishIntervention,
      onOpenDetail,
      workersById,
    ],
  );

  const table = useReactTable({
    data: items,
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

  if (items.length === 0) {
    return (
      <section data-testid="maintenance-interventions-tab">
        <EmptyState
          title="Sin intervenciones activas"
          message="Actualmente no hay órdenes técnicas en ejecución dentro de este alcance."
        />
      </section>
    );
  }

  const pageRows = table.getRowModel().rows;
  const total = items.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const start = currentPage * pagination.pageSize + 1;
  const end = Math.min(total, (currentPage + 1) * pagination.pageSize);

  return (
    <section
      data-testid="maintenance-interventions-tab"
      className="meca-mnt-table-card"
    >
      <table
        className="meca-mnt-table"
        data-testid="active-interventions-table"
        aria-label="Intervenciones activas"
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
              data-testid={`active-intervention-row-${row.original.report.id}`}
            >
              {row.getVisibleCells().map((cell) => (
                <td key={cell.id}>
                  {flexRender(cell.column.columnDef.cell, cell.getContext())}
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
          aria-label="Paginación de intervenciones activas"
        >
          <span
            className="meca-mnt-pagination-info"
            data-testid="interventions-pagination-info"
          >
            Mostrando{' '}
            <strong>
              {start}–{end}
            </strong>{' '}
            de <strong>{total}</strong> · Página{' '}
            <strong>{currentPage + 1}</strong> de <strong>{pageCount}</strong>
          </span>
          <div className="meca-mnt-pagination-actions">
            <Button
              type="button"
              variant="secondary"
              size="sm"
              data-testid="interventions-prev-page"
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
              data-testid="interventions-next-page"
              onClick={() => table.nextPage()}
              disabled={!table.getCanNextPage()}
            >
              Siguiente
              <ChevronRight size={14} aria-hidden="true" />
            </Button>
          </div>
        </div>
      )}
    </section>
  );
};
