import React, {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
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
  Archive,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  FileSpreadsheet,
  Plus,
  ShieldCheck,
} from 'lucide-react';
import type {
  SigRiskAssessment,
  SigRiskAssessmentItem,
  SigRiskAssessmentStatus,
  SigRiskLevel,
} from '../../../api/types';
import { getRiskLevelBadgeClass, RISK_LEVEL_LABELS } from '../sig.types';
import { MecaSelect } from '../../../components/common/MecaSelect';

export interface IpercTabProps {
  assessments: SigRiskAssessment[];
  selectedAssessment: SigRiskAssessment | null;
  items: SigRiskAssessmentItem[];
  loadingAssessments: boolean;
  loadingItems: boolean;
  canManageIperc: boolean;
  canClose: boolean;
  onSelectAssessment: (assessment: SigRiskAssessment) => void;
  onOpenCreateAssessment: () => void;
  onOpenAddItem: (assessmentId: string) => void;
  onCreateRevision: (assessmentId: string) => void;
  onOpenActivate: (assessment: SigRiskAssessment) => void;
  onArchive: (assessmentId: string) => void;
}

const IPERC_STATUS_CONFIG: Record<
  SigRiskAssessmentStatus,
  { label: string; toneClass: string }
> = {
  DRAFT: { label: 'Borrador', toneClass: 'meca-sig-pill--warning' },
  ACTIVE: { label: 'Activa', toneClass: 'meca-sig-pill--ok' },
  SUPERSEDED: { label: 'Superada', toneClass: 'meca-sig-pill--muted' },
  ARCHIVED: { label: 'Archivada', toneClass: 'meca-sig-pill--muted' },
};

const assColHelper = createColumnHelper<SigRiskAssessment>();
const itemColHelper = createColumnHelper<SigRiskAssessmentItem>();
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

const renderIpercStatusBadge = (status: SigRiskAssessmentStatus) => {
  const cfg = IPERC_STATUS_CONFIG[status] || {
    label: status,
    toneClass: 'meca-sig-pill--neutral',
  };
  return (
    <span className={`meca-sig-pill ${cfg.toneClass}`}>
      {status === 'ACTIVE' ? (
        <CheckCircle2 size={12} aria-hidden="true" />
      ) : status === 'DRAFT' ? (
        <Clock size={12} aria-hidden="true" />
      ) : (
        <Archive size={12} aria-hidden="true" />
      )}
      <span>{cfg.label}</span>
    </span>
  );
};

