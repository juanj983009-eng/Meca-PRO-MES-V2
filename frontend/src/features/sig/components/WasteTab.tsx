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
  AlertCircle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  MinusCircle,
  Plus,
  Recycle,
  Search,
  Trash2,
} from 'lucide-react';
import type {
  SigWasteRecord,
  SigWasteStatus,
  SigWasteType,
} from '../../../api/types';

export interface WasteTabProps {
  wasteTypes: SigWasteType[];
  wasteRecords: SigWasteRecord[];
  loading: boolean;
  canManageWaste: boolean;
  onOpenRecordWaste: () => void;
  onOpenCreateWasteType: () => void;
  onOpenDisposeWaste: (record: SigWasteRecord) => void;
  onOpenCancelWaste: (record: SigWasteRecord) => void;
}

const WASTE_STATUS_CONFIG: Record<
  SigWasteStatus,
  { label: string; toneClass: string }
> = {
  GENERATED: { label: 'Generado', toneClass: 'meca-sig-pill--warning' },
  DISPOSED: { label: 'Dispuesto', toneClass: 'meca-sig-pill--ok' },
  CANCELLED: { label: 'Anulado', toneClass: 'meca-sig-pill--muted' },
};

const recColHelper = createColumnHelper<SigWasteRecord>();
const typeColHelper = createColumnHelper<SigWasteType>();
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

