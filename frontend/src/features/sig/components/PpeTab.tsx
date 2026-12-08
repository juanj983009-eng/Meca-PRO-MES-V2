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
  HardHat,
  MinusCircle,
  Plus,
  RefreshCw,
  RotateCcw,
  Search,
  ShieldCheck,
  Truck,
} from 'lucide-react';
import type {
  Item,
  SigPpeAssignment,
  SigPpeDefinition,
} from '../../../api/types';

export interface PpeDetailSelection {
  definition: SigPpeDefinition | null;
  item: Item | null;
  assignment?: SigPpeAssignment | null;
}

export interface PpeTabProps {
  definitions: SigPpeDefinition[];
  assignments: SigPpeAssignment[];
  loading: boolean;
  canManagePpe: boolean;
  onOpenDeliverPpe: () => void;
  onOpenCreateDefinition: () => void;
  onReturnPpe: (assignmentId: string) => void;
  onOpenReplacePpe: (assignment: SigPpeAssignment) => void;
  onOpenPpeDetail?: (selection: PpeDetailSelection) => void;
  warehouseItems?: Item[];
}

const PPE_STATUS_CONFIG: Record<string, { label: string; toneClass: string }> =
  {
    ACTIVE: { label: 'En custodia', toneClass: 'meca-sig-pill--ok' },
    DELIVERED: { label: 'En custodia', toneClass: 'meca-sig-pill--ok' },
    EXPIRED: { label: 'Vencido', toneClass: 'meca-sig-pill--danger' },
    RETURNED: { label: 'Devuelto', toneClass: 'meca-sig-pill--muted' },
    REPLACED: { label: 'Reemplazado', toneClass: 'meca-sig-pill--info' },
  };

const assignColHelper = createColumnHelper<SigPpeAssignment>();
const defColHelper = createColumnHelper<SigPpeDefinition>();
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

const formatWorkerDisplay = (workerId: string): string => {
  if (workerId.length > 16 && workerId.includes('-')) {
    return `${workerId.slice(0, 8)}…`;
  }
  return workerId;
};

