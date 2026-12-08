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
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  FileSearch,
  ListChecks,
  Plus,
  Search,
  ShieldAlert,
} from 'lucide-react';
import type {
  SigEvent,
  SigEventStatus,
  SigEventType,
  SigSeverity,
} from '../../../api/types';
import { EVENT_SEVERITY_LABELS, EVENT_TYPE_LABELS } from '../sig.types';

const SEVERITY_BADGE_CONFIG: Record<
  SigSeverity,
  { label: string; toneClass: string }
> = {
  LOW: { label: 'Baja', toneClass: 'meca-sig-pill--neutral' },
  MEDIUM: { label: 'Media', toneClass: 'meca-sig-pill--warning' },
  HIGH: { label: 'Alta', toneClass: 'meca-sig-pill--orange' },
  CRITICAL: { label: 'Crítica', toneClass: 'meca-sig-pill--danger' },
};

const EVENT_STATUS_CONFIG: Record<
  SigEventStatus,
  { label: string; toneClass: string }
> = {
  REPORTED: { label: 'Reportado', toneClass: 'meca-sig-pill--info' },
  UNDER_INVESTIGATION: {
    label: 'En investigación',
    toneClass: 'meca-sig-pill--warning',
  },
  ACTIONS_PENDING: {
    label: 'Acciones pendientes',
    toneClass: 'meca-sig-pill--orange',
  },
  CLOSED: { label: 'Cerrado', toneClass: 'meca-sig-pill--ok' },
  DISMISSED: { label: 'Desestimado', toneClass: 'meca-sig-pill--muted' },
};

export interface EventsTabProps {
  events: SigEvent[];
  loading: boolean;
  canManageEvents: boolean;
  canClose: boolean;
  onSelectEvent: (event: SigEvent) => void;
  onStartInvestigation: (eventId: string) => void;
  onOpenRequireActions: (event: SigEvent) => void;
  onOpenCloseEvent: (event: SigEvent) => void;
  onOpenDismissEvent: (event: SigEvent) => void;
  onOpenCreateActionForEvent: (eventId: string) => void;
}

const columnHelper = createColumnHelper<SigEvent>();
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