export const WasteTab: React.FC<WasteTabProps> = ({
  wasteTypes,
  wasteRecords,
  loading,
  canManageWaste,
  onOpenRecordWaste,
  onOpenCreateWasteType,
  onOpenDisposeWaste,
  onOpenCancelWaste,
}) => {
  const [subview, setSubview] = useState<'records' | 'types'>('records');
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [sorting, setSorting] = useState<SortingState>([]);
  const [pagination, setPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });
  const [typeSorting, setTypeSorting] = useState<SortingState>([]);
  const [typePagination, setTypePagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const wasteTypeMap = useMemo(() => {
    const map = new Map<string, SigWasteType>();
    wasteTypes.forEach((t) => map.set(t.id, t));
    return map;
  }, [wasteTypes]);

  const filteredRecords = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return wasteRecords.filter((rec) => {
      if (statusFilter !== 'ALL' && rec.status !== statusFilter) return false;
      if (!q) return true;
      const type = wasteTypeMap.get(rec.wasteTypeId);
      const matchCode = rec.id.toLowerCase().includes(q);
      const matchName =
        type?.name.toLowerCase().includes(q) ||
        type?.code.toLowerCase().includes(q);
      const matchNotes = rec.notes
        ? rec.notes.toLowerCase().includes(q)
        : false;
      return Boolean(matchCode || matchName || matchNotes);
    });
  }, [wasteRecords, wasteTypeMap, statusFilter, searchTerm]);

  const filteredTypes = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return wasteTypes.filter((t) => {
      if (!q) return true;
      const matchCode = t.code.toLowerCase().includes(q);
      const matchName = t.name.toLowerCase().includes(q);
      return matchCode || matchName;
    });
  }, [wasteTypes, searchTerm]);

  useEffect(() => {
    setPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
    setTypePagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [searchTerm, statusFilter, subview]);

  const hasAnyOperation = useMemo(
    () =>
      canManageWaste &&
      filteredRecords.some((rec) => rec.status === 'GENERATED'),
    [canManageWaste, filteredRecords],
  );

  const recColumns = useMemo(() => {
    const baseCols = [
      recColHelper.accessor('id', {
        header: 'ID Registro',
        cell: (info) => {
          const id = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={id}
              aria-label={`Identificador completo de registro: ${id}`}
              data-testid="cell-waste-record-code"
            >
              {id.slice(0, 8)}…
            </span>
          );
        },
      }),
      recColHelper.accessor(
        (row) =>
          wasteTypeMap.get(row.wasteTypeId)?.name ||
          `Residuo (${row.wasteTypeId.slice(0, 8)})`,
        {
          id: 'wasteName',
          header: 'Residuo',
          cell: (info) => {
            const rec = info.row.original;
            const type = wasteTypeMap.get(rec.wasteTypeId);
            return (
              <div className="meca-sig-action-desc-cell">
                <span className="meca-sig-action-desc">{info.getValue()}</span>
                {(type?.code || rec.notes) && (
                  <span
                    className="meca-sig-action-note"
                    style={{ color: '#4f6671' }}
                  >
                    {type?.code ? type.code : ''}
                    {type?.code && rec.notes ? ' · ' : ''}
                    {rec.notes || ''}
                  </span>
                )}
              </div>
            );
          },
        },
      ),
      recColHelper.accessor(
        (row) => (wasteTypeMap.get(row.wasteTypeId)?.hazardous ? 1 : 0),
        {
          id: 'hazardous',
          header: 'Peligrosidad',
          cell: (info) => {
            const isHazardous = Boolean(
              wasteTypeMap.get(info.row.original.wasteTypeId)?.hazardous,
            );
            return isHazardous ? (
              <span
                className="meca-sig-pill meca-sig-pill--danger"
                data-testid="waste-hazardous-chip"
              >
                <AlertCircle size={12} aria-hidden="true" />
                <span>Peligroso</span>
              </span>
            ) : (
              <span className="meca-sig-pill meca-sig-pill--neutral">
                <span className="meca-sig-pill-dot" aria-hidden="true" />
                <span>No peligroso</span>
              </span>
            );
          },
        },
      ),
      recColHelper.accessor('quantity', {
        header: 'Cantidad',
        cell: (info) => {
          const rec = info.row.original;
          const uom = wasteTypeMap.get(rec.wasteTypeId)?.unitOfMeasure || 'KG';
          return (
            <span className="numeric-cell">
              <strong>{rec.quantity}</strong>{' '}
              <span style={{ fontWeight: 500, color: '#4f6671' }}>{uom}</span>
            </span>
          );
        },
        meta: { align: 'right' },
      }),
      recColHelper.accessor('recordedAt', {
        header: 'Generación',
        cell: (info) => (
          <span className="meca-sig-event-date">
            {new Date(info.getValue()).toLocaleDateString()}
          </span>
        ),
      }),
      recColHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => {
          const status = info.getValue();
          const cfg = WASTE_STATUS_CONFIG[status] || {
            label: status,
            toneClass: 'meca-sig-pill--neutral',
          };
          return (
            <span className={`meca-sig-pill ${cfg.toneClass}`}>
              {status === 'DISPOSED' ? (
                <CheckCircle2 size={12} aria-hidden="true" />
              ) : status === 'CANCELLED' ? (
                <Ban size={12} aria-hidden="true" />
              ) : (
                <Clock size={12} aria-hidden="true" />
              )}
              <span>{cfg.label}</span>
            </span>
          );
        },
      }),
      recColHelper.accessor(
        (row) => row.disposedAt || row.cancellationReason || '',
        {
          id: 'disposal',
          header: 'Disposición Final',
          cell: (info) => {
            const rec = info.row.original;
            if (rec.status === 'DISPOSED' && rec.disposedAt) {
              return (
                <span className="meca-sig-event-date">
                  Dispuesto: {new Date(rec.disposedAt).toLocaleDateString()}
                </span>
              );
            }
            if (rec.status === 'CANCELLED') {
              return (
                <span className="meca-sig-action-note meca-sig-action-note--danger">
                  {rec.cancellationReason
                    ? `Anulado: ${rec.cancellationReason}`
                    : 'Anulado'}
                </span>
              );
            }
            return (
              <span className="meca-sig-muted-value">
                Pendiente de disposición
              </span>
            );
          },
        },
      ),
    ];

    if (!hasAnyOperation) {
      return baseCols;
    }

    return [
      ...baseCols,
      recColHelper.display({
        id: 'operations',
        header: 'Operaciones',
        cell: (info) => {
          const rec = info.row.original;
          if (rec.status !== 'GENERATED' || !canManageWaste) {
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
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-sm"
                onClick={() => onOpenDisposeWaste(rec)}
                data-testid={`btn-dispose-waste-${rec.id}`}
                title="Registrar disposición final autorizada"
              >
                <CheckCircle2 size={13} aria-hidden="true" />
                <span>Disponer</span>
              </button>

              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-danger meca-sig-btn-sm"
                onClick={() => onOpenCancelWaste(rec)}
                data-testid={`btn-cancel-waste-${rec.id}`}
                title="Anular registro de residuo"
              >
                Anular
              </button>
            </div>
          );
        },
        meta: { align: 'right' },
      }),
    ];
  }, [
    canManageWaste,
    hasAnyOperation,
    onOpenCancelWaste,
    onOpenDisposeWaste,
    wasteTypeMap,
  ]);

  const recTable = useReactTable({
    data: filteredRecords,
    columns: recColumns,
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

  const typeColumns = useMemo(
    () => [
      typeColHelper.accessor('name', {
        header: 'Residuo',
        cell: (info) => {
          const wt = info.row.original;
          return (
            <div className="meca-sig-ppe-item-cell">
              <span className="meca-sig-action-desc">{wt.name}</span>
              <span className="meca-sig-ppe-item-code">{wt.code}</span>
            </div>
          );
        },
      }),
      typeColHelper.accessor('unitOfMeasure', {
        header: 'Unidad',
        cell: (info) => <span className="code-cell">{info.getValue()}</span>,
      }),
      typeColHelper.accessor((row) => (row.hazardous ? 1 : 0), {
        id: 'hazardous',
        header: 'Peligrosidad',
        cell: (info) => {
          const isHazardous = info.row.original.hazardous;
          return isHazardous ? (
            <span
              className="meca-sig-pill meca-sig-pill--danger"
              data-testid="waste-type-hazardous-chip"
            >
              <AlertCircle size={12} aria-hidden="true" />
              <span>Peligroso</span>
            </span>
          ) : (
            <span className="meca-sig-pill meca-sig-pill--neutral">
              <span className="meca-sig-pill-dot" aria-hidden="true" />
              <span>No peligroso</span>
            </span>
          );
        },
      }),
      typeColHelper.accessor((row) => (row.active ? 1 : 0), {
        id: 'active',
        header: 'Estado',
        cell: (info) => {
          const isActive = info.row.original.active;
          return isActive ? (
            <span className="meca-sig-pill meca-sig-pill--ok">
              <CheckCircle2 size={12} aria-hidden="true" />
              <span>Activo</span>
            </span>
          ) : (
            <span className="meca-sig-pill meca-sig-pill--muted">
              <MinusCircle size={12} aria-hidden="true" />
              <span>Inactivo</span>
            </span>
          );
        },
      }),
    ],
    [],
  );

  const typeTable = useReactTable({
    data: filteredTypes,
    columns: typeColumns,
    state: {
      sorting: typeSorting,
      pagination: typePagination,
    },
    onSortingChange: setTypeSorting,
    onPaginationChange: setTypePagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const recPageRows = recTable.getRowModel().rows;
  const recTotal = filteredRecords.length;
  const recPageCount = Math.max(1, recTable.getPageCount());
  const recCurrentPage = recTable.getState().pagination.pageIndex;
  const recStart =
    recTotal === 0 ? 0 : recCurrentPage * pagination.pageSize + 1;
  const recEnd = Math.min(recTotal, (recCurrentPage + 1) * pagination.pageSize);

  const typePageRows = typeTable.getRowModel().rows;
  const typeTotal = filteredTypes.length;
  const typePageCount = Math.max(1, typeTable.getPageCount());
  const typeCurrentPage = typeTable.getState().pagination.pageIndex;
  const typeStart =
    typeTotal === 0 ? 0 : typeCurrentPage * typePagination.pageSize + 1;
  const typeEnd = Math.min(
    typeTotal,
    (typeCurrentPage + 1) * typePagination.pageSize,
  );

  const hasActiveFilters =
    subview === 'records'
      ? Boolean(searchTerm.trim() || statusFilter !== 'ALL')
      : Boolean(searchTerm.trim());

  return (
    <div
      style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
      data-testid="waste-tab"
    >
      {/* Subview Selector */}
      <div className="meca-sig-subview-bar">
        <div className="meca-sig-subview-pills">
          <button
            type="button"
            className={`meca-sig-subview-pill ${subview === 'records' ? 'is-active' : ''}`}
            onClick={() => setSubview('records')}
            data-testid="subview-waste-records"
          >
            <Trash2 size={15} aria-hidden="true" />
            <span>Libro de Registro de Residuos ({wasteRecords.length})</span>
          </button>

          <button
            type="button"
            className={`meca-sig-subview-pill ${subview === 'types' ? 'is-active' : ''}`}
            onClick={() => setSubview('types')}
            data-testid="subview-waste-types"
          >
            <Recycle size={15} aria-hidden="true" />
            <span>Catálogo de Tipos de Residuo ({wasteTypes.length})</span>
          </button>
        </div>

        {canManageWaste && (
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-md"
              onClick={onOpenCreateWasteType}
              data-testid="btn-create-waste-type-subview"
            >
              <Plus size={14} aria-hidden="true" />
              <span>Nuevo Tipo Residuo</span>
            </button>
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
              onClick={onOpenRecordWaste}
              data-testid="btn-record-waste-subview"
            >
              <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
              <span>Registrar Generación</span>
            </button>
          </div>
        )}
      </div>

      {/* Toolbar / Search */}
      <div
        className="meca-sig-toolbar"
        role="region"
        aria-label="Filtros de residuos"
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
              placeholder={
                subview === 'records'
                  ? 'Buscar por código o tipo de residuo...'
                  : 'Buscar por código o nombre...'
              }
              aria-label="Buscar registros o tipos de residuos"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              data-testid="waste-search-input"
            />
          </div>

          {subview === 'records' && (
            <div style={{ minWidth: '220px' }}>
              <MecaSelect
                size="sm"
                ariaLabel="Filtrar registros por estado"
                value={statusFilter}
                onChange={setStatusFilter}
                testId="waste-filter-status"
                options={[
                  { value: 'ALL', label: 'Todos los Estados' },
                  {
                    value: 'GENERATED',
                    label: 'Generado (En Almacén Temporal)',
                  },
                  { value: 'DISPOSED', label: 'Dispuesto / Tratado' },
                  { value: 'CANCELLED', label: 'Anulado' },
                ]}
              />
            </div>
          )}

          {hasActiveFilters && (
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-ghost meca-sig-btn-sm"
              onClick={() => {
                setSearchTerm('');
                setStatusFilter('ALL');
              }}
            >
              Limpiar
            </button>
          )}
        </div>

        <div
          className="meca-sig-summary"
          data-testid="waste-summary"
          aria-live="polite"
        >
          {subview === 'records' ? (
            recTotal === 0 ? (
              <span>0 registros</span>
            ) : (
              <span>
                Mostrando{' '}
                <strong>
                  {recStart}–{recEnd}
                </strong>{' '}
                de <strong>{recTotal}</strong>
                {hasActiveFilters && wasteRecords.length !== recTotal
                  ? ` (total: ${wasteRecords.length})`
                  : ''}
              </span>
            )
          ) : typeTotal === 0 ? (
            <span>0 tipos</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {typeStart}–{typeEnd}
              </strong>{' '}
              de <strong>{typeTotal}</strong>
              {hasActiveFilters && wasteTypes.length !== typeTotal
                ? ` (total: ${wasteTypes.length})`
                : ''}
            </span>
          )}
        </div>
      </div>

      {/* Subview 1: Waste Records */}
      {subview === 'records' &&
        (loading ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            role="status"
            aria-live="polite"
          >
            <p className="meca-sig-empty-title">
              Cargando libro de residuos...
            </p>
          </div>
        ) : filteredRecords.length === 0 ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            data-testid="waste-records-empty"
          >
            <Trash2
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-sig-empty-title">
              No se registran residuos generados con los criterios de búsqueda.
            </p>
            {hasActiveFilters && (
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                onClick={() => {
                  setSearchTerm('');
                  setStatusFilter('ALL');
                }}
              >
                Restablecer filtros
              </button>
            )}
          </div>
        ) : (
          <div className="meca-sig-panel">
            <div className="meca-sig-table-container">
              <table
                className="meca-sig-table"
                data-testid="waste-records-table"
                aria-label="Libro de registro de residuos"
              >
                <thead>
                  {recTable.getHeaderGroups().map((hg) => (
                    <tr key={hg.id}>
                      {hg.headers.map((header) => {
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
                            className={
                              align === 'right' ? 'is-right' : undefined
                            }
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
                  {recPageRows.map((row) => (
                    <tr
                      key={row.id}
                      data-testid={`waste-record-row-${row.original.id}`}
                    >
                      {row.getVisibleCells().map((cell) => {
                        const align = (
                          cell.column.columnDef.meta as
                            { align?: string } | undefined
                        )?.align;
                        return (
                          <td
                            key={cell.id}
                            className={
                              align === 'right' ? 'is-right' : undefined
                            }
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

            {recTotal > pagination.pageSize && (
              <div
                className="meca-sig-pagination"
                role="navigation"
                aria-label="Paginación de registros de residuos"
              >
                <span className="meca-sig-pagination-info">
                  Página <strong>{recCurrentPage + 1}</strong> de{' '}
                  <strong>{recPageCount}</strong>
                </span>
                <div className="meca-sig-pagination-actions">
                  <button
                    type="button"
                    data-testid="waste-records-prev"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => recTable.previousPage()}
                    disabled={!recTable.getCanPreviousPage()}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </button>
                  <button
                    type="button"
                    data-testid="waste-records-next"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => recTable.nextPage()}
                    disabled={!recTable.getCanNextPage()}
                  >
                    Siguiente
                    <ChevronRight size={14} aria-hidden="true" />
                  </button>
                </div>
              </div>
            )}
          </div>
        ))}

      {/* Subview 2: Waste Types */}
      {subview === 'types' &&
        (loading ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            role="status"
            aria-live="polite"
          >
            <p className="meca-sig-empty-title">
              Cargando catálogo de residuos...
            </p>
          </div>
        ) : filteredTypes.length === 0 ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            data-testid="waste-types-empty"
          >
            <Recycle
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-sig-empty-title">
              {wasteTypes.length === 0
                ? 'No se registran tipos de residuos.'
                : 'No se encontraron tipos de residuos para la búsqueda aplicada.'}
            </p>
            {searchTerm.trim() && wasteTypes.length > 0 && (
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                onClick={() => setSearchTerm('')}
              >
                Restablecer búsqueda
              </button>
            )}
          </div>
        ) : (
          <div className="meca-sig-panel">
            <div className="meca-sig-table-container">
              <table
                className="meca-sig-table meca-sig-ppe-catalog-table"
                data-testid="waste-types-table"
                aria-label="Catálogo de tipos de residuo"
              >
                <thead>
                  {typeTable.getHeaderGroups().map((hg) => (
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
                                className={`meca-sig-sort-btn ${sortDir ? 'is-sorted' : ''}`}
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
                  {typePageRows.map((row) => (
                    <tr
                      key={row.id}
                      data-testid={`waste-type-row-${row.original.id}`}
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

            {typeTotal > typePagination.pageSize && (
              <div
                className="meca-sig-pagination"
                role="navigation"
                aria-label="Paginación del catálogo de tipos de residuo"
              >
                <span className="meca-sig-pagination-info">
                  Página <strong>{typeCurrentPage + 1}</strong> de{' '}
                  <strong>{typePageCount}</strong>
                </span>
                <div className="meca-sig-pagination-actions">
                  <button
                    type="button"
                    data-testid="waste-types-prev"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => typeTable.previousPage()}
                    disabled={!typeTable.getCanPreviousPage()}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </button>
                  <button
                    type="button"
                    data-testid="waste-types-next"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => typeTable.nextPage()}
                    disabled={!typeTable.getCanNextPage()}
                  >
                    Siguiente
                    <ChevronRight size={14} aria-hidden="true" />
                  </button>
                </div>
              </div>
            )}
          </div>
        ))}
    </div>
  );
};
