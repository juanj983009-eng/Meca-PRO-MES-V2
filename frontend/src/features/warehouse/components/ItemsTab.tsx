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
  Layers,
  MinusCircle,
  PackageSearch,
  Pencil,
  Search,
} from 'lucide-react';
import type { Item } from '../../../api/types';
import { ITEM_TYPE_LABELS } from '../warehouse.types';
import { MecaSelect } from '../../../components/common/MecaSelect';

export interface ItemsTabProps {
  items: Item[];
  loading: boolean;
  error?: string | null;
  onRetry?: () => void;
  canManageItems: boolean;
  onOpenCreateItem: () => void;
  onEditItem: (item: Item) => void;
}

const columnHelper = createColumnHelper<Item>();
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

export const ItemsTab: React.FC<ItemsTabProps> = ({
  items,
  loading,
  error = null,
  onRetry,
  canManageItems,
  onOpenCreateItem,
  onEditItem,
}) => {
  const [search, setSearch] = useState<string>('');
  const [selectedType, setSelectedType] = useState<string>('');
  const [selectedActive, setSelectedActive] = useState<string>('');
  const [sorting, setSorting] = useState<SortingState>([
    { id: 'code', desc: false },
  ]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const filteredItems = useMemo(() => {
    const term = search.trim().toLowerCase();
    return items.filter((item) => {
      if (selectedType && item.itemType !== selectedType) {
        return false;
      }
      if (selectedActive === 'true' && !item.active) {
        return false;
      }
      if (selectedActive === 'false' && item.active) {
        return false;
      }
      if (!term) return true;
      const matchesCode = item.code.toLowerCase().includes(term);
      const matchesName = item.name.toLowerCase().includes(term);
      const matchesDesc = item.description
        ? item.description.toLowerCase().includes(term)
        : false;
      return matchesCode || matchesName || matchesDesc;
    });
  }, [items, selectedType, selectedActive, search]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [search, selectedType, selectedActive]);

  const columns = useMemo(() => {
    const baseCols = [
      columnHelper.accessor('code', {
        header: 'Código',
        cell: (info) => (
          <span className="meca-wh-recent-code">{info.getValue()}</span>
        ),
      }),
      columnHelper.accessor('name', {
        header: 'Artículo',
        cell: (info) => {
          const item = info.row.original;
          return (
            <div className="meca-wh-items-name-cell">
              <span className="meca-wh-items-name">{item.name}</span>
              {item.description && (
                <span className="meca-wh-items-desc">{item.description}</span>
              )}
            </div>
          );
        },
      }),
      columnHelper.accessor('itemType', {
        header: 'Tipo',
        cell: (info) => {
          const type = info.getValue();
          return (
            <span className="meca-wh-items-type-pill">
              {ITEM_TYPE_LABELS[type] || type}
            </span>
          );
        },
      }),
      columnHelper.accessor('unitOfMeasure', {
        header: 'Unidad de Medida',
        cell: (info) => (
          <span className="meca-wh-mono meca-wh-items-uom">
            {info.getValue()}
          </span>
        ),
      }),
      columnHelper.accessor((row) => (row.lotTracked ? 1 : 0), {
        id: 'lotTracked',
        header: 'Loteado',
        cell: (info) => {
          const isLotTracked = info.row.original.lotTracked;
          return isLotTracked ? (
            <span className="meca-wh-status-pill meca-wh-status-pill--info">
              <Layers size={12} aria-hidden="true" />
              <span>Sí · Por lote</span>
            </span>
          ) : (
            <span className="meca-wh-status-pill meca-wh-status-pill--muted">
              <span>No</span>
            </span>
          );
        },
      }),
      columnHelper.accessor('minStock', {
        header: 'Stock Mínimo',
        cell: (info) => (
          <span className="meca-wh-stock-qty">
            {info.getValue().toLocaleString()}
          </span>
        ),
        meta: { align: 'right' },
      }),
      columnHelper.accessor((row) => (row.active ? 1 : 0), {
        id: 'active',
        header: 'Estado',
        cell: (info) => {
          const isActive = info.row.original.active;
          return isActive ? (
            <span className="meca-wh-status-pill meca-wh-status-pill--ok">
              <CheckCircle2 size={12} aria-hidden="true" />
              <span>Activo</span>
            </span>
          ) : (
            <span className="meca-wh-status-pill meca-wh-status-pill--muted">
              <MinusCircle size={12} aria-hidden="true" />
              <span>Inactivo</span>
            </span>
          );
        },
      }),
    ];

    if (canManageItems) {
      return [
        ...baseCols,
        columnHelper.display({
          id: 'actions',
          header: 'Acciones',
          cell: (info) => {
            const item = info.row.original;
            return (
              <button
                type="button"
                className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm meca-wh-items-edit-btn"
                onClick={() => onEditItem(item)}
                data-testid={`btn-edit-item-${item.code}`}
              >
                <Pencil size={12} aria-hidden="true" />
                <span>Editar</span>
              </button>
            );
          },
          meta: { align: 'right' },
        }),
      ];
    }

    return baseCols;
  }, [canManageItems, onEditItem]);

  const table = useReactTable({
    data: filteredItems,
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
  const totalFiltered = filteredItems.length;
  const pageCount = Math.max(1, table.getPageCount());
  const currentPage = table.getState().pagination.pageIndex;
  const startIndex =
    totalFiltered === 0 ? 0 : currentPage * pagination.pageSize + 1;
  const endIndex = Math.min(
    totalFiltered,
    (currentPage + 1) * pagination.pageSize,
  );
  const hasActiveFilters = Boolean(
    search.trim() || selectedType || selectedActive,
  );

  const clearFilters = () => {
    setSearch('');
    setSelectedType('');
    setSelectedActive('');
  };

  return (
    <div
      className="meca-wh-section meca-wh-items-section"
      data-testid="tab-content-items"
    >
      {/* Toolbar de filtros */}
      <div
        className="meca-wh-stock-toolbar meca-wh-items-toolbar"
        role="region"
        aria-label="Filtros del catálogo de artículos"
      >
        <div className="meca-wh-stock-controls meca-wh-items-controls">
          <div className="meca-wh-stock-search-wrap meca-wh-items-search-wrap">
            <Search
              size={15}
              className="meca-wh-stock-search-icon"
              aria-hidden="true"
            />
            <input
              type="search"
              placeholder="Buscar por código, nombre o descripción..."
              aria-label="Buscar por código, nombre o descripción"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="meca-wh-input meca-wh-stock-search"
              data-testid="input-items-search"
            />
          </div>

          <div className="meca-wh-items-select">
            <MecaSelect
              size="sm"
              value={selectedType}
              onChange={setSelectedType}
              ariaLabel="Filtrar por tipo de artículo"
              testId="select-items-type"
              options={[
                { value: '', label: 'Todos los tipos' },
                ...Object.entries(ITEM_TYPE_LABELS).map(([val, label]) => ({
                  value: val,
                  label,
                })),
              ]}
            />
          </div>

          <div className="meca-wh-items-status-select">
            <MecaSelect
              size="sm"
              value={selectedActive}
              onChange={setSelectedActive}
              ariaLabel="Filtrar por estado"
              testId="select-items-status"
              options={[
                { value: '', label: 'Todos los estados' },
                { value: 'true', label: 'Activos' },
                { value: 'false', label: 'Inactivos' },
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
          data-testid="items-summary"
          aria-live="polite"
        >
          {totalFiltered === 0 ? (
            <span>0 artículos</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {startIndex}–{endIndex}
              </strong>{' '}
              de <strong>{totalFiltered}</strong>
              {hasActiveFilters && items.length !== totalFiltered
                ? ` (total: ${items.length})`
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
            Cargando catálogo de artículos...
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
      ) : filteredItems.length === 0 ? (
        <div className="meca-wh-panel meca-wh-empty-state">
          <PackageSearch
            size={24}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">
            {items.length === 0
              ? 'No hay artículos registrados en el catálogo.'
              : 'No se encontraron artículos para los filtros aplicados.'}
          </p>
          {items.length === 0 && canManageItems && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
              onClick={onOpenCreateItem}
            >
              Crear primer artículo
            </button>
          )}
          {hasActiveFilters && items.length > 0 && (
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
        <div className="meca-wh-panel meca-wh-items-table-panel">
          <div className="meca-wh-table-wrap">
            <table
              className="meca-wh-table meca-wh-items-table"
              aria-label="Catálogo de artículos"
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
                    data-testid={`item-row-${row.original.code}`}
                    className={!row.original.active ? 'is-inactive' : undefined}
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
              aria-label="Paginación de artículos"
            >
              <span className="meca-wh-pagination-info">
                Página <strong>{currentPage + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-wh-pagination-actions">
                <button
                  type="button"
                  data-testid="items-pagination-prev"
                  className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                  onClick={() => table.previousPage()}
                  disabled={!table.getCanPreviousPage()}
                >
                  <ChevronLeft size={14} aria-hidden="true" />
                  Anterior
                </button>
                <button
                  type="button"
                  data-testid="items-pagination-next"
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