export const EventsTab: React.FC<EventsTabProps> = ({
  events,
  loading,
  canManageEvents,
  canClose,
  onSelectEvent,
  onStartInvestigation,
  onOpenRequireActions,
  onOpenCloseEvent,
  onOpenDismissEvent,
  onOpenCreateActionForEvent,
}) => {
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [filterType, setFilterType] = useState<string>('ALL');
  const [filterStatus, setFilterStatus] = useState<string>('ALL');
  const [filterSeverity, setFilterSeverity] = useState<string>('ALL');
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  // Metrics
  const metrics = useMemo(() => {
    let reported = 0;
    let underInvestigation = 0;
    let actionsPending = 0;
    let closed = 0;

    for (const ev of events) {
      if (ev.status === 'REPORTED') reported++;
      else if (ev.status === 'UNDER_INVESTIGATION') underInvestigation++;
      else if (ev.status === 'ACTIONS_PENDING') actionsPending++;
      else if (ev.status === 'CLOSED') closed++;
    }

    return {
      total: events.length,
      reported,
      underInvestigation,
      actionsPending,
      closed,
    };
  }, [events]);

  const filteredEvents = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return events.filter((ev) => {
      if (filterType !== 'ALL' && ev.type !== filterType) return false;
      if (filterStatus !== 'ALL' && ev.status !== filterStatus) return false;
      if (filterSeverity !== 'ALL' && ev.severity !== filterSeverity)
        return false;

      if (!q) return true;
      return (
        ev.id.toLowerCase().includes(q) ||
        ev.title.toLowerCase().includes(q) ||
        ev.description.toLowerCase().includes(q)
      );
    });
  }, [events, filterType, filterStatus, filterSeverity, searchTerm]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [searchTerm, filterType, filterStatus, filterSeverity]);

  const columns = useMemo(
    () => [
      columnHelper.accessor('id', {
        header: 'ID',
        cell: (info) => {
          const id = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={id}
              aria-label={`Identificador completo: ${id}`}
              data-testid="cell-event-code"
            >
              {id.slice(0, 8)}…
            </span>
          );
        },
      }),
      columnHelper.accessor('type', {
        header: 'Tipo',
        cell: (info) => {
          const type = info.getValue();
          return (
            <span className="meca-sig-event-type">
              {EVENT_TYPE_LABELS[type as SigEventType] || type}
            </span>
          );
        },
      }),
      columnHelper.accessor('title', {
        header: 'Evento',
        cell: (info) => {
          const ev = info.row.original;
          return (
            <div className="meca-sig-event-title-cell">
              <span className="meca-sig-event-title">{ev.title}</span>
              {ev.description && (
                <span className="meca-sig-event-desc" title={ev.description}>
                  {ev.description}
                </span>
              )}
            </div>
          );
        },
      }),
      columnHelper.accessor('severity', {
        header: 'Severidad',
        cell: (info) => {
          const sev = info.getValue();
          const cfg = SEVERITY_BADGE_CONFIG[sev] || {
            label: EVENT_SEVERITY_LABELS[sev] || sev,
            toneClass: 'meca-sig-pill--neutral',
          };
          const fullLabel = EVENT_SEVERITY_LABELS[sev] || cfg.label;
          return (
            <span
              className={`meca-sig-pill ${cfg.toneClass}`}
              title={fullLabel}
            >
              {sev === 'CRITICAL' || sev === 'HIGH' ? (
                <AlertTriangle size={12} aria-hidden="true" />
              ) : (
                <span className="meca-sig-pill-dot" aria-hidden="true" />
              )}
              <span>{cfg.label}</span>
            </span>
          );
        },
      }),
      columnHelper.accessor('occurredAt', {
        header: 'Fecha',
        cell: (info) => {
          const d = new Date(info.getValue());
          return (
            <span className="meca-sig-event-date">
              {d.toLocaleDateString()}{' '}
              {d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
            </span>
          );
        },
      }),
      columnHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => {
          const status = info.getValue();
          const cfg = EVENT_STATUS_CONFIG[status] || {
            label: status,
            toneClass: 'meca-sig-pill--neutral',
          };
          return (
            <span className={`meca-sig-pill ${cfg.toneClass}`}>
              {status === 'CLOSED' ? (
                <CheckCircle2 size={12} aria-hidden="true" />
              ) : status === 'DISMISSED' ? (
                <Ban size={12} aria-hidden="true" />
              ) : status === 'ACTIONS_PENDING' ? (
                <Clock size={12} aria-hidden="true" />
              ) : (
                <span className="meca-sig-pill-dot" aria-hidden="true" />
              )}
              <span>{cfg.label}</span>
            </span>
          );
        },
      }),
      columnHelper.display({
        id: 'operations',
        header: 'Acciones',
        cell: (info) => {
          const ev = info.row.original;
          return (
            <div className="meca-sig-actions-cell">
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-ghost meca-sig-btn-sm meca-sig-btn-detail"
                onClick={() => onSelectEvent(ev)}
                data-testid={`btn-view-event-${ev.id}`}
                title="Ver detalle del evento"
              >
                <Eye size={13} aria-hidden="true" />
                <span>Detalle</span>
              </button>

              {ev.status === 'REPORTED' && canManageEvents && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onStartInvestigation(ev.id)}
                  data-testid={`btn-start-investigation-${ev.id}`}
                >
                  Investigar
                </button>
              )}

              {ev.status === 'UNDER_INVESTIGATION' && canManageEvents && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onOpenRequireActions(ev)}
                  data-testid={`btn-require-actions-${ev.id}`}
                >
                  Requerir Acciones
                </button>
              )}

              {ev.status === 'ACTIONS_PENDING' && canManageEvents && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onOpenCreateActionForEvent(ev.id)}
                  data-testid={`btn-add-action-${ev.id}`}
                  title="Crear acción correctiva vinculada"
                >
                  <Plus size={13} aria-hidden="true" />
                  <span>Acción</span>
                </button>
              )}

              {ev.status === 'ACTIONS_PENDING' && canClose && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-sm"
                  onClick={() => onOpenCloseEvent(ev)}
                  data-testid={`btn-close-event-${ev.id}`}
                >
                  Cerrar
                </button>
              )}

              {(ev.status === 'REPORTED' ||
                ev.status === 'UNDER_INVESTIGATION') &&
                canClose && (
                  <button
                    type="button"
                    className="meca-sig-btn meca-sig-btn-danger meca-sig-btn-sm"
                    onClick={() => onOpenDismissEvent(ev)}
                    data-testid={`btn-dismiss-event-${ev.id}`}
                  >
                    Desestimar
                  </button>
                )}
            </div>
          );
        },
        meta: { align: 'right' },
      }),
    ],
    [
      canClose,
      canManageEvents,
      onOpenCloseEvent,
      onOpenCreateActionForEvent,
      onOpenDismissEvent,
      onOpenRequireActions,
      onSelectEvent,
      onStartInvestigation,
    ],
  );

  const table = useReactTable({
    data: filteredEvents,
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
  const totalFiltered = filteredEvents.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const startIndex =
    totalFiltered === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const endIndex = Math.min(
    totalFiltered,
    (currentPage + 1) * pagination.pageSize,
  );
  const hasActiveFilters = Boolean(
    searchTerm.trim() ||
    filterType !== 'ALL' ||
    filterSeverity !== 'ALL' ||
    filterStatus !== 'ALL',
  );

  const clearFilters = () => {
    setSearchTerm('');
    setFilterType('ALL');
    setFilterSeverity('ALL');
    setFilterStatus('ALL');
  };

  return (
    <div
      style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
      data-testid="events-tab"
    >
      {/* Metrics Row */}
      <div className="meca-sig-metrics-grid" data-testid="events-metrics">
        <div className="meca-sig-metric-card meca-sig-metric-card--primary">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">
              <span className="meca-sig-metric-dot" aria-hidden="true" />
              Total Eventos
            </span>
            <ShieldAlert
              size={15}
              strokeWidth={1.9}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${metrics.total === 0 ? 'zero' : ''}`}
            data-testid="metric-total-events"
          >
            {metrics.total}
          </span>
          <span className="meca-sig-metric-subtext">
            Registrados en alcance
          </span>
        </div>

        <div
          className={`meca-sig-metric-card ${
            metrics.reported > 0
              ? 'meca-sig-metric-card--alert'
              : 'meca-sig-metric-card--slate'
          }`}
        >
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Reportados</span>
            <AlertTriangle
              size={15}
              strokeWidth={1.9}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${
              metrics.reported > 0 ? 'warning' : 'zero'
            }`}
            data-testid="metric-reported-events"
          >
            {metrics.reported}
          </span>
          <span className="meca-sig-metric-subtext">
            Pendientes de investigación
          </span>
        </div>

        <div className="meca-sig-metric-card meca-sig-metric-card--soft">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">En Investigación</span>
            <Activity
              size={15}
              strokeWidth={1.9}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${
              metrics.underInvestigation === 0 ? 'zero' : ''
            }`}
            data-testid="metric-investigating-events"
          >
            {metrics.underInvestigation}
          </span>
          <span className="meca-sig-metric-subtext">
            Análisis de causa raíz
          </span>
        </div>

        <div
          className={`meca-sig-metric-card ${
            metrics.actionsPending > 0
              ? 'meca-sig-metric-card--alert'
              : 'meca-sig-metric-card--calm'
          }`}
        >
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Acciones Pendientes</span>
            <Clock
              size={15}
              strokeWidth={1.9}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className={`meca-sig-metric-value ${
              metrics.actionsPending > 0 ? 'warning' : 'zero'
            }`}
            data-testid="metric-pending-actions-events"
          >
            {metrics.actionsPending}
          </span>
          <span className="meca-sig-metric-subtext">
            Seguimiento correctivo
          </span>
        </div>

        <div className="meca-sig-metric-card meca-sig-metric-card--charcoal">
          <div className="meca-sig-metric-head">
            <span className="meca-sig-metric-label">Cerrados</span>
            <CheckCircle2
              size={15}
              strokeWidth={2}
              className="meca-sig-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span
            className="meca-sig-metric-value"
            data-testid="metric-closed-events"
          >
            {metrics.closed}
          </span>
          <span className="meca-sig-metric-subtext">
            Verificados con eficacia
          </span>
        </div>
      </div>

      {/* Toolbar / Filters */}
      <div
        className="meca-sig-toolbar"
        role="region"
        aria-label="Filtros de eventos"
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
              placeholder="Buscar por código, título o texto..."
              aria-label="Buscar eventos por código, título o descripción"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              data-testid="events-search-input"
            />
          </div>

          <div style={{ minWidth: '175px' }}>
            <MecaSelect
              size="sm"
              ariaLabel="Filtrar por tipo de evento"
              value={filterType}
              onChange={setFilterType}
              testId="events-filter-type"
              options={[
                { value: 'ALL', label: 'Todos los Tipos' },
                ...Object.entries(EVENT_TYPE_LABELS).map(([k, label]) => ({
                  value: k,
                  label,
                })),
              ]}
            />
          </div>

          <div style={{ minWidth: '175px' }}>
            <MecaSelect
              size="sm"
              ariaLabel="Filtrar por severidad"
              value={filterSeverity}
              onChange={setFilterSeverity}
              testId="events-filter-severity"
              options={[
                { value: 'ALL', label: 'Todas las Severidades' },
                ...Object.entries(EVENT_SEVERITY_LABELS).map(([k, label]) => ({
                  value: k,
                  label,
                })),
              ]}
            />
          </div>

          <div style={{ minWidth: '175px' }}>
            <MecaSelect
              size="sm"
              ariaLabel="Filtrar por estado"
              value={filterStatus}
              onChange={setFilterStatus}
              testId="events-filter-status"
              options={[
                { value: 'ALL', label: 'Todos los Estados' },
                { value: 'REPORTED', label: 'Reportado' },
                { value: 'UNDER_INVESTIGATION', label: 'En Investigación' },
                { value: 'ACTIONS_PENDING', label: 'Acciones Pendientes' },
                { value: 'CLOSED', label: 'Cerrado' },
                { value: 'DISMISSED', label: 'Desestimado' },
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
          className="meca-sig-summary"
          data-testid="events-summary"
          aria-live="polite"
        >
          {totalFiltered === 0 ? (
            <span>0 eventos</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {startIndex}–{endIndex}
              </strong>{' '}
              de <strong>{totalFiltered}</strong>
              {hasActiveFilters && events.length !== totalFiltered
                ? ` (total: ${events.length})`
                : ''}
            </span>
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
            Cargando eventos de seguridad...
          </p>
        </div>
      ) : filteredEvents.length === 0 ? (
        <div
          className="meca-sig-panel meca-sig-empty-state"
          data-testid="events-empty-state"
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
            No se encontraron eventos de seguridad registrados con los criterios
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
            <table className="meca-sig-table" data-testid="events-table">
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
                  <tr key={row.id} data-testid={`event-row-${row.original.id}`}>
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
              aria-label="Paginación de eventos"
            >
              <span className="meca-sig-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-sig-pagination-actions">
                <button
                  type="button"
                  data-testid="events-pagination-prev"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </button>
                <button
                  type="button"
                  data-testid="events-pagination-next"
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
