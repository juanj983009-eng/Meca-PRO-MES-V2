import React, { useMemo, useState } from 'react';
import {
  createColumnHelper,
  flexRender,
  getCoreRowModel,
  getSortedRowModel,
  type SortingState,
  useReactTable,
} from '@tanstack/react-table';
import {
  AlertTriangle,
  ArrowDown,
  ArrowLeftRight,
  ArrowRight,
  ArrowUp,
  ArrowUpDown,
} from 'lucide-react';
import type { InventoryMovement } from '../../../api/types';
import {
  MOVEMENT_TYPE_LABELS,
  getMovementTypeBadgeClass,
} from '../warehouse.types';

export interface RecentMovementsTableProps {
  movements: InventoryMovement[];
  loading?: boolean;
  error?: string | null;
  unavailableMessage?: string | null;
  onRetry?: () => void;
  onViewAll: () => void;
}

const columnHelper = createColumnHelper<InventoryMovement>();

export const RecentMovementsTable: React.FC<RecentMovementsTableProps> = ({
  movements,
  loading = false,
  error = null,
  unavailableMessage = null,
  onRetry,
  onViewAll,
}) => {
  const [sorting, setSorting] = useState<SortingState>([]);

  const recentMovements = useMemo(() => movements.slice(0, 5), [movements]);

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
      columnHelper.accessor((row) => row.reason || row.referenceType || '—', {
        id: 'reason',
        header: 'Motivo / Referencia',
        cell: (info) => (
          <span className="meca-wh-recent-reason">{info.getValue()}</span>
        ),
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
        header: 'Fecha',
        cell: (info) => {
          const raw = info.getValue();
          return (
            <span className="meca-wh-recent-date">
              {raw ? new Date(raw).toLocaleString() : '—'}
            </span>
          );
        },
      }),
    ],
    [],
  );

  // eslint-disable-next-line react-hooks/incompatible-library
  const table = useReactTable({
    data: recentMovements,
    columns,
    state: { sorting },
    onSortingChange: setSorting,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
  });

  return (
    <section
      className="meca-warehouse-section"
      data-testid="recent-movements-section"
      aria-labelledby="recent-movements-title"
    >
      <div className="meca-warehouse-section-head">
        <div className="meca-wh-recent-title-group">
          <h2
            id="recent-movements-title"
            className="meca-warehouse-section-title"
          >
            Últimos Movimientos de Inventario
          </h2>
          {recentMovements.length > 0 && (
            <span className="meca-wh-recent-scope-note">
              Mostrando {recentMovements.length}
              {movements.length > recentMovements.length
                ? ` de ${movements.length}`
                : ''}{' '}
              · ordenación local sobre estos registros
            </span>
          )}
        </div>

        <button
          type="button"
          className="meca-warehouse-section-link"
          data-testid="btn-view-all-movements"
          onClick={onViewAll}
        >
          <span>Ver historial completo</span>
          <ArrowRight size={14} aria-hidden="true" />
        </button>
      </div>

      {loading && recentMovements.length === 0 && (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-wh-empty-title">Cargando últimos movimientos...</p>
        </div>
      )}

      {error && !loading && (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          role="alert"
          data-testid="recent-movements-error"
        >
          <AlertTriangle
            size={22}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">
            No se pudieron cargar los movimientos
          </p>
          <p className="meca-wh-empty-sub">{error}</p>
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
      )}

      {!loading &&
        !error &&
        unavailableMessage &&
        recentMovements.length === 0 && (
          <div
            className="meca-wh-panel meca-wh-empty-state"
            data-testid="recent-movements-unavailable"
          >
            <AlertTriangle
              size={22}
              className="meca-wh-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-wh-empty-title">Movimientos no disponibles</p>
            <p className="meca-wh-empty-sub">{unavailableMessage}</p>
          </div>
        )}

      {!loading &&
        !error &&
        !unavailableMessage &&
        recentMovements.length === 0 && (
          <div className="meca-wh-panel meca-wh-empty-state">
            <ArrowLeftRight
              size={22}
              className="meca-wh-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-wh-empty-title">
              No se han registrado movimientos de inventario todavía.
            </p>
          </div>
        )}

      {!loading && !error && recentMovements.length > 0 && (
        <div className="meca-warehouse-table-container meca-warehouse-table-container--recent">
          <table
            className="meca-warehouse-table meca-wh-recent-table"
            data-testid="recent-movements-table"
          >
            <thead>
              {table.getHeaderGroups().map((headerGroup) => (
                <tr key={headerGroup.id}>
                  {headerGroup.headers.map((header) => {
                    const sorted = header.column.getIsSorted();
                    const ariaSort =
                      sorted === 'asc'
                        ? 'ascending'
                        : sorted === 'desc'
                          ? 'descending'
                          : 'none';
                    return (
                      <th key={header.id} scope="col" aria-sort={ariaSort}>
                        <button
                          type="button"
                          className={`meca-wh-sort-btn ${sorted ? 'is-sorted' : ''}`}
                          onClick={header.column.getToggleSortingHandler()}
                          aria-label={`Ordenar por ${String(header.column.columnDef.header)}`}
                        >
                          <span>
                            {flexRender(
                              header.column.columnDef.header,
                              header.getContext(),
                            )}
                          </span>
                          {sorted === 'asc' ? (
                            <ArrowUp size={13} aria-hidden="true" />
                          ) : sorted === 'desc' ? (
                            <ArrowDown size={13} aria-hidden="true" />
                          ) : (
                            <ArrowUpDown
                              size={13}
                              className="meca-wh-sort-idle"
                              aria-hidden="true"
                            />
                          )}
                        </button>
                      </th>
                    );
                  })}
                </tr>
              ))}
            </thead>
            <tbody>
              {table.getRowModel().rows.map((row) => (
                <tr key={row.id}>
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
        </div>
      )}
    </section>
  );
};