export const PpeTab: React.FC<PpeTabProps> = ({
  definitions,
  assignments,
  loading,
  canManagePpe,
  onOpenDeliverPpe,
  onOpenCreateDefinition,
  onReturnPpe,
  onOpenReplacePpe,
  onOpenPpeDetail,
  warehouseItems = [],
}) => {
  const [subview, setSubview] = useState<'assignments' | 'definitions'>(
    'assignments',
  );
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [assignSorting, setAssignSorting] = useState<SortingState>([]);
  const [assignPagination, setAssignPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });
  const [defSorting, setDefSorting] = useState<SortingState>([]);
  const [defPagination, setDefPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const itemMap = useMemo(() => {
    const map = new Map<string, Item>();
    warehouseItems.forEach((i) => map.set(i.id, i));
    return map;
  }, [warehouseItems]);

  const defByItemMap = useMemo(() => {
    const map = new Map<string, SigPpeDefinition>();
    definitions.forEach((d) => {
      const existing = map.get(d.itemId);
      if (!existing || (!existing.active && d.active)) {
        map.set(d.itemId, d);
      }
    });
    return map;
  }, [definitions]);

  const filteredAssignments = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return assignments.filter((a) => {
      const effStatus = a.effectiveStatus || a.persistedStatus;
      if (statusFilter !== 'ALL') {
        if (statusFilter === 'DELIVERED') {
          if (effStatus !== 'ACTIVE') return false;
        } else if (effStatus !== statusFilter) {
          return false;
        }
      }
      if (!q) return true;
      const item = itemMap.get(a.itemId);
      const def = defByItemMap.get(a.itemId);
      const matchId = a.id.toLowerCase().includes(q);
      const matchWorker = a.workerId.toLowerCase().includes(q);
      const itemName = item?.name || def?.itemName || '';
      const itemCode = item?.code || def?.itemCode || '';
      const matchItem =
        itemName.toLowerCase().includes(q) ||
        itemCode.toLowerCase().includes(q);
      return Boolean(matchId || matchWorker || matchItem);
    });
  }, [assignments, statusFilter, searchTerm, itemMap]);

  const filteredDefinitions = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return definitions.filter((d) => {
      if (!q) return true;
      const item = itemMap.get(d.itemId);
      const matchCode = item?.code.toLowerCase().includes(q);
      const matchName = item?.name.toLowerCase().includes(q);
      const matchId = d.itemId.toLowerCase().includes(q);
      return Boolean(matchCode || matchName || matchId);
    });
  }, [definitions, searchTerm, itemMap]);

  useEffect(() => {
    setAssignPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
    setDefPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [searchTerm, statusFilter, subview]);

  const hasAnyOperation = useMemo(
    () =>
      canManagePpe &&
      filteredAssignments.some((ass) => {
        const effectiveStatus = ass.effectiveStatus || ass.persistedStatus;
        return (
          effectiveStatus === 'ACTIVE' || ass.persistedStatus === 'DELIVERED'
        );
      }),
    [canManagePpe, filteredAssignments],
  );

  const assignColumns = useMemo(() => {
    const baseCols = [
      assignColHelper.accessor('id', {
        header: 'ID Custodia',
        cell: (info) => {
          const id = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={id}
              aria-label={`Identificador completo de custodia: ${id}`}
              data-testid="cell-ppe-assignment-code"
            >
              {id.slice(0, 8)}…
            </span>
          );
        },
      }),
      assignColHelper.accessor(
        (row) => {
          const item = itemMap.get(row.itemId);
          const def = defByItemMap.get(row.itemId);
          const name = item?.name || def?.itemName;
          const code = item?.code || def?.itemCode;
          return name ? `${code || ''} ${name}`.trim() : row.itemId;
        },
        {
          id: 'ppeItem',
          header: 'Equipo de Protección (EPP)',
          cell: (info) => {
            const ass = info.row.original;
            const item = itemMap.get(ass.itemId) || null;
            const def = defByItemMap.get(ass.itemId) || null;
            const label =
              item?.name ||
              def?.itemName ||
              `Artículo (${ass.itemId.slice(0, 8)})`;
            const code = item?.code || def?.itemCode || ass.itemId.slice(0, 8);
            return (
              <div className="meca-sig-action-desc-cell">
                {onOpenPpeDetail ? (
                  <button
                    type="button"
                    className="meca-sig-ppe-link-btn"
                    onClick={() =>
                      onOpenPpeDetail({
                        definition: def,
                        item,
                        assignment: ass,
                      })
                    }
                    data-testid={`ppe-assignment-detail-btn-${ass.id}`}
                  >
                    {label}
                  </button>
                ) : (
                  <span className="meca-sig-action-desc">{label}</span>
                )}
                <span
                  className="meca-sig-action-note"
                  style={{ color: '#4f6671' }}
                >
                  {code}
                  {ass.notes ? ` · ${ass.notes}` : ''}
                </span>
              </div>
            );
          },
        },
      ),
      assignColHelper.accessor('workerId', {
        header: 'Trabajador Receptor',
        cell: (info) => {
          const workerId = info.getValue();
          return (
            <span
              className="meca-sig-id-chip"
              title={`ID trabajador: ${workerId}`}
              aria-label={`ID trabajador receptor: ${workerId}`}
            >
              {formatWorkerDisplay(workerId)}
            </span>
          );
        },
      }),
      assignColHelper.accessor('quantity', {
        header: 'Cantidad',
        cell: (info) => <span className="numeric-cell">{info.getValue()}</span>,
        meta: { align: 'right' },
      }),
      assignColHelper.accessor('deliveredAt', {
        header: 'Entrega',
        cell: (info) => (
          <span className="meca-sig-event-date">
            {new Date(info.getValue()).toLocaleDateString()}
          </span>
        ),
      }),
      assignColHelper.accessor((row) => row.expiresAt || '', {
        id: 'expiresAt',
        header: 'Vencimiento',
        cell: (info) => {
          const val = info.getValue();
          const eff = info.row.original.effectiveStatus;
          if (!val) {
            return (
              <span className="meca-sig-muted-value">Sin vencimiento</span>
            );
          }
          return (
            <span
              className="meca-sig-event-date"
              style={
                eff === 'EXPIRED'
                  ? { color: '#b42318', fontWeight: 700 }
                  : undefined
              }
            >
              {new Date(val).toLocaleDateString()}
            </span>
          );
        },
      }),
      assignColHelper.accessor(
        (row) => row.effectiveStatus || row.persistedStatus,
        {
          id: 'status',
          header: 'Estado',
          cell: (info) => {
            const status = info.getValue();
            const cfg = PPE_STATUS_CONFIG[status] || {
              label: status,
              toneClass: 'meca-sig-pill--neutral',
            };
            return (
              <span className={`meca-sig-pill ${cfg.toneClass}`}>
                {status === 'EXPIRED' ? (
                  <AlertTriangle size={12} aria-hidden="true" />
                ) : status === 'RETURNED' ? (
                  <RotateCcw size={12} aria-hidden="true" />
                ) : status === 'REPLACED' ? (
                  <RefreshCw size={12} aria-hidden="true" />
                ) : (
                  <CheckCircle2 size={12} aria-hidden="true" />
                )}
                <span>{cfg.label}</span>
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
      assignColHelper.display({
        id: 'operations',
        header: 'Operaciones',
        cell: (info) => {
          const ass = info.row.original;
          const effectiveStatus = ass.effectiveStatus || ass.persistedStatus;
          const canOperate =
            canManagePpe &&
            (effectiveStatus === 'ACTIVE' ||
              ass.persistedStatus === 'DELIVERED');

          if (!canOperate) {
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
                className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                onClick={() => onReturnPpe(ass.id)}
                data-testid={`btn-return-ppe-${ass.id}`}
                title="Marcar devolución a almacén"
              >
                <RotateCcw size={13} aria-hidden="true" />
                <span>Devolver</span>
              </button>

              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-sm"
                onClick={() => onOpenReplacePpe(ass)}
                data-testid={`btn-replace-ppe-${ass.id}`}
                title="Reemplazar por desgaste o vencimiento"
              >
                Reemplazar
              </button>
            </div>
          );
        },
        meta: { align: 'right' },
      }),
    ];
  }, [canManagePpe, hasAnyOperation, itemMap, onOpenReplacePpe, onReturnPpe]);

  const defColumns = useMemo(
    () => [
      defColHelper.accessor(
        (row) =>
          itemMap.get(row.itemId)?.name ||
          row.itemName ||
          `Artículo (${row.itemId.slice(0, 8)})`,
        {
          id: 'name',
          header: 'Equipo de Protección (EPP)',
          cell: (info) => {
            const def = info.row.original;
            const item = itemMap.get(def.itemId) || null;
            const code =
              item?.code || def.itemCode || def.id.slice(0, 8).toUpperCase();
            return (
              <div className="meca-sig-ppe-item-cell">
                {onOpenPpeDetail ? (
                  <button
                    type="button"
                    className="meca-sig-ppe-link-btn"
                    onClick={() =>
                      onOpenPpeDetail({
                        definition: def,
                        item,
                        assignment: null,
                      })
                    }
                    data-testid={`ppe-definition-detail-btn-${def.id}`}
                  >
                    {info.getValue()}
                  </button>
                ) : (
                  <span className="meca-sig-action-desc">
                    {info.getValue()}
                  </span>
                )}
                <span className="meca-sig-ppe-item-code">{code}</span>
              </div>
            );
          },
        },
      ),
      defColHelper.accessor(
        (row) =>
          itemMap.get(row.itemId)?.unitOfMeasure || row.unitOfMeasure || 'UND',
        {
          id: 'uom',
          header: 'Unidad',
          cell: (info) => <span className="code-cell">{info.getValue()}</span>,
        },
      ),
      defColHelper.accessor((row) => row.replacementDays ?? 0, {
        id: 'replacementDays',
        header: 'Vida Útil',
        cell: (info) => {
          const days = info.row.original.replacementDays;
          return days ? (
            <span className="numeric-cell">{days} días</span>
          ) : (
            <span className="meca-sig-muted-value">Sin definir</span>
          );
        },
        meta: { align: 'right' },
      }),
      defColHelper.accessor((row) => (row.requiresReturn ? 1 : 0), {
        id: 'requiresReturn',
        header: 'Requiere devolución',
        cell: (info) => {
          const req = info.row.original.requiresReturn;
          return (
            <span
              className={`meca-sig-pill ${
                req ? 'meca-sig-pill--info' : 'meca-sig-pill--neutral'
              }`}
              aria-label={
                req ? 'Requiere devolución: Sí' : 'Requiere devolución: No'
              }
            >
              <span className="meca-sig-pill-dot" aria-hidden="true" />
              <span>{req ? 'Sí' : 'No'}</span>
            </span>
          );
        },
      }),
      defColHelper.accessor((row) => (row.active ? 1 : 0), {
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
    [itemMap],
  );

  const assignTable = useReactTable({
    data: filteredAssignments,
    columns: assignColumns,
    state: {
      sorting: assignSorting,
      pagination: assignPagination,
    },
    onSortingChange: setAssignSorting,
    onPaginationChange: setAssignPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const defTable = useReactTable({
    data: filteredDefinitions,
    columns: defColumns,
    state: {
      sorting: defSorting,
      pagination: defPagination,
    },
    onSortingChange: setDefSorting,
    onPaginationChange: setDefPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const hasActiveFilters =
    subview === 'assignments'
      ? Boolean(searchTerm.trim() || statusFilter !== 'ALL')
      : Boolean(searchTerm.trim());

  const assignRows = assignTable.getRowModel().rows;
  const assignTotal = filteredAssignments.length;
  const assignPageCount = Math.max(1, assignTable.getPageCount());
  const assignCurrentPage = assignTable.getState().pagination.pageIndex;
  const assignStart =
    assignTotal === 0 ? 0 : assignCurrentPage * assignPagination.pageSize + 1;
  const assignEnd = Math.min(
    assignTotal,
    (assignCurrentPage + 1) * assignPagination.pageSize,
  );

  const defRows = defTable.getRowModel().rows;
  const defTotal = filteredDefinitions.length;
  const defPageCount = Math.max(1, defTable.getPageCount());
  const defCurrentPage = defTable.getState().pagination.pageIndex;
  const defStart =
    defTotal === 0 ? 0 : defCurrentPage * defPagination.pageSize + 1;
  const defEnd = Math.min(
    defTotal,
    (defCurrentPage + 1) * defPagination.pageSize,
  );

  return (
    <div
      style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
      data-testid="ppe-tab"
    >
      {/* Subview Selector */}
      <div className="meca-sig-subview-bar">
        <div className="meca-sig-subview-pills">
          <button
            type="button"
            className={`meca-sig-subview-pill ${subview === 'assignments' ? 'is-active' : ''}`}
            onClick={() => setSubview('assignments')}
            data-testid="subview-ppe-assignments"
          >
            <ShieldCheck size={15} aria-hidden="true" />
            <span>Entregas y Custodia de EPP ({assignments.length})</span>
          </button>

          <button
            type="button"
            className={`meca-sig-subview-pill ${subview === 'definitions' ? 'is-active' : ''}`}
            onClick={() => setSubview('definitions')}
            data-testid="subview-ppe-definitions"
          >
            <HardHat size={15} aria-hidden="true" />
            <span>Catálogo de EPPs ({definitions.length})</span>
          </button>
        </div>

        {canManagePpe && (
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-md"
              onClick={onOpenCreateDefinition}
              data-testid="btn-create-ppe-def-subview"
            >
              <Plus size={14} aria-hidden="true" />
              <span>Nuevo Tipo EPP</span>
            </button>
            <button
              type="button"
              className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
              onClick={onOpenDeliverPpe}
              data-testid="btn-deliver-ppe-subview"
            >
              <Truck size={14} aria-hidden="true" />
              <span>Entregar EPP</span>
            </button>
          </div>
        )}
      </div>

      {/* Toolbar / Search */}
      <div
        className="meca-sig-toolbar"
        role="region"
        aria-label="Filtros de EPP"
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
                subview === 'assignments'
                  ? 'Buscar por código, trabajador o EPP...'
                  : 'Buscar por código o nombre de EPP...'
              }
              aria-label="Buscar equipos de protección"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              data-testid="ppe-search-input"
            />
          </div>

          {subview === 'assignments' && (
            <div style={{ minWidth: '205px' }}>
              <MecaSelect
                size="sm"
                ariaLabel="Filtrar entregas por estado"
                value={statusFilter}
                onChange={setStatusFilter}
                testId="ppe-filter-status"
                options={[
                  { value: 'ALL', label: 'Todos los Estados' },
                  { value: 'DELIVERED', label: 'Entregado (En Custodia)' },
                  { value: 'EXPIRED', label: 'Vencido' },
                  { value: 'RETURNED', label: 'Devuelto' },
                  { value: 'REPLACED', label: 'Reemplazado' },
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
          data-testid="ppe-summary"
          aria-live="polite"
        >
          {subview === 'assignments' ? (
            assignTotal === 0 ? (
              <span>0 entregas</span>
            ) : (
              <span>
                Mostrando{' '}
                <strong>
                  {assignStart}–{assignEnd}
                </strong>{' '}
                de <strong>{assignTotal}</strong>
                {hasActiveFilters && assignments.length !== assignTotal
                  ? ` (total: ${assignments.length})`
                  : ''}
              </span>
            )
          ) : defTotal === 0 ? (
            <span>0 tipos</span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {defStart}–{defEnd}
              </strong>{' '}
              de <strong>{defTotal}</strong>
              {hasActiveFilters && definitions.length !== defTotal
                ? ` (total: ${definitions.length})`
                : ''}
            </span>
          )}
        </div>
      </div>

      {/* Subview 1: Deliveries & Custody */}
      {subview === 'assignments' &&
        (loading ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            role="status"
            aria-live="polite"
          >
            <p className="meca-sig-empty-title">Cargando entregas de EPP...</p>
          </div>
        ) : filteredAssignments.length === 0 ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            data-testid="ppe-assignments-empty"
          >
            <ShieldCheck
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-sig-empty-title">
              No se registran entregas de EPP con los criterios de búsqueda.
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
                data-testid="ppe-assignments-table"
                aria-label="Entregas y custodia de EPP"
              >
                <thead>
                  {assignTable.getHeaderGroups().map((hg) => (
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
                  {assignRows.map((row) => (
                    <tr
                      key={row.id}
                      data-testid={`ppe-assignment-row-${row.original.id}`}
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

            {assignTotal > assignPagination.pageSize && (
              <div
                className="meca-sig-pagination"
                role="navigation"
                aria-label="Paginación de entregas de EPP"
              >
                <span className="meca-sig-pagination-info">
                  Página <strong>{assignCurrentPage + 1}</strong> de{' '}
                  <strong>{assignPageCount}</strong>
                </span>
                <div className="meca-sig-pagination-actions">
                  <button
                    type="button"
                    data-testid="ppe-assignments-prev"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => assignTable.previousPage()}
                    disabled={!assignTable.getCanPreviousPage()}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </button>
                  <button
                    type="button"
                    data-testid="ppe-assignments-next"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => assignTable.nextPage()}
                    disabled={!assignTable.getCanNextPage()}
                  >
                    Siguiente
                    <ChevronRight size={14} aria-hidden="true" />
                  </button>
                </div>
              </div>
            )}
          </div>
        ))}

      {/* Subview 2: Definitions Catalog */}
      {subview === 'definitions' &&
        (loading ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            role="status"
            aria-live="polite"
          >
            <p className="meca-sig-empty-title">Cargando catálogo de EPP...</p>
          </div>
        ) : filteredDefinitions.length === 0 ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            data-testid="ppe-definitions-empty"
          >
            <HardHat
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-sig-empty-title">
              {definitions.length === 0
                ? 'No se registran definiciones de EPP.'
                : 'No se encontraron tipos de EPP para la búsqueda aplicada.'}
            </p>
            {searchTerm.trim() && definitions.length > 0 && (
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
                data-testid="ppe-definitions-table"
                aria-label="Catálogo de tipos de EPP"
              >
                <thead>
                  {defTable.getHeaderGroups().map((hg) => (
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
                  {defRows.map((row) => (
                    <tr
                      key={row.id}
                      data-testid={`ppe-def-row-${row.original.id}`}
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

            {defTotal > defPagination.pageSize && (
              <div
                className="meca-sig-pagination"
                role="navigation"
                aria-label="Paginación del catálogo de EPP"
              >
                <span className="meca-sig-pagination-info">
                  Página <strong>{defCurrentPage + 1}</strong> de{' '}
                  <strong>{defPageCount}</strong>
                </span>
                <div className="meca-sig-pagination-actions">
                  <button
                    type="button"
                    data-testid="ppe-definitions-prev"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => defTable.previousPage()}
                    disabled={!defTable.getCanPreviousPage()}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </button>
                  <button
                    type="button"
                    data-testid="ppe-definitions-next"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => defTable.nextPage()}
                    disabled={!defTable.getCanNextPage()}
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
