import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  Info,
  Search,
  ShieldCheck,
} from 'lucide-react';
import {
  adminApi,
  type AuditLogEntry,
  type AuditLogFilters,
} from '../../api/adminApi';
import { useAuth } from '../../context/useAuth';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import '../../styles/audit.css';

const DEFAULT_LIMIT = 100;
const MAX_LIMIT = 200;
const PAGE_SIZE = 15;

const ACTION_LABELS: Record<string, string> = {
  MACHINE_TRANSFERRED: 'Traslado de máquina',
  USER_ROLES_UPDATED: 'Actualización de roles',
  USER_STATUS_UPDATED: 'Cambio de estado de usuario',
  USER_SCOPES_ASSIGNED: 'Asignación de alcances',
  DEVICE_ASSIGNED: 'Asignación de terminal',
  DEVICE_PROVISIONED: 'Aprovisionamiento de terminal',
  DEVICE_TOKEN_ROTATED: 'Rotación de token de terminal',
  DEVICE_REVOKED: 'Revocación de terminal',
};

type AuditSortKey =
  'occurredAt' | 'actorUsername' | 'summary' | 'action' | 'entityType';
type SortDirection = 'asc' | 'desc';

function parseAuditTimestamp(value: string | null | undefined): number | null {
  if (!value) return null;
  const ms = Date.parse(value);
  return Number.isNaN(ms) ? null : ms;
}

function compareNullableStrings(
  a: string | null | undefined,
  b: string | null | undefined,
  direction: SortDirection,
): number {
  const normA = (a ?? '').trim();
  const normB = (b ?? '').trim();
  if (!normA && !normB) return 0;
  if (!normA) return 1;
  if (!normB) return -1;
  const cmp = normA.localeCompare(normB, 'es', { sensitivity: 'base' });
  return direction === 'asc' ? cmp : -cmp;
}

const SortIndicator: React.FC<{
  active: boolean;
  direction: SortDirection;
}> = ({ active, direction }) => {
  if (!active) {
    return (
      <ArrowUpDown
        size={13}
        className="meca-audit-sort-icon meca-audit-sort-icon--idle"
        aria-hidden="true"
      />
    );
  }
  return direction === 'asc' ? (
    <ArrowUp size={13} className="meca-audit-sort-icon" aria-hidden="true" />
  ) : (
    <ArrowDown size={13} className="meca-audit-sort-icon" aria-hidden="true" />
  );
};

