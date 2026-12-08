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
  FilterX,
  MapPin,
  MinusCircle,
  Warehouse as WarehouseIcon,
} from 'lucide-react';
import type { StorageLocation, Warehouse } from '../../../api/types';
import { WAREHOUSE_TYPE_LABELS } from '../warehouse.types';

export interface WarehousesTabProps {
  warehouses: Warehouse[];
  locations: StorageLocation[];
  loading: boolean;
  error?: string | null;
  onRetry?: () => void;
  canManageWarehouses: boolean;
  onOpenCreateWarehouse: () => void;
  onOpenCreateLocation: () => void;
}

const warehouseColumnHelper = createColumnHelper<Warehouse>();
const locationColumnHelper = createColumnHelper<StorageLocation>();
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

export const WarehousesTab: React.FC<WarehousesTabProps> = ({
  warehouses,
  locations,
  loading,
  error = null,
  onRetry,
  canManageWarehouses,
  onOpenCreateWarehouse,
  onOpenCreateLocation,
}) => {
  const [selectedWarehouseId, setSelectedWarehouseId] = useState<string>('');
  const [whSorting, setWhSorting] = useState<SortingState>([
    { id: 'code', desc: false },
  ]);
  const [whPagination, setWhPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });
  const [locSorting, setLocSorting] = useState<SortingState>([
    { id: 'code', desc: false },
  ]);
  const [locPagination, setLocPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const warehouseMap = useMemo(() => {
    const map = new Map<string, string>();
    warehouses.forEach((w) => map.set(w.id, w.name));
    return map;
  }, [warehouses]);

  const selectedWarehouse = useMemo(
    () => warehouses.find((w) => w.id === selectedWarehouseId) || null,
    [warehouses, selectedWarehouseId],
  );

  const activeLocations = useMemo(
    () =>
      selectedWarehouseId
        ? locations.filter((loc) => loc.warehouseId === selectedWarehouseId)
        : locations,
    [locations, selectedWarehouseId],
  );

  useEffect(() => {
    setLocPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [selectedWarehouseId]);

  const warehouseColumns = useMemo(
    () => [
      warehouseColumnHelper.accessor('code', {
        header: 'Código',
        cell: (info) => (
          <span className="meca-wh-recent-code">{info.getValue()}</span>
        ),
      }),
      warehouseColumnHelper.accessor('name', {
        header: 'Nombre',
        cell: (info) => (
          <span className="meca-wh-items-name">{info.getValue()}</span>
        ),
      }),
      warehouseColumnHelper.accessor('warehouseType', {
        header: 'Tipo',
        cell: (info) => {
          const type = info.getValue();
          return (
            <span className="meca-wh-items-type-pill">
              {WAREHOUSE_TYPE_LABELS[type] || type}
            </span>
          );
        },
      }),
      warehouseColumnHelper.accessor((row) => (row.active ? 1 : 0), {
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
    ],
    [],
  );

  const locationColumns = useMemo(
    () => [
      locationColumnHelper.accessor('code', {
        header: 'Código',
        cell: (info) => (
          <span className="meca-wh-recent-code">{info.getValue()}</span>
        ),
      }),
      locationColumnHelper.accessor('name', {
        header: 'Nombre',
        cell: (info) => (
          <span className="meca-wh-items-name">{info.getValue()}</span>
        ),
      }),
      locationColumnHelper.accessor(
        (row) => warehouseMap.get(row.warehouseId) || row.warehouseId,
        {
          id: 'warehouseName',
          header: 'Almacén',
          cell: (info) => (
            <span className="meca-wh-stock-loc-pill">{info.getValue()}</span>
          ),
        },
      ),
      locationColumnHelper.accessor((row) => (row.active ? 1 : 0), {
        id: 'active',
        header: 'Estado',
        cell: (info) => {
          const isActive = info.row.original.active;
          return isActive ? (
            <span className="meca-wh-status-pill meca-wh-status-pill--ok">
              <CheckCircle2 size={12} aria-hidden="true" />
              <span>Activa</span>
            </span>
          ) : (
            <span className="meca-wh-status-pill meca-wh-status-pill--muted">
              <MinusCircle size={12} aria-hidden="true" />
              <span>Inactiva</span>
            </span>
          );
        },
      }),
    ],
    [warehouseMap],
  );

  const whTable = useReactTable({
    data: warehouses,
    columns: warehouseColumns,
    state: {
      sorting: whSorting,
      pagination: whPagination,
    },
    onSortingChange: setWhSorting,
    onPaginationChange: setWhPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const locTable = useReactTable({
    data: activeLocations,
    columns: locationColumns,
    state: {
      sorting: locSorting,
      pagination: locPagination,
    },
    onSortingChange: setLocSorting,
    onPaginationChange: setLocPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const whPageRows = whTable.getRowModel().rows;
  const whPageCount = Math.max(1, whTable.getPageCount());
  const whCurrentPage = whTable.getState().pagination.pageIndex;

  const locPageRows = locTable.getRowModel().rows;
  const locPageCount = Math.max(1, locTable.getPageCount());
  const locCurrentPage = locTable.getState().pagination.pageIndex;

  return (
    <div
      className="meca-wh-section meca-wh-warehouses-section"
      data-testid="tab-content-warehouses"
    >
      {loading ? (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-wh-empty-title">
            Cargando almacenes y ubicaciones...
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
      ) : (
        <div className="meca-wh-warehouses-grid">
          {/* Almacenes registrados */}
          <section
            className="meca-wh-warehouses-col"
            aria-labelledby="heading-warehouses-list"
          >
            <div className="meca-wh-section-bar">
              <div className="meca-wh-section-title-wrap">
                <WarehouseIcon
                  size={16}
                  className="meca-wh-section-icon"
                  aria-hidden="true"
                />
                <h2
                  id="heading-warehouses-list"
                  className="meca-wh-section-title"
                >
                  Almacenes registrados
                </h2>
                <span
                  className="meca-wh-count-pill"
                  data-testid="warehouses-count"
                >
                  {warehouses.length}
                </span>
              </div>
              {warehouses.length > 0 && (
                <span className="meca-wh-section-hint">
                  Selecciona una fila para filtrar sus ubicaciones
                </span>
              )}
            </div>

            {warehouses.length === 0 ? (
              <div className="meca-wh-panel meca-wh-empty-state">
                <WarehouseIcon
                  size={24}
                  className="meca-wh-empty-icon"
                  aria-hidden="true"
                />
                <p className="meca-wh-empty-title">
                  No hay almacenes registrados
                </p>
                {canManageWarehouses && (
                  <button
                    type="button"
                    className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                    onClick={onOpenCreateWarehouse}
                  >
                    Crear primer almacén
                  </button>
                )}
              </div>
            ) : (
              <div className="meca-wh-panel">
                <div className="meca-wh-table-wrap">
                  <table
                    className="meca-wh-table meca-wh-warehouses-table"
                    aria-label="Almacenes registrados"
                  >
                    <thead>
                      {whTable.getHeaderGroups().map((headerGroup) => (
                        <tr key={headerGroup.id}>
                          {headerGroup.headers.map((header) => {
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
                                    className={`meca-wh-sort-btn ${sortDir ? 'is-sorted' : ''}`}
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
                      {whPageRows.map((row) => {
                        const wh = row.original;
                        const isSelected = selectedWarehouseId === wh.id;
                        return (
                          <tr
                            key={row.id}
                            data-testid={`warehouse-row-${wh.code}`}
                            className={`meca-wh-row-selectable ${isSelected ? 'is-selected' : ''}`}
                            tabIndex={0}
                            aria-selected={isSelected}
                            onClick={() =>
                              setSelectedWarehouseId((prev) =>
                                prev === wh.id ? '' : wh.id,
                              )
                            }
                            onKeyDown={(e) => {
                              if (e.key === 'Enter' || e.key === ' ') {
                                e.preventDefault();
                                setSelectedWarehouseId((prev) =>
                                  prev === wh.id ? '' : wh.id,
                                );
                              }
                            }}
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
                        );
                      })}
                    </tbody>
                  </table>
                </div>

                {warehouses.length > whPagination.pageSize && (
                  <div
                    className="meca-wh-pagination"
                    role="navigation"
                    aria-label="Paginación de almacenes"
                  >
                    <span className="meca-wh-pagination-info">
                      Página <strong>{whCurrentPage + 1}</strong> de{' '}
                      <strong>{whPageCount}</strong>
                    </span>
                    <div className="meca-wh-pagination-actions">
                      <button
                        type="button"
                        data-testid="warehouses-pagination-prev"
                        className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                        onClick={() => whTable.previousPage()}
                        disabled={!whTable.getCanPreviousPage()}
                      >
                        <ChevronLeft size={14} aria-hidden="true" />
                        Anterior
                      </button>
                      <button
                        type="button"
                        data-testid="warehouses-pagination-next"
                        className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                        onClick={() => whTable.nextPage()}
                        disabled={!whTable.getCanNextPage()}
                      >
                        Siguiente
                        <ChevronRight size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </section>

          {/* Ubicaciones de almacenamiento */}
          <section
            className="meca-wh-warehouses-col"
            aria-labelledby="heading-locations-list"
          >
            <div className="meca-wh-section-bar">
              <div className="meca-wh-section-title-wrap">
                <MapPin
                  size={16}
                  className="meca-wh-section-icon"
                  aria-hidden="true"
                />
                <h2
                  id="heading-locations-list"
                  className="meca-wh-section-title"
                >
                  Ubicaciones de almacenamiento
                </h2>
                <span
                  className="meca-wh-count-pill"
                  data-testid="locations-count"
                >
                  {activeLocations.length}
                  {selectedWarehouse ? ` / ${locations.length}` : ''}
                </span>
              </div>

              {selectedWarehouse && (
                <button
                  type="button"
                  className="meca-wh-btn meca-wh-btn-ghost meca-wh-btn-sm"
                  onClick={() => setSelectedWarehouseId('')}
                  data-testid="btn-clear-warehouse-filter"
                >
                  <FilterX size={13} aria-hidden="true" />
                  <span>Ver todas ({selectedWarehouse.code})</span>
                </button>
              )}
            </div>

            {activeLocations.length === 0 ? (
              <div className="meca-wh-panel meca-wh-empty-state">
                <MapPin
                  size={24}
                  className="meca-wh-empty-icon"
                  aria-hidden="true"
                />
                <p className="meca-wh-empty-title">
                  {selectedWarehouse
                    ? `No hay ubicaciones en ${selectedWarehouse.name}`
                    : 'No hay ubicaciones registradas'}
                </p>
                {selectedWarehouse ? (
                  <button
                    type="button"
                    className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                    onClick={() => setSelectedWarehouseId('')}
                  >
                    Ver todas las ubicaciones
                  </button>
                ) : (
                  canManageWarehouses && (
                    <button
                      type="button"
                      className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                      onClick={onOpenCreateLocation}
                    >
                      Crear primera ubicación
                    </button>
                  )
                )}
              </div>
            ) : (
              <div className="meca-wh-panel">
                <div className="meca-wh-table-wrap">
                  <table
                    className="meca-wh-table meca-wh-locations-table"
                    aria-label="Ubicaciones de almacenamiento"
                  >
                    <thead>
                      {locTable.getHeaderGroups().map((headerGroup) => (
                        <tr key={headerGroup.id}>
                          {headerGroup.headers.map((header) => {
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
                                    className={`meca-wh-sort-btn ${sortDir ? 'is-sorted' : ''}`}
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
                      {locPageRows.map((row) => (
                        <tr
                          key={row.id}
                          data-testid={`location-row-${row.original.code}`}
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
                </div>

                {activeLocations.length > locPagination.pageSize && (
                  <div
                    className="meca-wh-pagination"
                    role="navigation"
                    aria-label="Paginación de ubicaciones"
                  >
                    <span className="meca-wh-pagination-info">
                      Página <strong>{locCurrentPage + 1}</strong> de{' '}
                      <strong>{locPageCount}</strong>
                    </span>
                    <div className="meca-wh-pagination-actions">
                      <button
                        type="button"
                        data-testid="locations-pagination-prev"
                        className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                        onClick={() => locTable.previousPage()}
                        disabled={!locTable.getCanPreviousPage()}
                      >
                        <ChevronLeft size={14} aria-hidden="true" />
                        Anterior
                      </button>
                      <button
                        type="button"
                        data-testid="locations-pagination-next"
                        className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
                        onClick={() => locTable.nextPage()}
                        disabled={!locTable.getCanNextPage()}
                      >
                        Siguiente
                        <ChevronRight size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
};
