import React, { useEffect, useMemo, useState } from 'react';
import { MecaSelect } from '../../../components/common/MecaSelect';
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
  Activity,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Ban,
  CheckCircle2,
  CheckSquare,
  ChevronLeft,
  ChevronRight,
  ClipboardCheck,
  Clock,
  FileSearch,
  ListChecks,
  Plus,
  Search,
} from 'lucide-react';
import type {
  SigCorrectiveAction,
  SigCorrectiveActionStatus,
} from '../../../api/types';

const ACTION_STATUS_CONFIG: Record<
  SigCorrectiveActionStatus,
  { label: string; toneClass: string }
> = {
  PENDING: { label: 'Pendiente', toneClass: 'meca-sig-pill--warning' },
  IN_PROGRESS: { label: 'En progreso', toneClass: 'meca-sig-pill--info' },
  COMPLETED: { label: 'Completada', toneClass: 'meca-sig-pill--orange' },
  VERIFIED: { label: 'Verificada', toneClass: 'meca-sig-pill--ok' },
  CANCELLED: { label: 'Cancelada', toneClass: 'meca-sig-pill--muted' },
};

export interface ActionsTabProps {
  actions: SigCorrectiveAction[];
  loading: boolean;
  canManageEvents: boolean;
  canClose: boolean;
  onStartAction: (actionId: string) => void;
  onOpenCompleteAction: (action: SigCorrectiveAction) => void;
  onOpenVerifyAction: (action: SigCorrectiveAction) => void;
  onOpenCancelAction: (action: SigCorrectiveAction) => void;
  onOpenCreateAction: () => void;
}

const columnHelper = createColumnHelper<SigCorrectiveAction>();
const PAGE_SIZE = 10;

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
    <ArrowUpDown size={13} aria-hidden="true" className="meca-sig-sort-idle" />
  );
};

