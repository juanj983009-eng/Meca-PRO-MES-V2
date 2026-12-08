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
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Eye,
  FileSearch,
  Search,
} from 'lucide-react';
import type { InventoryMovement } from '../../../api/types';
import {
  MOVEMENT_STATUS_LABELS,
  MOVEMENT_TYPE_LABELS,
  getMovementTypeBadgeClass,
} from '../warehouse.types';

export interface MovementsTabProps {
  movements: InventoryMovement[];
  loading: boolean;
  error?: string | null;
  onRetry?: () => void;
  onViewDetail: (movement: InventoryMovement) => void;
}

const columnHelper = createColumnHelper<InventoryMovement>();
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
    <ArrowUpDown size={13} aria-hidden="true" className="meca-wh-sort-idle" />
  );
};

export const MovementsTab: React.FC<MovementsTabProps> = ({
  movements,
  loading,
  error = null,
  onRetry,
  onViewDetail,
}) => {
  const [search, setSearch] = useState<string>('');
  const [selectedType, setSelectedType] = useState<string>('');
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const filteredMovements = useMemo(() => {
    const term = search.trim().toLowerCase();
    return movements.filter((m) => {
      if (selectedType && m.movementType !== selectedType) {
        return false;
      }
      if (!term) return true;
      const matchesNum = m.movementNumber.toLowerCase().includes(term);
      const matchesReason = m.reason
        ? m.reason.toLowerCase().includes(term)
        : false;
      const matchesRef = m.referenceType
        ? m.referenceType.toLowerCase().includes(term)
        : false;
      return matchesNum || matchesReason || matchesRef;
    });
  }, [movements, selectedType, search]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [search, selectedType]);

  const columns = useMemo(
    () => [
      columnHelper.accessor('movementNumber', {
        header: 'N° Movimiento',
        cell: (info) => (
          <span className="meca-wh-recent-code">{info.getValue()}</span>
        ),
      }),
      columnHelper.accessor('movementType', {
        header: 'Tipo',
        cell: (info) => {
          const type = info.getValue();
          return (
            <span
              className={`meca-badge meca-badge-movement ${getMovementTypeBadgeClass(type)}`}
            >
              <span className="meca-wh-badge-dot" aria-hidden="true" />
              <span>{MOVEMENT_TYPE_LABELS[type] || type}</span>
            </span>
          );
        },
      }),
      columnHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => {
          const status = info.getValue();
          const label = MOVEMENT_STATUS_LABELS[status] || status;
          return (
            <span className="meca-wh-status-pill meca-wh-status-pill--ok">
              <CheckCircle2 size={12} aria-hidden="true" />
              <span>{label}</span>
            </span>
          );
        },
      }),
      columnHelper.accessor((row) => row.reason || row.referenceType || '—', {
        id: 'reason',
        header: 'Motivo / Referencia',
        cell: (info) => {
          const row = info.row.original;
          return (
            <div className="meca-wh-mov-reason-cell">
              <span className="meca-wh-recent-reason">
                {row.reason || row.referenceType || '—'}
              </span>
              {row.reason && row.referenceType && (
                <span className="meca-wh-mov-ref-sub">
                  {row.referenceType}
                  {row.referenceId ? ` · ${row.referenceId}` : ''}
                </span>
              )}
            </div>
          );
        },
      }),
      columnHelper.accessor((row) => (row.lines ? row.lines.length : 0), {
        id: 'linesCount',
        header: 'Líneas',
        cell: (info) => {
          const count = info.getValue();
          return (
            <span className="meca-wh-recent-lines">
              {count} {count === 1 ? 'ítem' : 'ítems'}
            </span>
          );
        },
      }),
      columnHelper.accessor((row) => row.occurredAt || row.createdAt, {
        id: 'occurredAt',
        header: 'Fecha y Hora',
        cell: (info) => (
          <span className="meca-wh-recent-date">
            {new Date(info.getValue()).toLocaleString()}
          </span>
        ),
      }),
      columnHelper.display({
        id: 'actions',
        header: 'Acciones',
        cell: (info) => {
          const movement = info.row.original;
          return (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm meca-wh-mov-detail-btn"
              onClick={() => onViewDetail(movement)}
              data-testid={`btn-view-detail-${movement.movementNumber}`}
            >
              <Eye size={13} aria-hidden="true" />
              <span>Ver detalle</span>
            </button>
          );
        },
        meta: { align: 'right' },
      }),
    ],
    [onViewDetail],
  );

  const table = useReactTable({
    data: filteredMovements,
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
  const totalFiltered = filteredMovements.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const startIndex =
    totalFiltered === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const endIndex = Math.min(
    totalFiltered,
    (currentPage + 1) * pagination.pageSize,
  );
  const hasActiveFilters = Boolean(search.trim() || selectedType);

  const clearFilters = () => {
    setSearch('');
    setSelectedType('');
  };

  return (
    <div
      className="meca-wh-section meca-wh-mov-section"
      data-testid="tab-content-movements"
    >
      {/* Toolbar de filtros */}
      <div
        className="meca-wh-stock-toolbar meca-wh-mov-toolbar"
        role="region"
        aria-label="Filtros de movimientos"
      >
        <div className="meca-wh-stock-controls meca-wh-mov-controls">
          <div className="meca-wh-stock-search-wrap meca-wh-mov-search-wrap">
            <Search
              size={15}
              className="meca-wh-stock-search-icon"
              aria-hidden="true"
            />
            <input
              type="search"
              placeholder="Buscar por número, motivo o referencia..."
              aria-label="Buscar por número de movimiento, motivo o referencia"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="meca-wh-input meca-wh-stock-search"
              data-testid="input-movements-search"
            />
          </div>

          <div className="meca-wh-mov-select">
            <MecaSelect
              size="sm"
              value={selectedType}
              onChange={setSelectedType}
              ariaLabel="Filtrar por tipo de movimiento"
              testId="select-movements-type"
              options={[
                { value: '', label: 'Todos los tipos de movimiento' },
                ...Object.entries(MOVEMENT_TYPE_LABELS).map(([val, label]) => ({
                  value: val,
                  label,
                })),
              ]}
            />
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-ghost meca-wh-btn-sm"
              onClick={clearFilters}
            >
              Limpiar
            </button>
          )}
        </div>

        <div
          className="meca-wh-stock-summary"
          data-testid="movements-summary"
          aria-live="polite"
        >
          {totalFiltered === 0 ? (
            <span>0 movimientos</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {startIndex}–{endIndex}
              </strong>{' '}
              de <strong>{totalFiltered}</strong>
              {hasActiveFilters && movements.length !== totalFiltered
                ? ` (total: ${movements.length})`
                : ''}
            </span>
          )}
        </div>
      </div>

      {/* Estados de carga, error, vacío o tabla */}
      {loading ? (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-wh-empty-title">
            Cargando historial de movimientos...
          </p>
        </div>
      ) : error ? (
        <div className="meca-wh-panel meca-wh-empty-state" role="alert">
          <AlertTriangle
            size={24}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">{error}</p>
          {onRetry && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
              onClick={onRetry}
            >
              Reintentar
            </button>
          )}
        </div>
      ) : filteredMovements.length === 0 ? (
        <div className="meca-wh-panel meca-wh-empty-state">
          <FileSearch
            size={24}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">
            {movements.length === 0
              ? 'No hay movimientos registrados.'
              : 'No se encontraron movimientos para los filtros aplicados.'}
          </p>
          {hasActiveFilters && movements.length > 0 && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
              onClick={clearFilters}
            >
              Restablecer filtros
            </button>
          )}
        </div>
      ) : (
        <div className="meca-wh-panel meca-wh-mov-table-panel">
          <div className="meca-wh-table-wrap">
            <table
              className="meca-wh-table meca-wh-mov-table"
              aria-label="Historial de movimientos de inventario"
            >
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
                              className={`meca-wh-sort-btn ${align === 'right' ? 'is-right' : ''} ${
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
                    data-testid={`movement-row-${row.original.movementNumber}`}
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
              className="meca-wh-pagination"
              role="navigation"
              aria-label="Paginación de movimientos"
            >
              <span className="meca-wh-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-wh-pagination-actions">
                <button
                  type="button"
                  data-testid="movements-pagination-prev"
                  className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </button>
                <button
                  type="button"
                  data-testid="movements-pagination-next"
                  className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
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