export const IpercTab: React.FC<IpercTabProps> = ({
  assessments,
  selectedAssessment,
  items,
  loadingAssessments,
  loadingItems,
  canManageIperc,
  canClose,
  onSelectAssessment,
  onOpenCreateAssessment,
  onOpenAddItem,
  onCreateRevision,
  onOpenActivate,
  onArchive,
}) => {
  const [filterStatus, setFilterStatus] = useState<string>('ALL');
  const [assSorting, setAssSorting] = useState<SortingState>([]);
  const [assPagination, setAssPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });

  const [itemSorting, setItemSorting] = useState<SortingState>([]);
  const [itemPagination, setItemPagination] = useState({
    pageIndex: 0,
    pageSize: PAGE_SIZE,
  });
  const itemScrollRef = useRef<HTMLDivElement | null>(null);
  const [scrollOverflow, setScrollOverflow] = useState({
    left: false,
    right: false,
  });

  const updateScrollOverflow = useCallback(() => {
    const el = itemScrollRef.current;
    if (!el) {
      setScrollOverflow((prev) =>
        prev.left || prev.right ? { left: false, right: false } : prev,
      );
      return;
    }
    const maxScroll = el.scrollWidth - el.clientWidth;
    const nextLeft = maxScroll > 2 && el.scrollLeft > 2;
    const nextRight = maxScroll > 2 && el.scrollLeft < maxScroll - 2;
    setScrollOverflow((prev) =>
      prev.left === nextLeft && prev.right === nextRight
        ? prev
        : { left: nextLeft, right: nextRight },
    );
  }, []);

  const filteredAssessments = useMemo(
    () =>
      assessments.filter((a) => {
        if (filterStatus !== 'ALL' && a.status !== filterStatus) return false;
        return true;
      }),
    [assessments, filterStatus],
  );

  useEffect(() => {
    setAssPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [filterStatus]);

  useEffect(() => {
    setItemPagination((prev) =>
      prev.pageIndex === 0 ? prev : { ...prev, pageIndex: 0 },
    );
  }, [selectedAssessment?.id]);

  useEffect(() => {
    const el = itemScrollRef.current;
    updateScrollOverflow();
    if (!el) return;

    const handleScroll = () => updateScrollOverflow();
    el.addEventListener('scroll', handleScroll, { passive: true });
    window.addEventListener('resize', updateScrollOverflow);

    let observer: ResizeObserver | null = null;
    if (typeof ResizeObserver !== 'undefined') {
      observer = new ResizeObserver(() => updateScrollOverflow());
      observer.observe(el);
    }

    return () => {
      el.removeEventListener('scroll', handleScroll);
      window.removeEventListener('resize', updateScrollOverflow);
      observer?.disconnect();
    };
  }, [
    selectedAssessment?.id,
    items.length,
    itemPagination.pageIndex,
    updateScrollOverflow,
  ]);

  const assColumns = useMemo(
    () => [
      assColHelper.accessor('code', {
        header: 'Código',
        cell: (info) => (
          <span className="meca-sig-id-chip" data-testid="cell-iperc-code">
            {info.getValue()}
          </span>
        ),
      }),
      assColHelper.accessor('name', {
        header: 'Título de la Matriz',
        cell: (info) => {
          const isSelected = selectedAssessment?.id === info.row.original.id;
          return (
            <span
              className="meca-sig-iperc-name"
              style={{ fontWeight: isSelected ? 800 : 700 }}
            >
              {info.getValue()}
            </span>
          );
        },
      }),
      assColHelper.accessor('revisionNumber', {
        header: 'Versión',
        cell: (info) => (
          <span className="code-cell">Rev {info.getValue()}</span>
        ),
      }),
      assColHelper.accessor('status', {
        header: 'Estado',
        cell: (info) => renderIpercStatusBadge(info.getValue()),
      }),
      assColHelper.accessor((row) => row.effectiveFrom || '', {
        id: 'effectiveFrom',
        header: 'Vigencia Desde',
        cell: (info) => {
          const val = info.getValue();
          return val ? (
            <span className="meca-sig-event-date">{val}</span>
          ) : (
            <span className="meca-sig-muted-value">Pendiente</span>
          );
        },
      }),
      assColHelper.display({
        id: 'hazardsCount',
        header: 'Peligros',
        cell: (info) => {
          const isSelected = selectedAssessment?.id === info.row.original.id;
          return isSelected ? (
            <span className="meca-sig-count-pill">{items.length}</span>
          ) : (
            <span className="meca-sig-muted-value">—</span>
          );
        },
        meta: { align: 'center' },
      }),
      assColHelper.display({
        id: 'operations',
        header: 'Acciones',
        cell: (info) => {
          const ass = info.row.original;
          const isSelected = selectedAssessment?.id === ass.id;
          return (
            <div className="meca-sig-actions-cell">
              <button
                type="button"
                className={`meca-sig-btn meca-sig-btn-sm ${
                  isSelected ? 'meca-sig-btn-primary' : 'meca-sig-btn-secondary'
                }`}
                onClick={() => onSelectAssessment(ass)}
                data-testid={`btn-select-iperc-${ass.id}`}
              >
                <Eye size={13} aria-hidden="true" />
                <span>{isSelected ? 'Viendo matriz' : 'Ver matriz'}</span>
              </button>

              {ass.status === 'DRAFT' && canClose && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onOpenActivate(ass)}
                  data-testid={`btn-activate-iperc-${ass.id}`}
                  title="Aprobar y poner en vigencia"
                >
                  <ShieldCheck size={13} aria-hidden="true" />
                  <span>Activar</span>
                </button>
              )}

              {ass.status === 'ACTIVE' && canManageIperc && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                  onClick={() => onCreateRevision(ass.id)}
                  data-testid={`btn-revision-iperc-${ass.id}`}
                  title="Crear nueva versión borrador copiando peligros"
                >
                  Revisión
                </button>
              )}

              {ass.status !== 'ARCHIVED' && canManageIperc && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-ghost meca-sig-btn-sm"
                  onClick={() => onArchive(ass.id)}
                  data-testid={`btn-archive-iperc-${ass.id}`}
                >
                  Archivar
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
      canManageIperc,
      items.length,
      onArchive,
      onCreateRevision,
      onOpenActivate,
      onSelectAssessment,
      selectedAssessment?.id,
    ],
  );

  const itemColumns = useMemo(
    () => [
      itemColHelper.display({
        id: 'index',
        header: '#',
        cell: (info) => <span className="code-cell">{info.row.index + 1}</span>,
        meta: { colClass: 'meca-sig-iperc-col-index', compact: true },
      }),
      itemColHelper.accessor('processName', {
        header: 'Proceso',
        cell: (info) => (
          <span className="meca-sig-iperc-col-process">{info.getValue()}</span>
        ),
      }),
      itemColHelper.accessor('activity', {
        header: 'Actividad',
        cell: (info) => (
          <span className="meca-sig-iperc-col-activity">{info.getValue()}</span>
        ),
      }),
      itemColHelper.accessor((row) => (row.routine ? 1 : 0), {
        id: 'routine',
        header: 'Rutinario',
        cell: (info) => {
          const isRoutine = info.row.original.routine;
          return (
            <span
              className={`meca-sig-pill ${
                isRoutine ? 'meca-sig-pill--neutral' : 'meca-sig-pill--warning'
              }`}
            >
              {isRoutine ? 'Sí' : 'No'}
            </span>
          );
        },
        meta: {
          align: 'center',
          colClass: 'meca-sig-iperc-col-routine',
          compact: true,
        },
      }),
      itemColHelper.accessor('hazard', {
        header: 'Peligro',
        cell: (info) => (
          <div className="meca-sig-iperc-col-text">{info.getValue()}</div>
        ),
      }),
      itemColHelper.accessor('risk', {
        header: 'Riesgo y Consecuencia',
        cell: (info) => (
          <div className="meca-sig-iperc-col-text">{info.getValue()}</div>
        ),
      }),
      itemColHelper.accessor('existingControls', {
        header: 'Controles Actuales',
        cell: (info) => (
          <div className="meca-sig-iperc-col-text">{info.getValue()}</div>
        ),
      }),
      itemColHelper.accessor('probability', {
        header: () => (
          <abbr
            title="Probabilidad (1: Remota .. 5: Muy Frecuente)"
            aria-label="Probabilidad (1: Remota .. 5: Muy Frecuente)"
            className="meca-sig-abbr"
          >
            P
          </abbr>
        ),
        cell: (info) => <span className="numeric-cell">{info.getValue()}</span>,
        meta: {
          align: 'center',
          colClass: 'meca-sig-iperc-col-metric',
          compact: true,
        },
      }),
      itemColHelper.accessor('severity', {
        header: () => (
          <abbr
            title="Severidad (1: Leve .. 5: Catastrófica)"
            aria-label="Severidad (1: Leve .. 5: Catastrófica)"
            className="meca-sig-abbr"
          >
            S
          </abbr>
        ),
        cell: (info) => <span className="numeric-cell">{info.getValue()}</span>,
        meta: {
          align: 'center',
          colClass: 'meca-sig-iperc-col-metric',
          compact: true,
        },
      }),
      itemColHelper.accessor('riskScore', {
        header: () => (
          <abbr
            title="Puntuación de riesgo (Probabilidad × Severidad)"
            aria-label="Puntuación de riesgo (Probabilidad por Severidad)"
            className="meca-sig-abbr"
          >
            Score
          </abbr>
        ),
        cell: (info) => (
          <span
            className="numeric-cell"
            style={{ color: '#152024', fontWeight: 800 }}
            data-testid="cell-risk-score"
          >
            {info.getValue()}
          </span>
        ),
        meta: {
          align: 'center',
          colClass: 'meca-sig-iperc-col-score',
          compact: true,
        },
      }),
      itemColHelper.accessor('riskLevel', {
        header: 'Nivel de Riesgo',
        cell: (info) => {
          const level = info.getValue() as SigRiskLevel;
          return (
            <span
              className={`meca-sig-iperc-score-badge ${getRiskLevelBadgeClass(level)}`}
              data-testid="cell-risk-level"
            >
              {RISK_LEVEL_LABELS[level] || level}
            </span>
          );
        },
        meta: { colClass: 'meca-sig-iperc-col-level', compact: true },
      }),
      itemColHelper.accessor((row) => row.proposedControls || '', {
        id: 'proposedControls',
        header: 'Controles Propuestos',
        cell: (info) => {
          const val = info.getValue();
          return val ? (
            <div className="meca-sig-iperc-col-text">{val}</div>
          ) : (
            <span className="meca-sig-muted-value">—</span>
          );
        },
      }),
    ],
    [],
  );

  const assTable = useReactTable({
    data: filteredAssessments,
    columns: assColumns,
    state: {
      sorting: assSorting,
      pagination: assPagination,
    },
    onSortingChange: setAssSorting,
    onPaginationChange: setAssPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const itemTable = useReactTable({
    data: items,
    columns: itemColumns,
    state: {
      sorting: itemSorting,
      pagination: itemPagination,
    },
    onSortingChange: setItemSorting,
    onPaginationChange: setItemPagination,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
    getPaginationRowModel: getPaginationRowModel(),
  });

  const assPageRows = assTable.getRowModel().rows;
  const assTotal = filteredAssessments.length;
  const assPageCount = Math.max(1, assTable.getPageCount());
  const assCurrentPage = assTable.getState().pagination.pageIndex;

  const itemPageRows = itemTable.getRowModel().rows;
  const itemTotal = items.length;
  const itemPageCount = Math.max(1, itemTable.getPageCount());
  const itemCurrentPage = itemTable.getState().pagination.pageIndex;

  return (
    <div
      style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}
      data-testid="iperc-tab"
    >
      {/* Assessments Catalog Table */}
      <div className="meca-sig-iperc-matrix">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '12px',
          }}
        >
          <div>
            <h2
              style={{
                margin: 0,
                fontSize: '1.05rem',
                fontWeight: 750,
                color: '#152024',
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
              }}
            >
              <FileSpreadsheet size={18} aria-hidden="true" />
              <span>
                Matrices de Identificación de Peligros y Evaluación de Riesgos
                (IPERC)
              </span>
            </h2>
            <p
              style={{
                margin: '3px 0 0 0',
                fontSize: '0.8rem',
                color: '#4f6671',
              }}
            >
              Línea base y revisiones periódicas por área de trabajo (Política
              de evaluación de riesgos Meca-PRO MVP)
            </p>
          </div>

          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '10px',
              flexWrap: 'wrap',
            }}
          >
            <span
              className="meca-sig-summary"
              data-testid="iperc-assessments-summary"
            >
              Mostrando <strong>{assTotal}</strong> de{' '}
              <strong>{assessments.length}</strong> matrices
            </span>

            <div style={{ minWidth: '175px' }}>
              <MecaSelect
                size="sm"
                ariaLabel="Filtrar matrices IPERC por estado"
                value={filterStatus}
                onChange={setFilterStatus}
                testId="iperc-filter-status"
                options={[
                  { value: 'ALL', label: 'Todos los Estados' },
                  { value: 'DRAFT', label: 'Borrador' },
                  { value: 'ACTIVE', label: 'Activa / Vigente' },
                  { value: 'SUPERSEDED', label: 'Superada' },
                  { value: 'ARCHIVED', label: 'Archivada' },
                ]}
              />
            </div>

            {canManageIperc && (
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
                onClick={onOpenCreateAssessment}
                data-testid="btn-create-iperc-tab"
              >
                <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
                <span>Nueva Matriz (Borrador)</span>
              </button>
            )}
          </div>
        </div>

        {loadingAssessments ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            role="status"
            aria-live="polite"
          >
            <p className="meca-sig-empty-title">Cargando matrices IPERC...</p>
          </div>
        ) : filteredAssessments.length === 0 ? (
          <div
            className="meca-sig-panel meca-sig-empty-state"
            data-testid="iperc-empty-state"
          >
            <FileSpreadsheet
              size={24}
              className="meca-sig-empty-icon"
              aria-hidden="true"
            />
            <p className="meca-sig-empty-title">
              No hay matrices IPERC registradas para los filtros aplicados.
            </p>
            {filterStatus !== 'ALL' && (
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                onClick={() => setFilterStatus('ALL')}
              >
                Ver todas las matrices
              </button>
            )}
          </div>
        ) : (
          <div className="meca-sig-panel">
            <div className="meca-sig-table-container">
              <table
                className="meca-sig-table"
                data-testid="iperc-assessments-table"
                aria-label="Matrices IPERC registradas"
              >
                <thead>
                  {assTable.getHeaderGroups().map((hg) => (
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
                            style={
                              align === 'center'
                                ? { textAlign: 'center' }
                                : undefined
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
                  {assPageRows.map((row) => {
                    const ass = row.original;
                    const isSelected = selectedAssessment?.id === ass.id;
                    return (
                      <tr
                        key={row.id}
                        className={isSelected ? 'is-selected' : undefined}
                        data-testid={`iperc-row-${ass.id}`}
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
                              style={
                                align === 'center'
                                  ? { textAlign: 'center' }
                                  : undefined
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
                    );
                  })}
                </tbody>
              </table>
            </div>

            {assTotal > assPagination.pageSize && (
              <div
                className="meca-sig-pagination"
                role="navigation"
                aria-label="Paginación de matrices IPERC"
              >
                <span className="meca-sig-pagination-info">
                  Página <strong>{assCurrentPage + 1}</strong> de{' '}
                  <strong>{assPageCount}</strong>
                </span>
                <div className="meca-sig-pagination-actions">
                  <button
                    type="button"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => assTable.previousPage()}
                    disabled={!assTable.getCanPreviousPage()}
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                    Anterior
                  </button>
                  <button
                    type="button"
                    className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                    onClick={() => assTable.nextPage()}
                    disabled={!assTable.getCanNextPage()}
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

      {/* Selected Assessment Items Table / Grid */}
      {selectedAssessment && (
        <div
          className="meca-sig-iperc-matrix"
          data-testid="iperc-matrix-details"
        >
          <div className="meca-sig-iperc-header-card">
            <div className="meca-sig-iperc-detail-head">
              <div className="meca-sig-iperc-detail-title-row">
                <h3 className="meca-sig-iperc-detail-title">
                  {selectedAssessment.name}
                </h3>
                <span className="meca-sig-id-chip">
                  Rev {selectedAssessment.revisionNumber}
                </span>
                {renderIpercStatusBadge(selectedAssessment.status)}
              </div>

              <div className="meca-sig-iperc-detail-meta">
                <span
                  className="meca-sig-iperc-meta-item"
                  data-testid="iperc-detail-code"
                >
                  Código: {selectedAssessment.code}
                </span>
                <span className="meca-sig-iperc-meta-sep" aria-hidden="true">
                  ·
                </span>
                <span
                  className="meca-sig-iperc-meta-item"
                  data-testid="iperc-detail-count"
                >
                  <strong>{items.length}</strong>{' '}
                  {items.length === 1
                    ? 'peligro evaluado'
                    : 'peligros evaluados'}
                </span>
              </div>
            </div>

            {selectedAssessment.status === 'DRAFT' && canManageIperc && (
              <button
                type="button"
                className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
                onClick={() => onOpenAddItem(selectedAssessment.id)}
                data-testid="btn-add-iperc-item"
              >
                <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
                <span>Agregar Peligro</span>
              </button>
            )}
          </div>

          {loadingItems ? (
            <div
              className="meca-sig-panel meca-sig-empty-state"
              role="status"
              aria-live="polite"
            >
              <p className="meca-sig-empty-title">
                Cargando peligros y controles de la matriz...
              </p>
            </div>
          ) : items.length === 0 ? (
            <div
              className="meca-sig-panel meca-sig-empty-state"
              data-testid="iperc-items-empty"
            >
              <FileSpreadsheet
                size={24}
                className="meca-sig-empty-icon"
                aria-hidden="true"
              />
              <p className="meca-sig-empty-title">
                Esta matriz aún no contiene peligros registrados.
              </p>
              {selectedAssessment.status === 'DRAFT' && canManageIperc && (
                <button
                  type="button"
                  className="meca-sig-btn meca-sig-btn-primary meca-sig-btn-md"
                  onClick={() => onOpenAddItem(selectedAssessment.id)}
                  data-testid="btn-add-first-iperc-item"
                >
                  Agregar primer peligro
                </button>
              )}
            </div>
          ) : (
            <div className="meca-sig-panel meca-sig-iperc-table-panel">
              {(scrollOverflow.left || scrollOverflow.right) && (
                <div
                  className="meca-sig-iperc-scroll-bar"
                  data-testid="iperc-scroll-hint"
                >
                  <span>
                    Desliza horizontalmente para ver todas las columnas
                  </span>
                  <span aria-hidden="true">
                    {scrollOverflow.left ? '← ' : ''}
                    {scrollOverflow.right ? '→' : ''}
                  </span>
                </div>
              )}
              <div
                className={`meca-sig-iperc-scroll-wrap ${
                  scrollOverflow.left ? 'has-scroll-left' : ''
                } ${scrollOverflow.right ? 'has-scroll-right' : ''}`}
              >
                <div
                  ref={itemScrollRef}
                  className="meca-sig-table-container meca-sig-iperc-scroll"
                  tabIndex={0}
                  role="region"
                  aria-label="Tabla de peligros y riesgos de la matriz IPERC"
                  data-testid="iperc-items-scroll"
                >
                  <table
                    className="meca-sig-table meca-sig-iperc-items-table"
                    data-testid="iperc-items-table"
                    aria-label={`Peligros y evaluación de riesgos de ${selectedAssessment.name}`}
                  >
                    <thead>
                      {itemTable.getHeaderGroups().map((hg) => (
                        <tr key={hg.id}>
                          {hg.headers.map((header) => {
                            const canSort = header.column.getCanSort();
                            const sortDir = header.column.getIsSorted();
                            const meta = header.column.columnDef.meta as
                              | {
                                  align?: string;
                                  colClass?: string;
                                  compact?: boolean;
                                }
                              | undefined;
                            const align = meta?.align;
                            const headerClasses = [
                              meta?.colClass,
                              meta?.compact
                                ? 'meca-sig-iperc-cell--compact'
                                : undefined,
                            ]
                              .filter(Boolean)
                              .join(' ');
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
                                className={headerClasses || undefined}
                                aria-sort={canSort ? ariaSort : undefined}
                                style={
                                  align === 'center'
                                    ? { textAlign: 'center' }
                                    : undefined
                                }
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
                      {itemPageRows.map((row) => (
                        <tr
                          key={row.id}
                          data-testid={`iperc-item-row-${row.original.id}`}
                        >
                          {row.getVisibleCells().map((cell) => {
                            const meta = cell.column.columnDef.meta as
                              | {
                                  align?: string;
                                  colClass?: string;
                                  compact?: boolean;
                                }
                              | undefined;
                            const align = meta?.align;
                            const cellClasses = [
                              meta?.colClass,
                              meta?.compact
                                ? 'meca-sig-iperc-cell--compact'
                                : undefined,
                            ]
                              .filter(Boolean)
                              .join(' ');
                            return (
                              <td
                                key={cell.id}
                                className={cellClasses || undefined}
                                style={
                                  align === 'center'
                                    ? { textAlign: 'center' }
                                    : undefined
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
              </div>

              {itemTotal > itemPagination.pageSize && (
                <div
                  className="meca-sig-pagination"
                  role="navigation"
                  aria-label="Paginación de peligros IPERC"
                >
                  <span className="meca-sig-pagination-info">
                    Página <strong>{itemCurrentPage + 1}</strong> de{' '}
                    <strong>{itemPageCount}</strong>
                  </span>
                  <div className="meca-sig-pagination-actions">
                    <button
                      type="button"
                      className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                      onClick={() => itemTable.previousPage()}
                      disabled={!itemTable.getCanPreviousPage()}
                    >
                      <ChevronLeft size={14} aria-hidden="true" />
                      Anterior
                    </button>
                    <button
                      type="button"
                      className="meca-sig-btn meca-sig-btn-secondary meca-sig-btn-sm"
                      onClick={() => itemTable.nextPage()}
                      disabled={!itemTable.getCanNextPage()}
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
      )}
    </div>
  );
};
