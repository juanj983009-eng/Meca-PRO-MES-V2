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
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  PackageSearch,
  Search,
} from 'lucide-react';
import type { StockBalance, Warehouse } from '../../../api/types';
import { MecaSelect } from '../../../components/common/MecaSelect';

export interface StockTabProps {
  stock: StockBalance[];
  warehouses: Warehouse[];
  loading: boolean;
  error?: string | null;
  onRetry?: () => void;
}

const columnHelper = createColumnHelper<StockBalance>();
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

export const StockTab: React.FC<StockTabProps> = ({
  stock,
  warehouses,
  loading,
  error = null,
  onRetry,
}) => {
  const [search, setSearch] = useState('');
  const [selectedWarehouseId, setSelectedWarehouseId] = useState<string>('');
  const [onlyLowStock, setOnlyLowStock] = useState(false);
  const [sorting, setSorting] = useState<SortingState>([
    { id: 'itemCode', desc: false },
  ]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const filteredStock = useMemo(() => {
    const q = search.trim().toLowerCase();
    return stock.filter((item) => {
      if (onlyLowStock && !item.lowStock) return false;
      if (selectedWarehouseId && item.warehouseId !== selectedWarehouseId) {
        return false;
      }
      if (!q) return true;
      return (
        item.itemCode.toLowerCase().includes(q) ||
        item.itemName.toLowerCase().includes(q) ||
        item.storageLocationCode.toLowerCase().includes(q) ||
        (item.lotNumber && item.lotNumber.toLowerCase().includes(q))
      );
    });
  }, [stock, search, selectedWarehouseId, onlyLowStock]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [search, selectedWarehouseId, onlyLowStock]);

  const columns = useMemo(
    () => [
      columnHelper.accessor('itemCode', {
        header: 'Artículo',
        cell: (info) => {
          const row = info.row.original;
          return (
            <div className="meca-wh-stock-item-cell">
              <span className="meca-wh-stock-item-code">{row.itemCode}</span>
              <span className="meca-wh-stock-item-name">{row.itemName}</span>
            </div>
          );
        },
      }),
      columnHelper.accessor('warehouseCode', {
        header: 'Almacén',
        cell: (info) => (
          <span className="meca-wh-stock-loc-pill">{info.getValue()}</span>
        ),
      }),
      columnHelper.accessor('storageLocationCode', {
        header: 'Ubicación',
        cell: (info) => (
          <span className="meca-wh-mono meca-wh-stock-location">
            {info.getValue()}
          </span>
        ),
      }),
      columnHelper.accessor((row) => row.lotNumber ?? '', {
        id: 'lotNumber',
        header: 'Lote',
        cell: (info) => {
          const lot = info.getValue();
          return lot ? (
            <span className="meca-wh-mono meca-wh-stock-lot">{lot}</span>
          ) : (
            <span className="meca-wh-stock-lot-empty">—</span>
          );
        },
      }),
      columnHelper.accessor('quantity', {
        header: 'Cantidad Total',
        cell: (info) => (
          <span className="meca-wh-stock-qty">
            {info.getValue().toLocaleString()}
          </span>
        ),
        meta: { align: 'right' },
      }),
      columnHelper.accessor('availableQty', {
        header: 'Disponible',
        cell: (info) => {
          const row = info.row.original;
          return (
            <span
              className={`meca-wh-stock-qty ${
                row.lowStock
                  ? 'meca-wh-stock-qty--low'
                  : 'meca-wh-stock-qty--available'
              }`}
            >
              {info.getValue().toLocaleString()}
            </span>
          );
        },
        meta: { align: 'right' },
      }),
      columnHelper.accessor((row) => (row.lowStock ? 1 : 0), {
        id: 'status',
        header: 'Estado Stock',
        cell: (info) => {
          const isLow = info.row.original.lowStock;
          return isLow ? (
            <span
              className="meca-wh-status-pill meca-wh-status-pill--danger meca-badge-warning"
              data-testid="stock-low-badge"
            >
              <AlertTriangle size={12} aria-hidden="true" />
              Stock bajo
            </span>
          ) : (
            <span className="meca-wh-status-pill meca-wh-status-pill--ok">
              <CheckCircle2 size={12} aria-hidden="true" />
              Normal
            </span>
          );
        },
      }),
    ],
    [],
  );

  const table = useReactTable({
    data: filteredStock,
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
  const totalFiltered = filteredStock.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const startIndex =
    totalFiltered === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const endIndex = Math.min(
    totalFiltered,
    (currentPage + 1) * pagination.pageSize,
  );
  const hasActiveFilters = Boolean(
    search.trim() || selectedWarehouseId || onlyLowStock,
  );

  const clearFilters = () => {
    setSearch('');
    setSelectedWarehouseId('');
    setOnlyLowStock(false);
  };

  return (
    <div
      data-testid="tab-content-stock"
      className="meca-wh-section meca-wh-stock-section"
    >
      {/* Toolbar de filtros compacta */}
      <div
        className="meca-wh-stock-toolbar"
        role="region"
        aria-label="Filtros de existencias"
      >
        <div className="meca-wh-stock-controls">
          <div className="meca-wh-stock-search-wrap">
            <Search
              size={15}
              className="meca-wh-stock-search-icon"
              aria-hidden="true"
            />
            <input
              data-testid="input-stock-search"
              type="search"
              className="meca-wh-input meca-wh-stock-search"
              placeholder="Buscar por artículo, ubicación o lote..."
              aria-label="Buscar por artículo, ubicación o lote"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>

          <div className="meca-wh-stock-select">
            <MecaSelect
              size="sm"
              testId="select-stock-warehouse"
              ariaLabel="Filtrar por almacén"
              value={selectedWarehouseId}
              onChange={setSelectedWarehouseId}
              options={[
                { value: '', label: 'Todos los almacenes' },
                ...warehouses.map((w) => ({
                  value: w.id,
                  label: `${w.code} — ${w.name}`,
                })),
              ]}
            />
          </div>

          <label
            className={`meca-wh-stock-low-toggle ${onlyLowStock ? 'is-active' : ''}`}
          >
            <input
              data-testid="checkbox-low-stock"
              type="checkbox"
              checked={onlyLowStock}
              onChange={(e) => setOnlyLowStock(e.target.checked)}
            />
            <span>Solo stock bajo mínimo</span>
          </label>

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
          data-testid="stock-summary"
          aria-live="polite"
        >
          {totalFiltered === 0 ? (
            <span>0 registros</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {startIndex}–{endIndex}
              </strong>{' '}
              de <strong>{totalFiltered}</strong>
              {hasActiveFilters && stock.length !== totalFiltered
                ? ` (total: ${stock.length})`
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
          <p className="meca-wh-empty-title">Cargando existencias...</p>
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
      ) : filteredStock.length === 0 ? (
        <div className="meca-wh-panel meca-wh-empty-state">
          <PackageSearch
            size={24}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">
            {stock.length === 0
              ? 'No hay existencias registradas.'
              : 'No se encontraron existencias para los filtros aplicados.'}
          </p>
          {hasActiveFilters && stock.length > 0 && (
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
        <div className="meca-wh-panel meca-wh-stock-table-panel">
          <div className="meca-wh-table-wrap">
            <table
              className="meca-wh-table meca-wh-stock-table"
              aria-label="Existencias de inventario"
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
                    className={
                      row.original.lowStock ? 'is-low-stock' : undefined
                    }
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
              aria-label="Paginación de existencias"
            >
              <span className="meca-wh-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-wh-pagination-actions">
                <button
                  type="button"
                  data-testid="stock-pagination-prev"
                  className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </button>
                <button
                  type="button"
                  data-testid="stock-pagination-next"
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
