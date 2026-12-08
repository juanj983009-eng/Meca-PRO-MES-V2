import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowRight,
  ChevronLeft,
  ChevronRight,
  Plus,
  RefreshCw,
  Search,
  X,
} from 'lucide-react';
import type {
  Plant,
  WorkOrderResponse,
  WorkOrderStatus,
} from '../../api/types';
import { productionApi } from '../../api/productionApi';
import { organizationApi } from '../../api/organization';
import { useAuth } from '../../context/useAuth';
import { StatusBadge } from '../common/StatusBadge';
import { LoadingState } from '../common/LoadingState';
import { EmptyState } from '../common/EmptyState';
import { ErrorState } from '../common/ErrorState';
import { Button } from '../common/Button';
import { MecaSelect } from '../common/MecaSelect';
import { CreateWorkOrderModal } from './CreateWorkOrderModal';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export const WORK_ORDERS_PAGE_SIZE = 5;

export interface WorkOrderListPageProps {
  onSelectOrder: (workOrderId: string) => void;
}

export const WorkOrderListPage: React.FC<WorkOrderListPageProps> = ({
  onSelectOrder,
}) => {
  const { activeScope, hasPermission } = useAuth();

  const [workOrders, setWorkOrders] = useState<WorkOrderResponse[]>([]);
  const [plants, setPlants] = useState<Plant[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  // Filters & Search
  const [selectedPlantId, setSelectedPlantId] = useState<string>('');
  const [selectedStatus, setSelectedStatus] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [currentPage, setCurrentPage] = useState<number>(1);

  // Master-detail selection
  const [selectedOrderId, setSelectedOrderId] = useState<string | null>(null);

  // Modal
  const [isCreateModalOpen, setIsCreateModalOpen] = useState<boolean>(false);

  const canCreate = hasPermission('ORDEN_TRABAJO_CREAR');

  // Load plants for the filter
  useEffect(() => {
    let isMounted = true;
    const loadPlants = async () => {
      try {
        const pList = await organizationApi.getPlants();
        if (isMounted) {
          setPlants(pList);
          if (activeScope?.scopeType === 'PLANT' && activeScope.plantId) {
            setSelectedPlantId(activeScope.plantId);
          }
        }
      } catch {
        // Continue even if plant list fails
      }
    };
    void loadPlants();
    return () => {
      isMounted = false;
    };
  }, [activeScope]);

  const applyFetchedOrders = useCallback((data: WorkOrderResponse[]) => {
    setWorkOrders(data);
    setSelectedOrderId((prev) => {
      if (data.length === 0) return null;
      if (prev === null) return data[0].id;
      return prev;
    });
  }, []);

  const fetchWorkOrders = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const filterParams = {
        plantId: selectedPlantId || undefined,
        status: (selectedStatus as WorkOrderStatus) || undefined,
      };
      const data = await productionApi.getWorkOrders(filterParams);
      applyFetchedOrders(data);
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudieron cargar las órdenes de trabajo.',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [selectedPlantId, selectedStatus, applyFetchedOrders]);

  useEffect(() => {
    let isMounted = true;
    const load = async () => {
      setLoading(true);
      setError(null);
      try {
        const filterParams = {
          plantId: selectedPlantId || undefined,
          status: (selectedStatus as WorkOrderStatus) || undefined,
        };
        const data = await productionApi.getWorkOrders(filterParams);
        if (isMounted) {
          applyFetchedOrders(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(
            formatApiErrorMessage(
              err,
              'No se pudieron cargar las órdenes de trabajo.',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };
    void load();
    return () => {
      isMounted = false;
    };
  }, [selectedPlantId, selectedStatus, applyFetchedOrders]);

  // Local search across all fetched work orders before pagination
  const filteredWorkOrders = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return workOrders;
    return workOrders.filter((wo) => {
      const codeMatch = wo.code.toLowerCase().includes(q);
      const descMatch = wo.description
        ? wo.description.toLowerCase().includes(q)
        : false;
      const customerText = wo.customer
        ? `${wo.customer.code} ${wo.customer.name}`.toLowerCase()
        : 'interno';
      const customerMatch = customerText.includes(q);
      return codeMatch || descMatch || customerMatch;
    });
  }, [workOrders, searchQuery]);

  const totalPages = Math.max(
    1,
    Math.ceil(filteredWorkOrders.length / WORK_ORDERS_PAGE_SIZE),
  );
  const safePage = Math.min(currentPage, totalPages);

  const paginatedWorkOrders = useMemo(() => {
    const start = (safePage - 1) * WORK_ORDERS_PAGE_SIZE;
    return filteredWorkOrders.slice(start, start + WORK_ORDERS_PAGE_SIZE);
  }, [filteredWorkOrders, safePage]);

  const rangeStart =
    filteredWorkOrders.length === 0
      ? 0
      : (safePage - 1) * WORK_ORDERS_PAGE_SIZE + 1;
  const rangeEnd = Math.min(
    safePage * WORK_ORDERS_PAGE_SIZE,
    filteredWorkOrders.length,
  );

  const pageNumbers = useMemo(() => {
    const pages: number[] = [];
    const start = Math.max(1, Math.min(safePage - 2, totalPages - 4));
    for (let i = start; i <= Math.min(totalPages, start + 4); i += 1) {
      pages.push(i);
    }
    return pages;
  }, [totalPages, safePage]);

  const selectedOrder =
    filteredWorkOrders.find((wo) => wo.id === selectedOrderId) ?? null;

  const handlePlantChange = (plantId: string) => {
    setSelectedPlantId(plantId);
    setCurrentPage(1);
  };

  const handleStatusChange = (status: string) => {
    setSelectedStatus(status);
    setCurrentPage(1);
  };

  const handleSearchChange = (value: string) => {
    setSearchQuery(value);
    setCurrentPage(1);
  };

  return (
    <div data-testid="work-order-list-page" className="meca-production-page">
      {/* Compact Header & Filter Bar */}
      <header className="meca-production-header">
        <div className="meca-production-header-top">
          <div className="meca-production-title-block">
            <p className="meca-production-eyebrow">
              <span
                className="meca-production-eyebrow-dot"
                aria-hidden="true"
              />
              PRODUCCIÓN · FABRICACIÓN
            </p>
            <h1 className="meca-production-title">Órdenes de Trabajo</h1>
            <p className="meca-production-subtitle">
              Gestión y supervisión de fabricación, lotes trazables (HPs) y
              rutas técnicas.
            </p>
          </div>

          <div data-testid="wo-filter-bar" className="meca-production-toolbar">
            <div className="meca-production-filter-group">
              <label
                htmlFor="filter-plant"
                className="meca-production-filter-label"
              >
                Planta Fabril
              </label>
              <MecaSelect
                id="filter-plant"
                size="sm"
                value={selectedPlantId}
                onChange={handlePlantChange}
                testId="filter-plant-select"
                options={[
                  { value: '', label: 'Todas las plantas autorizadas' },
                  ...plants.map((p) => ({
                    value: p.id,
                    label: `${p.code} — ${p.name}`,
                  })),
                ]}
              />
            </div>

            <div className="meca-production-filter-group">
              <label
                htmlFor="filter-status"
                className="meca-production-filter-label"
              >
                Estado
              </label>
              <MecaSelect
                id="filter-status"
                size="sm"
                value={selectedStatus}
                onChange={handleStatusChange}
                testId="filter-status-select"
                options={[
                  { value: '', label: 'Todos los estados' },
                  { value: 'DRAFT', label: 'Borrador (DRAFT)' },
                  { value: 'CONFIRMED', label: 'Confirmada (CONFIRMED)' },
                  { value: 'CANCELLED', label: 'Cancelada (CANCELLED)' },
                ]}
              />
            </div>

            <div className="meca-production-header-actions">
              <Button
                type="button"
                variant="secondary"
                onClick={() => void fetchWorkOrders()}
                data-testid="filter-refresh-btn"
                icon={
                  <RefreshCw
                    size={14}
                    strokeWidth={1.8}
                    style={{
                      animation: loading ? 'spin 1s linear infinite' : 'none',
                    }}
                    aria-hidden="true"
                  />
                }
              >
                Actualizar
              </Button>

              {canCreate && (
                <Button
                  type="button"
                  variant="primary"
                  onClick={() => setIsCreateModalOpen(true)}
                  data-testid="btn-new-work-order"
                  icon={<Plus size={15} strokeWidth={2.2} aria-hidden="true" />}
                >
                  Nueva OT
                </Button>
              )}
            </div>
          </div>
        </div>
      </header>

      {/* Content States */}
      {loading && (
        <LoadingState message="Cargando catálogo de órdenes de trabajo..." />
      )}

      {error && !loading && (
        <ErrorState
          title="Error al consultar órdenes de trabajo"
          message={error}
          onRetry={() => void fetchWorkOrders()}
        />
      )}

      {!loading && !error && workOrders.length === 0 && (
        <EmptyState
          title="No hay órdenes de trabajo para los filtros seleccionados."
          message="Puede crear una nueva orden de trabajo o modificar los filtros de búsqueda."
        />
      )}

      {/* Master-Detail Work Orders Workspace */}
      {!loading && !error && workOrders.length > 0 && (
        <div className="meca-wo-workspace">
          {/* Left: Dark Carbón Paginated & Searchable List */}
          <section
            aria-label="Lista de órdenes de trabajo"
            className="meca-wo-list-panel"
          >
            <div className="meca-wo-list-header">
              <div className="meca-wo-list-title-wrap">
                <h2 className="meca-wo-list-title">Órdenes registradas</h2>
                <span
                  data-testid="wo-list-count"
                  className="meca-wo-list-count"
                >
                  {filteredWorkOrders.length}
                </span>
              </div>

              {/* Compact Search integrated with header */}
              <div className="meca-wo-search-wrap">
                <Search
                  size={14}
                  strokeWidth={1.9}
                  className="meca-wo-search-icon"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => handleSearchChange(e.target.value)}
                  data-testid="wo-search-input"
                  aria-label="Buscar orden por código, descripción o cliente"
                  placeholder="Buscar código, descripción o cliente..."
                  className="meca-wo-search-input"
                />
                {searchQuery && (
                  <button
                    type="button"
                    data-testid="wo-search-clear-btn"
                    aria-label="Limpiar búsqueda"
                    onClick={() => handleSearchChange('')}
                    className="meca-wo-search-clear"
                  >
                    <X size={13} strokeWidth={2} aria-hidden="true" />
                  </button>
                )}
              </div>
            </div>

            {filteredWorkOrders.length === 0 ? (
              <div
                data-testid="wo-search-empty"
                className="meca-wo-search-empty"
              >
                <p className="meca-wo-search-empty-title">
                  Sin resultados para «{searchQuery.trim()}»
                </p>
                <p className="meca-wo-search-empty-sub">
                  Pruebe con otro código, descripción o cliente.
                </p>
                <button
                  type="button"
                  onClick={() => handleSearchChange('')}
                  className="meca-wo-search-reset-btn"
                >
                  Limpiar búsqueda
                </button>
              </div>
            ) : (
              <>
                <div data-testid="work-orders-list" className="meca-wo-list">
                  {paginatedWorkOrders.map((wo) => {
                    const isSelected = wo.id === selectedOrderId;
                    return (
                      <button
                        key={wo.id}
                        type="button"
                        data-testid={`wo-row-${wo.code}`}
                        aria-pressed={isSelected}
                        onClick={() => setSelectedOrderId(wo.id)}
                        className={`meca-wo-row${isSelected ? ' meca-wo-row--selected' : ''}`}
                      >
                        {/* Level 1: Code + Status (left) & Quantity (right) */}
                        <div className="meca-wo-row-top">
                          <div className="meca-wo-row-ident">
                            <strong
                              data-testid={`wo-code-${wo.code}`}
                              className="meca-wo-code"
                            >
                              {wo.code}
                            </strong>
                            <StatusBadge status={wo.status} />
                          </div>
                          <span
                            data-testid={`wo-qty-${wo.code}`}
                            className="meca-wo-qty"
                          >
                            {wo.requestedQty} {wo.unitOfMeasure}
                          </span>
                        </div>

                        {/* Level 2: Description & Compact Metadata */}
                        <div className="meca-wo-row-sub">
                          {wo.description && (
                            <span className="meca-wo-desc">
                              {wo.description}
                            </span>
                          )}
                          <span className="meca-wo-row-meta">
                            <span>{wo.plant.code}</span>
                            <span aria-hidden="true">·</span>
                            <span>
                              {wo.customer ? wo.customer.name : 'Interno'}
                            </span>
                            {wo.requiredDate && (
                              <>
                                <span aria-hidden="true">·</span>
                                <span>{wo.requiredDate}</span>
                              </>
                            )}
                          </span>
                        </div>
                      </button>
                    );
                  })}
                </div>

                {totalPages > 1 && (
                  <nav
                    aria-label="Paginación de órdenes de trabajo"
                    data-testid="wo-pagination"
                    className="meca-wo-pagination"
                  >
                    <span
                      data-testid="wo-pagination-info"
                      className="meca-wo-page-info"
                    >
                      {rangeStart}–{rangeEnd} de {filteredWorkOrders.length}
                    </span>

                    <div className="meca-wo-page-controls">
                      <button
                        type="button"
                        data-testid="wo-prev-page-btn"
                        onClick={() =>
                          setCurrentPage((p) => Math.max(1, p - 1))
                        }
                        disabled={safePage <= 1}
                        className="meca-wo-page-btn"
                        aria-label="Página anterior"
                      >
                        <ChevronLeft
                          size={14}
                          strokeWidth={2}
                          aria-hidden="true"
                        />
                        <span>Anterior</span>
                      </button>

                      <div className="meca-wo-page-numbers">
                        {pageNumbers.map((pageNum) => (
                          <button
                            key={pageNum}
                            type="button"
                            data-testid={`wo-page-btn-${pageNum}`}
                            aria-current={
                              pageNum === safePage ? 'page' : undefined
                            }
                            aria-label={`Página ${pageNum}`}
                            onClick={() => setCurrentPage(pageNum)}
                            className={`meca-wo-page-num${pageNum === safePage ? ' meca-wo-page-num--active' : ''}`}
                          >
                            {pageNum}
                          </button>
                        ))}
                      </div>

                      <button
                        type="button"
                        data-testid="wo-next-page-btn"
                        onClick={() =>
                          setCurrentPage((p) => Math.min(totalPages, p + 1))
                        }
                        disabled={safePage >= totalPages}
                        className="meca-wo-page-btn"
                        aria-label="Página siguiente"
                      >
                        <span>Siguiente</span>
                        <ChevronRight
                          size={14}
                          strokeWidth={2}
                          aria-hidden="true"
                        />
                      </button>
                    </div>
                  </nav>
                )}
              </>
            )}
          </section>

          {/* Right: Selected Order Preview Panel */}
          <aside
            data-testid="wo-preview-panel"
            aria-label="Resumen de orden seleccionada"
            className="meca-wo-preview-panel"
          >
            {selectedOrder ? (
              <div className="meca-wo-preview-card">
                <div className="meca-wo-preview-header">
                  <div className="meca-wo-preview-ident">
                    <span className="meca-wo-preview-eyebrow">
                      Orden seleccionada ·{' '}
                      {selectedOrder.origin === 'CUSTOMER'
                        ? 'Cliente'
                        : 'Interna'}
                    </span>
                    <div className="meca-wo-preview-title-row">
                      <h2 className="meca-wo-preview-code">
                        {selectedOrder.code}
                      </h2>
                      <StatusBadge status={selectedOrder.status} />
                    </div>
                  </div>

                  <div className="meca-wo-preview-qty-block">
                    <span className="meca-wo-preview-qty-label">Cantidad</span>
                    <span className="meca-wo-preview-qty-val">
                      {selectedOrder.requestedQty} {selectedOrder.unitOfMeasure}
                    </span>
                  </div>
                </div>

                {selectedOrder.description && (
                  <p className="meca-wo-preview-desc">
                    {selectedOrder.description}
                  </p>
                )}

                <div className="meca-wo-preview-grid">
                  <div className="meca-wo-preview-field">
                    <span className="meca-wo-data-label">Planta</span>
                    <span className="meca-wo-data-value--sans">
                      {selectedOrder.plant.code} — {selectedOrder.plant.name}
                    </span>
                  </div>

                  <div className="meca-wo-preview-field">
                    <span className="meca-wo-data-label">Cliente</span>
                    <span className="meca-wo-data-value--sans">
                      {selectedOrder.customer
                        ? `${selectedOrder.customer.code} — ${selectedOrder.customer.name}`
                        : 'Interno'}
                    </span>
                  </div>

                  {selectedOrder.customerReference && (
                    <div className="meca-wo-preview-field">
                      <span className="meca-wo-data-label">Referencia</span>
                      <span className="meca-wo-data-value">
                        {selectedOrder.customerReference}
                      </span>
                    </div>
                  )}

                  {selectedOrder.requiredDate && (
                    <div className="meca-wo-preview-field">
                      <span className="meca-wo-data-label">
                        Fecha de entrega
                      </span>
                      <span className="meca-wo-data-value">
                        {selectedOrder.requiredDate}
                      </span>
                    </div>
                  )}
                </div>

                <div className="meca-wo-preview-footer">
                  <Button
                    type="button"
                    variant="primary"
                    onClick={() => onSelectOrder(selectedOrder.id)}
                    data-testid={`btn-view-${selectedOrder.code}`}
                    icon={
                      <ArrowRight
                        size={15}
                        strokeWidth={2.1}
                        aria-hidden="true"
                      />
                    }
                  >
                    Ver Detalle
                  </Button>
                </div>
              </div>
            ) : (
              <div
                data-testid="wo-selection-unavailable"
                className="meca-wo-preview-empty"
              >
                <p className="meca-wo-preview-empty-title">
                  La orden seleccionada ya no está en los resultados actuales.
                </p>
                <p className="meca-wo-preview-empty-sub">
                  {filteredWorkOrders.length > 0
                    ? 'Seleccione otra orden de la lista o restablezca la selección.'
                    : 'Limpie la búsqueda para volver a ver las órdenes disponibles.'}
                </p>
                {filteredWorkOrders.length > 0 && (
                  <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      setSelectedOrderId(filteredWorkOrders[0].id);
                      setCurrentPage(1);
                    }}
                  >
                    Seleccionar primera orden
                  </Button>
                )}
              </div>
            )}
          </aside>
        </div>
      )}

      {/* Modal */}
      {isCreateModalOpen && (
        <CreateWorkOrderModal
          isOpen={isCreateModalOpen}
          onClose={() => setIsCreateModalOpen(false)}
          defaultPlantId={selectedPlantId || activeScope?.plantId || null}
          onSuccess={(newWo) => {
            void fetchWorkOrders();
            onSelectOrder(newWo.id);
          }}
        />
      )}
    </div>
  );
};