export const ActionsTab: React.FC<ActionsTabProps> = ({
  actions,
  loading,
  canManageEvents,
  canClose,
  onStartAction,
  onOpenCompleteAction,
  onOpenVerifyAction,
  onOpenCancelAction,
  onOpenCreateAction,
}) => {
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [filterStatus, setFilterStatus] = useState<string>('ALL');
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  // Metrics
  const metrics = useMemo(() => {
    let pending = 0;
    let inProgress = 0;
    let completed = 0;
    let verified = 0;
    let cancelled = 0;

    for (const a of actions) {
      if (a.status === 'PENDING') pending++;
      else if (a.status === 'IN_PROGRESS') inProgress++;
      else if (a.status === 'COMPLETED') completed++;
      else if (a.status === 'VERIFIED') verified++;
      else if (a.status === 'CANCELLED') cancelled++;
    }

    return {
      total: actions.length,
      pending,
      inProgress,
      completed,
      verified,
      cancelled,
    };
  }, [actions]);

  const filteredActions = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return actions.filter((act) => {
      if (filterStatus !== 'ALL' && act.status !== filterStatus) return false;
      if (!q) return true;
      const matchesCode =
        act.id.toLowerCase().includes(q) ||
        act.eventId.toLowerCase().includes(q);
      const matchesDesc = act.description.toLowerCase().includes(q);
      const matchesWorker = (act.responsibleWorkerId || '')
        .toLowerCase()
        .includes(q);
      return matchesCode || matchesDesc || matchesWorker;
    });
  }, [actions, filterStatus, searchTerm]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [searchTerm, filterStatus]);

  const hasAnyOperation = useMemo(
    () =>
      filteredActions.some(
        (act) =>
          (act.status === 'PENDING' && (canManageEvents || canClose)) ||
          (act.status === 'IN_PROGRESS' && (canManageEvents || canClose)) ||
          (act.status === 'COMPLETED' && canClose),
      ),
    [filteredActions, canManageEvents, canClose],
  );

  const columns = useMemo(() => {
    const baseCols = [
      columnHelper.accessor('id', {
        header: 'ID Acción',
        cell: (info) => {
          const id = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={id}
              aria-label={`Identificador completo de acción: ${id}`}
              data-testid="cell-action-code"
            >
              {id.slice(0, 8)}…
            </span>
          );
        },
      }),
      columnHelper.accessor('eventId', {
        header: 'Evento',
        cell: (info) => {
          const eventId = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={eventId}
              aria-label={`Identificador completo de evento: ${eventId}`}
            >
              {eventId.slice(0, 8)}…
            </span>
          );
        },
      }),
      columnHelper.accessor('description', {
        header: 'Descripción',
        cell: (info) => {
          const act = info.row.original;
          return (
            <div className="meca-sig-action-desc-cell">
              <span className="meca-sig-action-desc">{act.description}</span>
              {act.verificationNotes && (
                <span className="meca-sig-action-note meca-sig-action-note--ok">
                  Verificación: {act.verificationNotes}
                </span>
              )}
              {act.cancellationReason && (
                <span className="meca-sig-action-note meca-sig-action-note--danger">
                  Cancelación: {act.cancellationReason}
                </span>
              )}
            </div>
          );
        },
      }),
      columnHelper.accessor((row) => row.responsibleWorkerId || '', {
        id: 'responsibleWorkerId',
        header: 'Responsable',
        cell: (info) => {
          const worker = info.getValue();
          return worker ? (
            <span className="meca-sig-action-worker">{worker}</span>
          ) : (
            <span className="meca-sig-muted-value">Sin asignar</span>
          );
        },
      }),
      columnHelper.accessor('dueDate', {
        header: 'Fecha Límite',
        cell: (info) => (
          <span className="meca-sig-event-date">{info.getValue()}</span>
        ),
      }),
      columnHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => {
          const status = info.getValue();
          const cfg = ACTION_STATUS_CONFIG[status] || {
            label: status,
            toneClass: 'meca-sig-pill--neutral',
          };
          return (
            <span className={`meca-sig-pill ${cfg.toneClass}`}>
              {status === 'VERIFIED' ? (
                <CheckCircle2 size={12} aria-hidden="true" />
              ) : status === 'CANCELLED' ? (
                <Ban size={12} aria-hidden="true" />
              ) : status === 'COMPLETED' ? (
                <ClipboardCheck size={12} aria-hidden="true" />
              ) : status === 'IN_PROGRESS' ? (
                <Activity size={12} aria-hidden="true" />
              ) : (
                <Clock size={12} aria-hidden="true" />
              )}
              <span>{cfg.label}</span>
            </span>
          );
        },
      }),
    ];

    if (!hasAnyOperation) {
      return baseCols;
    }

    return [
      ...baseCols,
      columnHelper.display({
        id: 'operations',
        header: 'Operaciones',
        cell: (info) => {
          const act = info.row.original;
          const canStart = act.status === 'PENDING' && canManageEvents;
          const canComplete = act.status === 'IN_PROGRESS' && canManageEvents;
          const canVerify = act.status === 'COMPLETED' && canClose;
          const canCancel =
            (act.status === 'PENDING' || act.status === 'IN_PROGRESS') &&
            canClose;

          if (!canStart && !canComplete && !canVerify && !canCancel) {
            return (
              <span
                className="meca-sig-muted-value"
                aria-label="Sin acciones disponibles"
              >
                —
              </span>
            );
          }

          return (
            <div className="meca-sig-actions-cell">
              {canStart && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onStartAction(act.id)}
                  data-testid={`btn-start-action-${act.id}`}
                >
                  Iniciar
                </button>
              )}

              {canComplete && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-sm"
                  onClick={() => onOpenCompleteAction(act)}
                  data-testid={`btn-complete-action-${act.id}`}
                >
                  Completar
                </button>
              )}

              {canVerify && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-sm"
                  onClick={() => onOpenVerifyAction(act)}
                  data-testid={`btn-verify-action-${act.id}`}
                >
                  Verificar
                </button>
              )}

              {canCancel && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-danger meca-sig-btn-sm"
                  onClick={() => onOpenCancelAction(act)}
                  data-testid={`btn-cancel-action-${act.id}`}
                >
                  Cancelar
                </button>
              )}
            </div>
          );
        },
        meta: { align: 'right' },
      }),
    ];
  }, [
    hasAnyOperation,
    canClose,
    canManageEvents,
    onOpenCancelAction,
    onOpenCompleteAction,
    onOpenVerifyAction,
    onStartAction,
  ]);

  const table = useReactTable({
    data: filteredActions,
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
  const totalFiltered = filteredActions.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const startIndex =
    totalFiltered === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const endIndex = Math.min(
    totalFiltered,
    (currentPage + 1) * pagination.pageSize,
  );
  const hasActiveFilters = Boolean(searchTerm.trim() || filterStatus !== 'ALL');

  const clearFilters = () => {
    setSearchTerm('');
    setFilterStatus('ALL');
  };

  return (
    <div
      style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
      data-testid="actions-tab"
    >
      {/* Metrics Row */}
      <div className="meca-sig-metrics-grid" data-testid="actions-metrics">
        <div className="meca-sig-metric-card meca-sig-metric-card--primary">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Total Acciones</span>
            <CheckSquare
              size={15}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className="meca-sig-metric-value"
            data-testid="metric-total-actions"
          >
            {metrics.total}
          </span>
          <span className="meca-sig-metric-subtext">Compromisos de mejora</span>
        </div>

        <div
          className={`meca-sig-metric-card ${
            metrics.pending > 0 ? 'meca-sig-metric-card--alert' : ''
          }`}
        >
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Pendientes</span>
            <Clock
              size={15}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${metrics.pending > 0 ? 'warning' : ''}`}
            data-testid="metric-pending-actions"
          >
            {metrics.pending}
          </span>
          <span className="meca-sig-metric-subtext">Por iniciar</span>
        </div>

        <div className="meca-sig-metric-card">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">En Progreso</span>
            <Activity
              size={15}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className="meca-sig-metric-value"
            data-testid="metric-inprogress-actions"
          >
            {metrics.inProgress}
          </span>
          <span className="meca-sig-metric-subtext">Implementación activa</span>
        </div>

        <div
          className={`meca-sig-metric-card ${
            metrics.completed > 0 ? 'meca-sig-metric-card--alert' : ''
          }`}
        >
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Por Verificar</span>
            <ClipboardCheck
              size={15}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${metrics.completed > 0 ? 'warning' : ''}`}
            data-testid="metric-completed-actions"
          >
            {metrics.completed}
          </span>
          <span className="meca-sig-metric-subtext">
            Completadas en espera de auditoría
          </span>
        </div>

        <div className="meca-sig-metric-card">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Verificadas</span>
            <CheckCircle2
              size={15}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className="meca-sig-metric-value"
            data-testid="metric-verified-actions"
          >
            {metrics.verified}
          </span>
          <span className="meca-sig-metric-subtext">Eficacia validada</span>
        </div>
      </div>

      {/* Toolbar / Filters */}
      <div
        className="meca-sig-toolbar"
        role="region"
        aria-label="Filtros de acciones correctivas"
      >
        <div className="meca-sig-filters">
          <div className="meca-sig-search-wrap">
            <Search
              size={15}
              className="meca-sig-search-icon"
              aria-hidden="true"
            />
            <input
              type="search"
              className="meca-sig-filter-input"
              placeholder="Buscar por código, descripción o responsable..."
              aria-label="Buscar acciones por código, descripción o responsable"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              data-testid="actions-search-input"
            />
          </div>

          <div style={{ minWidth: '170px' }}>
            <MecaSelect
              size="sm"
              ariaLabel="Filtrar por estado"
              value={filterStatus}
              onChange={setFilterStatus}
              testId="actions-filter-status"
              options={[
                { value: 'ALL', label: 'Todos los Estados' },
                { value: 'PENDING', label: 'Pendiente' },
                { value: 'IN_PROGRESS', label: 'En Progreso' },
                { value: 'COMPLETED', label: 'Completada' },
                { value: 'VERIFIED', label: 'Verificada' },
                { value: 'CANCELLED', label: 'Cancelada' },
              ]}
            />
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-ghost meca-sig-btn-sm"
              onClick={clearFilters}
            >
              Limpiar
            </button>
          )}
        </div>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '12px',
            flexWrap: 'wrap',
          }}
        >
          <div
            className="meca-sig-summary"
            data-testid="actions-summary"
            aria-live="polite"
          >
            {totalFiltered === 0 ? (
              <span>0 acciones</span>
            ) : (
              <span>
                Mostrando{' '}
                <strong>
                  {startIndex}–{endIndex}
                </strong>{' '}
                de <strong>{totalFiltered}</strong>
                {hasActiveFilters && actions.length !== totalFiltered
                  ? ` (total: ${actions.length})`
                  : ''}
              </span>
            )}
          </div>

          {canManageEvents && (
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
              onClick={onOpenCreateAction}
              data-testid="btn-create-action-header"
            >
              <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
              <span>Nueva Acción</span>
            </button>
          )}
        </div>
      </div>

      {/* Loading, Empty, or Table */}
      {loading ? (
        <div
          className="meca-sig-panel meca-sig-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-sig-empty-title">
            Cargando acciones correctivas...
          </p>
        </div>
      ) : filteredActions.length === 0 ? (
        <div
          className="meca-sig-panel meca-sig-empty-state"
          data-testid="actions-empty-state"
        >
          {hasActiveFilters ? (
            <FileSearch
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
          ) : (
            <ListChecks
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
          )}
          <p className="meca-sig-empty-title">
            No se encontraron acciones registradas con los criterios
            seleccionados.
          </p>
          {hasActiveFilters && (
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
              onClick={clearFilters}
            >
              Restablecer filtros
            </button>
          )}
        </div>
      ) : (
        <div className="meca-sig-panel">
          <div className="meca-sig-table-container">
            <table className="meca-sig-table" data-testid="actions-table">
              <thead>
                {table.getHeaderGroups().map((headerGroup) => (
                  <tr key={headerGroup.id}>
                    {headerGroup.headers.map((header) => {
                      const canSort = header.column.getCanSort();
                      const sortDir = header.column.getIsSorted();
                      const align = (
                        header.column.columnDef.meta as
                          { align?: string } | undefined
                      )?.align;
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
                          className={align === 'right' ? 'is-right' : undefined}
                        >
                          {canSort ? (
                            <button
                              type="button"
                              className={`meca-sig-sort-btn ${align === 'right' ? 'is-right' : ''} ${
                                sortDir ? 'is-sorted' : ''
                              }`}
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
                    data-testid={`action-row-${row.original.id}`}
                  >
                    {row.getVisibleCells().map((cell) => {
                      const align = (
                        cell.column.columnDef.meta as
                          { align?: string } | undefined
                      )?.align;
                      return (
                        <td
                          key={cell.id}
                          className={align === 'right' ? 'is-right' : undefined}
                        >
                          {flexRender(
                            cell.column.columnDef.cell,
                            cell.getContext(),
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {totalFiltered > pagination.pageSize && (
            <div
              className="meca-sig-pagination"
              role="navigation"
              aria-label="Paginación de acciones correctivas"
            >
              <span className="meca-sig-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-sig-pagination-actions">
                <button
                  type="button"
                  data-testid="actions-pagination-prev"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </button>
                <button
                  type="button"
                  data-testid="actions-pagination-next"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => table.nextPage()}
                  disabled={!table.getCanNextPage()}
                >
                  Siguiente
                  <ChevronRight size={14} aria-hidden="true" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
