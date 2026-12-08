import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { AlertTriangle } from 'lucide-react';
import { useAuth } from '../../../context/useAuth';
import { warehouseApi } from '../../../api/warehouseApi';
import { organizationApi } from '../../../api/organization';
import type {
  InventoryMovement,
  Item,
  Lot,
  Plant,
  StockBalance,
  StorageLocation,
  Warehouse,
} from '../../../api/types';
import type { WarehouseTab } from '../warehouse.types';
import { WarehouseHeader } from '../components/WarehouseHeader';
import {
  OverviewTab,
  type WarehouseResourceErrors,
} from '../components/OverviewTab';
import { StockTab } from '../components/StockTab';
import { ItemsTab } from '../components/ItemsTab';
import { WarehousesTab } from '../components/WarehousesTab';
import { LotsTab } from '../components/LotsTab';
import { MovementsTab } from '../components/MovementsTab';
import { MovementDetailModal } from '../components/MovementDetailModal';
import { ReceiptModal } from '../components/ReceiptModal';
import { IssueModal } from '../components/IssueModal';
import { TransferModal } from '../components/TransferModal';
import { AdjustmentModal } from '../components/AdjustmentModal';
import { ProductionReceiptModal } from '../components/ProductionReceiptModal';
import { ProductionConsumptionModal } from '../components/ProductionConsumptionModal';
import { CreateItemModal } from '../components/CreateItemModal';
import { EditItemModal } from '../components/EditItemModal';
import { CreateWarehouseModal } from '../components/CreateWarehouseModal';
import { CreateLocationModal } from '../components/CreateLocationModal';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export const WarehouseWorkspacePage: React.FC = () => {
  const { user, hasPermission } = useAuth();

  const isAreaOnlyUser = useMemo(() => {
    return (
      user?.scopes !== undefined &&
      user.scopes.length > 0 &&
      user.scopes.every((s) => s.scopeType === 'AREA')
    );
  }, [user]);

  // Tab State & URL Sync
  const [activeTab, setActiveTab] = useState<WarehouseTab>('overview');

  useEffect(() => {
    const syncTabFromUrl = () => {
      const path = window.location.pathname;
      if (path === '/warehouse/stock') setActiveTab('stock');
      else if (path === '/warehouse/movements') setActiveTab('movements');
      else if (path === '/warehouse/items') setActiveTab('items');
      else if (path === '/warehouse/warehouses') setActiveTab('warehouses');
      else if (path === '/warehouse/lots') setActiveTab('lots');
      else if (path === '/warehouse' || path.startsWith('/warehouse'))
        setActiveTab('overview');
    };

    syncTabFromUrl();
    window.addEventListener('popstate', syncTabFromUrl);
    return () => window.removeEventListener('popstate', syncTabFromUrl);
  }, []);

  const handleSelectTab = (tab: WarehouseTab) => {
    setActiveTab(tab);
    let path = '/warehouse';
    if (tab === 'stock') path = '/warehouse/stock';
    else if (tab === 'movements') path = '/warehouse/movements';
    else if (tab === 'items') path = '/warehouse/items';
    else if (tab === 'warehouses') path = '/warehouse/warehouses';
    else if (tab === 'lots') path = '/warehouse/lots';

    if (typeof window !== 'undefined' && window.history) {
      window.history.pushState({}, '', path);
    }
  };

  // Data State
  const [items, setItems] = useState<Item[]>([]);
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [locations, setLocations] = useState<StorageLocation[]>([]);
  const [stock, setStock] = useState<StockBalance[]>([]);
  const [lots, setLots] = useState<Lot[]>([]);
  const [movements, setMovements] = useState<InventoryMovement[]>([]);
  const [plants, setPlants] = useState<Plant[]>([]);

  const [loading, setLoading] = useState<boolean>(true);
  const [refreshing, setRefreshing] = useState<boolean>(false);
  const [resourceErrors, setResourceErrors] = useState<WarehouseResourceErrors>(
    {},
  );

  // Modals state
  const [isReceiptOpen, setIsReceiptOpen] = useState<boolean>(false);
  const [isIssueOpen, setIsIssueOpen] = useState<boolean>(false);
  const [isTransferOpen, setIsTransferOpen] = useState<boolean>(false);
  const [isAdjustmentOpen, setIsAdjustmentOpen] = useState<boolean>(false);
  const [isProductionReceiptOpen, setIsProductionReceiptOpen] =
    useState<boolean>(false);
  const [isProductionConsumptionOpen, setIsProductionConsumptionOpen] =
    useState<boolean>(false);
  const [isCreateItemOpen, setIsCreateItemOpen] = useState<boolean>(false);
  const [isEditItemOpen, setIsEditItemOpen] = useState<boolean>(false);
  const [itemToEdit, setItemToEdit] = useState<Item | null>(null);
  const [isCreateWarehouseOpen, setIsCreateWarehouseOpen] =
    useState<boolean>(false);
  const [isCreateLocationOpen, setIsCreateLocationOpen] =
    useState<boolean>(false);
  const [selectedMovementForDetail, setSelectedMovementForDetail] =
    useState<InventoryMovement | null>(null);

  const applySettledResults = useCallback(async () => {
    const [itemsRes, whRes, locRes, stockRes, lotsRes, movsRes, plantsRes] =
      await Promise.allSettled([
        warehouseApi.getItems(),
        warehouseApi.getWarehouses(),
        warehouseApi.getLocations(),
        warehouseApi.getStock(),
        warehouseApi.getLots(),
        warehouseApi.getMovements(),
        organizationApi.getPlants(),
      ]);

    return {
      itemsRes,
      whRes,
      locRes,
      stockRes,
      lotsRes,
      movsRes,
      plantsRes,
    };
  }, []);

  // Initial Load
  useEffect(() => {
    if (isAreaOnlyUser) return;
    let isMounted = true;
    const loadInitial = async () => {
      try {
        const {
          itemsRes,
          whRes,
          locRes,
          stockRes,
          lotsRes,
          movsRes,
          plantsRes,
        } = await applySettledResults();

        if (!isMounted) return;

        const nextErrors: WarehouseResourceErrors = {};
        if (itemsRes.status === 'fulfilled') setItems(itemsRes.value);
        else
          nextErrors.items = formatApiErrorMessage(
            itemsRes.reason,
            'Error al cargar artículos',
          );

        if (whRes.status === 'fulfilled') setWarehouses(whRes.value);
        else
          nextErrors.warehouses = formatApiErrorMessage(
            whRes.reason,
            'Error al cargar almacenes',
          );

        if (locRes.status === 'fulfilled') setLocations(locRes.value);
        else
          nextErrors.locations = formatApiErrorMessage(
            locRes.reason,
            'Error al cargar ubicaciones',
          );

        if (stockRes.status === 'fulfilled') setStock(stockRes.value);
        else
          nextErrors.stock = formatApiErrorMessage(
            stockRes.reason,
            'Error al cargar existencias',
          );

        if (lotsRes.status === 'fulfilled') setLots(lotsRes.value);
        else
          nextErrors.lots = formatApiErrorMessage(
            lotsRes.reason,
            'Error al cargar lotes',
          );

        if (movsRes.status === 'fulfilled') setMovements(movsRes.value);
        else
          nextErrors.movements = formatApiErrorMessage(
            movsRes.reason,
            'Error al cargar movimientos',
          );

        if (plantsRes.status === 'fulfilled') setPlants(plantsRes.value);

        setResourceErrors(nextErrors);
      } finally {
        if (isMounted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    };
    void loadInitial();
    return () => {
      isMounted = false;
    };
  }, [isAreaOnlyUser, applySettledResults]);

  // Imperative reload for user refresh and modal mutations
  const fetchData = useCallback(
    async (isRefresh = false) => {
      if (isAreaOnlyUser) return;

      if (isRefresh) setRefreshing(true);
      else setLoading(true);
      setResourceErrors({});

      try {
        const {
          itemsRes,
          whRes,
          locRes,
          stockRes,
          lotsRes,
          movsRes,
          plantsRes,
        } = await applySettledResults();

        const nextErrors: WarehouseResourceErrors = {};
        if (itemsRes.status === 'fulfilled') setItems(itemsRes.value);
        else
          nextErrors.items = formatApiErrorMessage(
            itemsRes.reason,
            'Error al cargar artículos',
          );

        if (whRes.status === 'fulfilled') setWarehouses(whRes.value);
        else
          nextErrors.warehouses = formatApiErrorMessage(
            whRes.reason,
            'Error al cargar almacenes',
          );

        if (locRes.status === 'fulfilled') setLocations(locRes.value);
        else
          nextErrors.locations = formatApiErrorMessage(
            locRes.reason,
            'Error al cargar ubicaciones',
          );

        if (stockRes.status === 'fulfilled') setStock(stockRes.value);
        else
          nextErrors.stock = formatApiErrorMessage(
            stockRes.reason,
            'Error al cargar existencias',
          );

        if (lotsRes.status === 'fulfilled') setLots(lotsRes.value);
        else
          nextErrors.lots = formatApiErrorMessage(
            lotsRes.reason,
            'Error al cargar lotes',
          );

        if (movsRes.status === 'fulfilled') setMovements(movsRes.value);
        else
          nextErrors.movements = formatApiErrorMessage(
            movsRes.reason,
            'Error al cargar movimientos',
          );

        if (plantsRes.status === 'fulfilled') setPlants(plantsRes.value);

        setResourceErrors(nextErrors);
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [isAreaOnlyUser, applySettledResults],
  );

  // Permissions
  const canReceive = hasPermission('ALMACEN_RECIBIR');
  const canIssue = hasPermission('ALMACEN_DESPACHAR');
  const canTransfer = hasPermission('ALMACEN_TRANSFERIR');
  const canAdjust = hasPermission('ALMACEN_AJUSTAR');
  const canManageItems = hasPermission('ITEM_GESTIONAR');
  const canManageWarehouses = hasPermission('ALMACEN_GESTIONAR');

  // Low stock count for badge
  const lowStockCount = useMemo(() => {
    return stock.filter((s) => s.lowStock === true).length;
  }, [stock]);

  const errorSummary = useMemo(() => {
    const entries: { label: string; message: string }[] = [];
    if (resourceErrors.items)
      entries.push({ label: 'Artículos', message: resourceErrors.items });
    if (resourceErrors.warehouses)
      entries.push({ label: 'Almacenes', message: resourceErrors.warehouses });
    if (resourceErrors.locations)
      entries.push({ label: 'Ubicaciones', message: resourceErrors.locations });
    if (resourceErrors.stock)
      entries.push({ label: 'Existencias', message: resourceErrors.stock });
    if (resourceErrors.lots)
      entries.push({ label: 'Lotes', message: resourceErrors.lots });
    if (resourceErrors.movements)
      entries.push({ label: 'Movimientos', message: resourceErrors.movements });

    const allFailed = entries.length === 6;
    const isPartial = entries.length > 0 && !allFailed;
    const title = allFailed
      ? 'No se pudieron cargar los datos de Almacén'
      : 'Carga parcial de Almacén';
    const message = allFailed
      ? entries[0].message
      : isPartial
        ? `No se pudieron cargar: ${entries.map((e) => e.label).join(', ')}. Se muestran los datos disponibles.`
        : null;

    return {
      hasError: entries.length > 0,
      allFailed,
      isPartial,
      title,
      message,
    };
  }, [resourceErrors]);

  // Rejection of AREA-only scope
  if (isAreaOnlyUser) {
    return (
      <div
        data-testid="warehouse-area-denied"
        style={{
          padding: '2rem',
          backgroundColor: 'rgba(215, 139, 33, 0.12)',
          border: '1px solid rgba(215, 139, 33, 0.3)',
          borderRadius: 'var(--radius-card)',
          color: 'var(--color-warning)',
          textAlign: 'center',
          maxWidth: '700px',
          margin: '2rem auto',
        }}
      >
        <h2 style={{ marginTop: 0, fontSize: '1.25rem', fontWeight: 700 }}>
          Acceso Restringido en Scope de Área
        </h2>
        <p
          style={{
            margin: '0.75rem 0',
            fontSize: '0.9375rem',
            lineHeight: 1.5,
          }}
        >
          El módulo de Almacén e Inventario opera a nivel de Planta o Compañía.
          Su usuario posee únicamente alcance de área local. Para gestionar
          existencias, seleccione un contexto operacional de Planta o Compañía.
        </p>
      </div>
    );
  }

  return (
    <div className="meca-warehouse-workspace" data-testid="warehouse-workspace">
      {/* Header with Subnav & Actions */}
      <WarehouseHeader
        activeTab={activeTab}
        onSelectTab={handleSelectTab}
        onRefresh={() => void fetchData(true)}
        refreshing={refreshing}
        lowStockCount={lowStockCount}
        canReceive={canReceive}
        canIssue={canIssue}
        canTransfer={canTransfer}
        canAdjust={canAdjust}
        canManageItems={canManageItems}
        canManageWarehouses={canManageWarehouses}
        onOpenReceipt={() => setIsReceiptOpen(true)}
        onOpenIssue={() => setIsIssueOpen(true)}
        onOpenTransfer={() => setIsTransferOpen(true)}
        onOpenAdjustment={() => setIsAdjustmentOpen(true)}
        onOpenProductionReceipt={() => setIsProductionReceiptOpen(true)}
        onOpenProductionConsumption={() => setIsProductionConsumptionOpen(true)}
        onOpenCreateItem={() => setIsCreateItemOpen(true)}
        onOpenCreateWarehouse={() => setIsCreateWarehouseOpen(true)}
        onOpenCreateLocation={() => setIsCreateLocationOpen(true)}
      />

      {errorSummary.hasError && errorSummary.message && (
        <div
          className={`meca-warehouse-error-banner${errorSummary.isPartial ? ' meca-warehouse-error-banner--partial' : ''}`}
          role="alert"
          data-testid="warehouse-error-banner"
        >
          <div className="meca-warehouse-error-banner-main">
            <AlertTriangle
              size={18}
              className="meca-warehouse-error-banner-icon"
              aria-hidden="true"
            />
            <div className="meca-warehouse-error-banner-text">
              <p className="meca-warehouse-error-banner-title">
                {errorSummary.title}
              </p>
              <p className="meca-warehouse-error-banner-msg">
                {errorSummary.message}
              </p>
            </div>
          </div>
          <button
            type="button"
            className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
            data-testid="warehouse-retry-btn"
            disabled={refreshing || loading}
            onClick={() => void fetchData(true)}
          >
            {refreshing ? 'Reintentando...' : 'Reintentar'}
          </button>
        </div>
      )}

      {/* Main Tab Content */}
      {activeTab === 'overview' && (
        <OverviewTab
          items={items}
          warehouses={warehouses}
          locations={locations}
          lots={lots}
          stock={stock}
          movements={movements}
          loading={loading}
          resourceErrors={resourceErrors}
          allFailed={errorSummary.allFailed}
          onRetry={() => void fetchData(true)}
          onSelectTab={handleSelectTab}
        />
      )}

      {activeTab === 'stock' && (
        <StockTab
          stock={stock}
          warehouses={warehouses}
          loading={loading}
          error={resourceErrors.stock ?? null}
          onRetry={() => void fetchData(true)}
        />
      )}

      {activeTab === 'items' && (
        <ItemsTab
          items={items}
          loading={loading}
          error={resourceErrors.items ?? null}
          onRetry={() => void fetchData(true)}
          canManageItems={canManageItems}
          onOpenCreateItem={() => setIsCreateItemOpen(true)}
          onEditItem={(item) => {
            setItemToEdit(item);
            setIsEditItemOpen(true);
          }}
        />
      )}

      {activeTab === 'warehouses' && (
        <WarehousesTab
          warehouses={warehouses}
          locations={locations}
          loading={loading}
          error={resourceErrors.warehouses ?? resourceErrors.locations ?? null}
          onRetry={() => void fetchData(true)}
          canManageWarehouses={canManageWarehouses}
          onOpenCreateWarehouse={() => setIsCreateWarehouseOpen(true)}
          onOpenCreateLocation={() => setIsCreateLocationOpen(true)}
        />
      )}

      {activeTab === 'lots' && (
        <LotsTab
          lots={lots}
          loading={loading}
          error={resourceErrors.lots ?? null}
          onRetry={() => void fetchData(true)}
        />
      )}

      {activeTab === 'movements' && (
        <MovementsTab
          movements={movements}
          loading={loading}
          error={resourceErrors.movements ?? null}
          onRetry={() => void fetchData(true)}
          onViewDetail={(m) => setSelectedMovementForDetail(m)}
        />
      )}

      {/* Movement Detail Modal */}
      <MovementDetailModal
        isOpen={selectedMovementForDetail !== null}
        onClose={() => setSelectedMovementForDetail(null)}
        movement={selectedMovementForDetail}
      />

      {/* Operational Modals */}
      <ReceiptModal
        isOpen={isReceiptOpen}
        onClose={() => setIsReceiptOpen(false)}
        onSuccess={() => void fetchData(true)}
        items={items}
        locations={locations}
      />

      <IssueModal
        isOpen={isIssueOpen}
        onClose={() => setIsIssueOpen(false)}
        onSuccess={() => void fetchData(true)}
        items={items}
        locations={locations}
        lots={lots}
      />

      <TransferModal
        isOpen={isTransferOpen}
        onClose={() => setIsTransferOpen(false)}
        onSuccess={() => void fetchData(true)}
        items={items}
        locations={locations}
        lots={lots}
      />

      <AdjustmentModal
        isOpen={isAdjustmentOpen}
        onClose={() => setIsAdjustmentOpen(false)}
        onSuccess={() => void fetchData(true)}
        items={items}
        locations={locations}
        lots={lots}
      />

      <ProductionReceiptModal
        isOpen={isProductionReceiptOpen}
        onClose={() => setIsProductionReceiptOpen(false)}
        onSuccess={() => void fetchData(true)}
        locations={locations}
      />

      <ProductionConsumptionModal
        isOpen={isProductionConsumptionOpen}
        onClose={() => setIsProductionConsumptionOpen(false)}
        onSuccess={() => void fetchData(true)}
        items={items}
        locations={locations}
        lots={lots}
      />

      {/* Master Data Modals */}
      <CreateItemModal
        isOpen={isCreateItemOpen}
        onClose={() => setIsCreateItemOpen(false)}
        onSuccess={() => void fetchData(true)}
      />

      <EditItemModal
        isOpen={isEditItemOpen}
        onClose={() => {
          setIsEditItemOpen(false);
          setItemToEdit(null);
        }}
        onSuccess={() => void fetchData(true)}
        item={itemToEdit}
      />

      <CreateWarehouseModal
        isOpen={isCreateWarehouseOpen}
        onClose={() => setIsCreateWarehouseOpen(false)}
        onSuccess={() => void fetchData(true)}
        plants={plants}
      />

      <CreateLocationModal
        isOpen={isCreateLocationOpen}
        onClose={() => setIsCreateLocationOpen(false)}
        onSuccess={() => void fetchData(true)}
        warehouses={warehouses}
      />
    </div>
  );
};