export const AuditLogsView: React.FC = () => {
  const { hasPermission } = useAuth();
  const canViewAudit = hasPermission('AUDITORIA_VER');

  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [loading, setLoading] = useState<boolean>(canViewAudit);
  const [error, setError] = useState<string | null>(null);

  const [actionFilter, setActionFilter] = useState<string>('');
  const [entityTypeFilter, setEntityTypeFilter] = useState<string>('');
  const [limit, setLimit] = useState<number>(DEFAULT_LIMIT);
  const [pageIndex, setPageIndex] = useState<number>(0);
  const [sortKey, setSortKey] = useState<AuditSortKey>('occurredAt');
  const [sortDir, setSortDir] = useState<SortDirection>('desc');
  const [expandedEntityIds, setExpandedEntityIds] = useState<
    Record<string, boolean>
  >({});
  const [expandedMetaKeys, setExpandedMetaKeys] = useState<
    Record<string, boolean>
  >({});

  const toggleEntityExpand = (logId: string) => {
    setExpandedEntityIds((prev) => ({ ...prev, [logId]: !prev[logId] }));
  };

  const toggleMetaExpand = (compositeKey: string) => {
    setExpandedMetaKeys((prev) => ({
      ...prev,
      [compositeKey]: !prev[compositeKey],
    }));
  };

  const loadLogs = useCallback(
    async (filters: AuditLogFilters) => {
      if (!canViewAudit) return;
      setLoading(true);
      setError(null);
      try {
        const data = await adminApi.getAuditLogs(filters);
        setLogs(data);
        setPageIndex(0);
      } catch (err: unknown) {
        setError(
          formatApiErrorMessage(err, 'Error al cargar registros de auditoría'),
        );
      } finally {
        setLoading(false);
      }
    },
    [canViewAudit],
  );

  useEffect(() => {
    if (!canViewAudit) return;
    let isMounted = true;
    const init = async () => {
      try {
        const data = await adminApi.getAuditLogs({ limit: DEFAULT_LIMIT });
        if (isMounted) {
          setLogs(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(
            formatApiErrorMessage(
              err,
              'Error al cargar registros de auditoría',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };
    void init();
    return () => {
      isMounted = false;
    };
  }, [canViewAudit]);

  const buildActiveFilters = (): AuditLogFilters => {
    const boundedLimit = Math.min(
      Math.max(1, limit || DEFAULT_LIMIT),
      MAX_LIMIT,
    );
    const filters: AuditLogFilters = { limit: boundedLimit };
    if (actionFilter.trim()) filters.action = actionFilter.trim();
    if (entityTypeFilter.trim()) filters.entityType = entityTypeFilter.trim();
    return filters;
  };

  const handleApplyFilters = (e: React.FormEvent) => {
    e.preventDefault();
    const filters = buildActiveFilters();
    setLimit(filters.limit ?? DEFAULT_LIMIT);
    void loadLogs(filters);
  };

  const handleRetry = () => {
    void loadLogs(buildActiveFilters());
  };

  const handleResetFilters = () => {
    setActionFilter('');
    setEntityTypeFilter('');
    setLimit(DEFAULT_LIMIT);
    void loadLogs({ limit: DEFAULT_LIMIT });
  };

  const handleToggleSort = (key: AuditSortKey) => {
    if (sortKey === key) {
      setSortDir((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortKey(key);
      setSortDir(key === 'occurredAt' ? 'desc' : 'asc');
    }
    setPageIndex(0);
  };

  const sortedLogs = useMemo(() => {
    return [...logs].sort((a, b) => {
      let primary = 0;

      if (sortKey === 'occurredAt') {
        const tsA = parseAuditTimestamp(a.occurredAt);
        const tsB = parseAuditTimestamp(b.occurredAt);
        if (tsA === null && tsB === null) {
          primary = 0;
        } else if (tsA === null) {
          primary = 1;
        } else if (tsB === null) {
          primary = -1;
        } else {
          primary = sortDir === 'asc' ? tsA - tsB : tsB - tsA;
        }
      } else if (sortKey === 'actorUsername') {
        primary = compareNullableStrings(
          a.actorUsername,
          b.actorUsername,
          sortDir,
        );
      } else if (sortKey === 'summary') {
        primary = compareNullableStrings(a.summary, b.summary, sortDir);
      } else if (sortKey === 'action') {
        const labelA = ACTION_LABELS[a.action] ?? a.action;
        const labelB = ACTION_LABELS[b.action] ?? b.action;
        primary = compareNullableStrings(labelA, labelB, sortDir);
        if (primary === 0) {
          primary = compareNullableStrings(a.action, b.action, sortDir);
        }
      } else if (sortKey === 'entityType') {
        primary = compareNullableStrings(a.entityType, b.entityType, sortDir);
        if (primary === 0) {
          primary = compareNullableStrings(a.entityId, b.entityId, sortDir);
        }
      }

      if (primary !== 0) return primary;

      // Deterministic tie-breaker: most recent first, then id
      const fallbackA = parseAuditTimestamp(a.occurredAt) ?? 0;
      const fallbackB = parseAuditTimestamp(b.occurredAt) ?? 0;
      if (fallbackA !== fallbackB) return fallbackB - fallbackA;
      return a.id.localeCompare(b.id);
    });
  }, [logs, sortKey, sortDir]);

  const totalLogs = sortedLogs.length;
  const pageCount = Math.max(1, Math.ceil(totalLogs / PAGE_SIZE));
  const safePageIndex = Math.min(pageIndex, pageCount - 1);
  const start = totalLogs === 0 ? 0 : safePageIndex * PAGE_SIZE + 1;
  const end = Math.min(totalLogs, (safePageIndex + 1) * PAGE_SIZE);
  const visibleLogs = useMemo(
    () =>
      sortedLogs.slice(
        safePageIndex * PAGE_SIZE,
        (safePageIndex + 1) * PAGE_SIZE,
      ),
    [sortedLogs, safePageIndex],
  );

  const hasCustomFilters = Boolean(
    actionFilter.trim() || entityTypeFilter.trim() || limit !== DEFAULT_LIMIT,
  );

  if (!canViewAudit) {
    return (
      <div data-testid="audit-access-denied" className="meca-audit-workspace">
        <div className="meca-audit-error-state" role="alert">
          <h3 className="meca-audit-error-title">Acceso Denegado</h3>
          <p className="meca-audit-error-msg">
            No posee el permiso AUDITORIA_VER para consultar los registros de
            auditoría.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="meca-audit-workspace" data-testid="audit-logs-view">
      <header className="meca-audit-header">
        <div className="meca-audit-title-group">
          <span className="meca-audit-eyebrow">
            <span className="meca-audit-eyebrow-dot" aria-hidden="true" />
            <span>Seguridad y Trazabilidad</span>
          </span>
          <h1 className="meca-audit-title">Auditoría de Acciones Sensibles</h1>
          <p className="meca-audit-subtitle">
            Registro de solo lectura filtrado por tus alcances autorizados
          </p>
        </div>

        <span className="meca-audit-readonly-pill">
          <ShieldCheck size={14} aria-hidden="true" />
          <span>Solo lectura</span>
        </span>
      </header>

      <div
        data-testid="audit-limit-notice"
        className="meca-audit-notice"
        role="note"
      >
        <Info size={16} className="meca-audit-notice-icon" aria-hidden="true" />
        <span>
          <strong>Consulta acotada:</strong> esta vista muestra como máximo los{' '}
          <strong>{limit}</strong> eventos más recientes que cumplen los filtros
          (predeterminado {DEFAULT_LIMIT}, tope máximo {MAX_LIMIT}) y{' '}
          <strong>no permite navegar el historial completo</strong>. La
          ordenación de columnas aplica solo sobre los eventos cargados.
        </span>
      </div>

      <form
        onSubmit={handleApplyFilters}
        noValidate
        className="meca-audit-toolbar"
        role="region"
        aria-label="Filtros de auditoría"
      >
        <div className="meca-audit-filters">
          <div className="meca-audit-filter-group meca-audit-filter-group--action">
            <label
              htmlFor="audit-filter-action"
              className="meca-audit-filter-label"
            >
              Acción
            </label>
            <input
              id="audit-filter-action"
              data-testid="audit-filter-action"
              type="text"
              className="meca-audit-input"
              value={actionFilter}
              onChange={(e) => setActionFilter(e.target.value)}
              placeholder="Ej: MACHINE_TRANSFERRED"
            />
          </div>

          <div className="meca-audit-filter-group meca-audit-filter-group--entity">
            <label
              htmlFor="audit-filter-entity-type"
              className="meca-audit-filter-label"
            >
              Tipo de Entidad
            </label>
            <input
              id="audit-filter-entity-type"
              data-testid="audit-filter-entity-type"
              type="text"
              className="meca-audit-input"
              value={entityTypeFilter}
              onChange={(e) => setEntityTypeFilter(e.target.value)}
              placeholder="Ej: MACHINE, USER"
            />
          </div>

          <div className="meca-audit-filter-group meca-audit-filter-group--limit">
            <label
              htmlFor="audit-filter-limit"
              className="meca-audit-filter-label"
            >
              Límite (1–{MAX_LIMIT})
            </label>
            <input
              id="audit-filter-limit"
              data-testid="audit-filter-limit"
              type="number"
              className="meca-audit-input"
              min={1}
              max={MAX_LIMIT}
              value={limit}
              onChange={(e) => setLimit(Number(e.target.value))}
            />
          </div>

          <button
            type="submit"
            data-testid="audit-apply-filters"
            className="meca-audit-btn-apply"
            disabled={loading}
          >
            <Search size={14} aria-hidden="true" />
            <span>{loading ? 'Consultando...' : 'Aplicar Filtros'}</span>
          </button>

          {hasCustomFilters && (
            <button
              type="button"
              className="meca-audit-btn-reset"
              onClick={handleResetFilters}
              disabled={loading}
              data-testid="audit-reset-filters"
            >
              Limpiar
            </button>
          )}
        </div>

        <div
          className="meca-audit-summary"
          data-testid="audit-summary"
          aria-live="polite"
        >
          {loading ? (
            <span>Cargando eventos...</span>
          ) : error && totalLogs === 0 ? (
            <span>Consulta no disponible</span>
          ) : totalLogs === 0 ? (
            <span>0 eventos</span>
          ) : error ? (
            <span>
              Mostrando{' '}
              <strong>
                {start}–{end}
              </strong>{' '}
              de <strong>{totalLogs}</strong> eventos previos (sin actualizar)
            </span>
          ) : (
            <span>
              Mostrando{' '}
              <strong>
                {start}–{end}
              </strong>{' '}
              de <strong>{totalLogs}</strong> eventos cargados
            </span>
          )}
        </div>
      </form>

      {loading && (
        <div
          className="meca-audit-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-audit-empty-title">
            Cargando eventos de auditoría...
          </p>
        </div>
      )}

      {error && (
        <div
          className="meca-audit-error-state"
          data-testid="error-state"
          role="alert"
        >
          <div className="meca-audit-error-main">
            <AlertTriangle
              size={18}
              className="meca-audit-error-icon"
              aria-hidden="true"
            />
            <div className="meca-audit-error-body">
              <h3 className="meca-audit-error-title">
                No se pudieron cargar los eventos de auditoría
              </h3>
              <p className="meca-audit-error-msg">{error}</p>
              {logs.length > 0 && (
                <p className="meca-audit-error-note">
                  Se muestran los últimos eventos cargados; no se pudieron
                  actualizar.
                </p>
              )}
            </div>
          </div>
          <button
            type="button"
            className="meca-audit-btn-reset"
            data-testid="audit-retry-btn"
            onClick={handleRetry}
            disabled={loading}
          >
            Reintentar
          </button>
        </div>
      )}

      {!loading && !error && logs.length === 0 && (
        <div className="meca-audit-empty-state" data-testid="audit-empty-state">
          <h3 className="meca-audit-empty-title">Sin eventos coincidentes</h3>
          <p className="meca-audit-empty-msg">
            No se encontraron eventos de auditoría para los filtros y alcances
            actuales.
          </p>
        </div>
      )}

      {!loading && logs.length > 0 && (
        <div className="meca-audit-table-card">
          <div className="meca-audit-table-wrap">
            <table
              className="meca-audit-table"
              data-testid="audit-logs-table"
              aria-label="Auditoría de acciones sensibles"
            >
              <thead>
                <tr>
                  {(
                    [
                      { key: 'occurredAt', label: 'Fecha' },
                      { key: 'actorUsername', label: 'Actor' },
                      { key: 'summary', label: 'Resumen' },
                      { key: 'action', label: 'Acción' },
                      { key: 'entityType', label: 'Entidad' },
                    ] as const
                  ).map((col) => {
                    const isSorted = sortKey === col.key;
                    const ariaSort = isSorted
                      ? sortDir === 'asc'
                        ? 'ascending'
                        : 'descending'
                      : 'none';
                    return (
                      <th key={col.key} scope="col" aria-sort={ariaSort}>
                        <button
                          type="button"
                          className={`meca-audit-sort-btn ${isSorted ? 'is-sorted' : ''}`}
                          data-testid={`audit-sort-${col.key}`}
                          onClick={() => handleToggleSort(col.key)}
                        >
                          <span>{col.label}</span>
                          <SortIndicator
                            active={isSorted}
                            direction={sortDir}
                          />
                        </button>
                      </th>
                    );
                  })}
                  <th scope="col">Metadatos</th>
                </tr>
              </thead>
              <tbody>
                {visibleLogs.map((log) => {
                  const actionLabel = ACTION_LABELS[log.action];
                  const isEntityAbbreviated = log.entityId.length > 12;
                  const isEntityExpanded = Boolean(expandedEntityIds[log.id]);
                  const displayedEntityId =
                    isEntityAbbreviated && !isEntityExpanded
                      ? `${log.entityId.slice(0, 8)}…`
                      : log.entityId;
                  const metaEntries = log.metadata
                    ? Object.entries(log.metadata)
                    : [];

                  return (
                    <tr key={log.id} data-testid={`audit-row-${log.id}`}>
                      <td>
                        <span className="meca-audit-date">
                          {new Date(log.occurredAt).toLocaleString()}
                        </span>
                      </td>
                      <td>
                        <span className="meca-audit-actor">
                          {log.actorUsername}
                        </span>
                      </td>
                      <td>
                        <div className="meca-audit-summary-cell">
                          {log.summary}
                        </div>
                      </td>
                      <td>
                        <div className="meca-audit-action-cell">
                          {actionLabel ? (
                            <>
                              <span className="meca-audit-action-label">
                                {actionLabel}
                              </span>
                              <span className="meca-audit-code-chip">
                                {log.action}
                              </span>
                            </>
                          ) : (
                            <>
                              <span className="meca-audit-action-label">
                                {log.action}
                              </span>
                              <span className="meca-audit-action-sub">
                                Código de evento
                              </span>
                            </>
                          )}
                        </div>
                      </td>
                      <td>
                        <div className="meca-audit-entity-cell">
                          <span className="meca-audit-entity-type">
                            {log.entityType}
                          </span>
                          <div className="meca-audit-entity-id-row">
                            <span className="meca-audit-entity-id-label">
                              ID:
                            </span>
                            {isEntityAbbreviated ? (
                              <button
                                type="button"
                                className="meca-audit-expand-chip"
                                title={log.entityId}
                                aria-expanded={isEntityExpanded}
                                aria-label={`ID completo de entidad: ${log.entityId}`}
                                data-testid={`audit-entity-toggle-${log.id}`}
                                onClick={() => toggleEntityExpand(log.id)}
                              >
                                {displayedEntityId}
                              </button>
                            ) : (
                              <span
                                className="meca-audit-code-chip"
                                title={log.entityId}
                              >
                                {log.entityId}
                              </span>
                            )}
                          </div>
                        </div>
                      </td>
                      <td>
                        {metaEntries.length > 0 ? (
                          <div className="meca-audit-meta-list">
                            {metaEntries.map(([k, v]) => {
                              const rawVal = String(v);
                              const isMetaLong = rawVal.length > 24;
                              const metaComposite = `${log.id}:${k}`;
                              const isMetaExpanded = Boolean(
                                expandedMetaKeys[metaComposite],
                              );
                              const displayVal =
                                isMetaLong && !isMetaExpanded
                                  ? `${rawVal.slice(0, 20)}…`
                                  : rawVal;

                              return (
                                <span key={k} className="meca-audit-meta-chip">
                                  <span className="meca-audit-meta-key">
                                    {k}:
                                  </span>
                                  <span
                                    className="meca-audit-meta-val"
                                    title={isMetaLong ? rawVal : undefined}
                                  >
                                    {displayVal}
                                  </span>
                                  {isMetaLong && (
                                    <button
                                      type="button"
                                      className="meca-audit-meta-toggle"
                                      aria-expanded={isMetaExpanded}
                                      data-testid={`audit-meta-toggle-${log.id}-${k}`}
                                      onClick={() =>
                                        toggleMetaExpand(metaComposite)
                                      }
                                    >
                                      {isMetaExpanded ? 'Ocultar' : 'Ver todo'}
                                    </button>
                                  )}
                                </span>
                              );
                            })}
                          </div>
                        ) : (
                          <span style={{ color: '#5d7480' }}>—</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {totalLogs > PAGE_SIZE && (
            <div
              className="meca-audit-pagination"
              role="navigation"
              aria-label="Paginación local de eventos de auditoría"
            >
              <span
                className="meca-audit-pagination-info"
                data-testid="audit-pagination-info"
              >
                Navegación local sobre el conjunto acotado: Página{' '}
                <strong>{safePageIndex + 1}</strong> de{' '}
                <strong>{pageCount}</strong>
              </span>
              <div className="meca-audit-pagination-actions">
                <button
                  type="button"
                  className="meca-audit-page-btn"
                  data-testid="audit-prev-page"
                  onClick={() => setPageIndex((prev) => Math.max(0, prev - 1))}
                  disabled={safePageIndex === 0}
                >
                  <ChevronLeft size={15} aria-hidden="true" />
                  <span>Anterior</span>
                </button>
                <button
                  type="button"
                  className="meca-audit-page-btn"
                  data-testid="audit-next-page"
                  onClick={() =>
                    setPageIndex((prev) => Math.min(pageCount - 1, prev + 1))
                  }
                  disabled={safePageIndex >= pageCount - 1}
                >
                  <span>Siguiente</span>
                  <ChevronRight size={15} aria-hidden="true" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
