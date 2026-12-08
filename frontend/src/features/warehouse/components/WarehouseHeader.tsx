import React from 'react';
import { Plus, RefreshCw } from 'lucide-react';
import { Button } from '../../../components/common/Button';
import type { WarehouseTab } from '../warehouse.types';

export interface WarehouseHeaderProps {
  activeTab: WarehouseTab;
  onSelectTab: (tab: WarehouseTab) => void;
  onRefresh: () => void;
  refreshing: boolean;
  lowStockCount: number;
  // Permissions
  canReceive: boolean;
  canIssue: boolean;
  canTransfer: boolean;
  canAdjust: boolean;
  canManageItems: boolean;
  canManageWarehouses: boolean;
  // Modal open handlers
  onOpenReceipt: () => void;
  onOpenIssue: () => void;
  onOpenTransfer: () => void;
  onOpenAdjustment: () => void;
  onOpenProductionReceipt: () => void;
  onOpenProductionConsumption: () => void;
  onOpenCreateItem: () => void;
  onOpenCreateWarehouse: () => void;
  onOpenCreateLocation: () => void;
}

export const WarehouseHeader: React.FC<WarehouseHeaderProps> = ({
  activeTab,
  onSelectTab,
  onRefresh,
  refreshing,
  lowStockCount,
  canReceive,
  canIssue,
  canTransfer,
  canAdjust,
  canManageItems,
  canManageWarehouses,
  onOpenReceipt,
  onOpenIssue,
  onOpenTransfer,
  onOpenAdjustment,
  onOpenProductionReceipt,
  onOpenProductionConsumption,
  onOpenCreateItem,
  onOpenCreateWarehouse,
  onOpenCreateLocation,
}) => {
  return (
    <div className="meca-warehouse-header" data-testid="warehouse-header">
      <div className="meca-warehouse-header-top">
        <div className="meca-warehouse-title-group">
          <p className="meca-warehouse-eyebrow">
            <span className="meca-warehouse-eyebrow-dot" aria-hidden="true" />
            CONTROL DE ALMACÉN
          </p>
          <h1 className="meca-warehouse-title">Almacén e Inventario</h1>
          <p className="meca-warehouse-subtitle">
            Control de existencias, movimientos de inventario, trazabilidad de
            lotes y catálogo de artículos
          </p>
        </div>

        <div className="meca-warehouse-header-actions">
          <Button
            type="button"
            variant="secondary"
            onClick={onRefresh}
            disabled={refreshing}
            className="meca-wh-header-refresh-btn"
            data-testid="warehouse-refresh-btn"
            title="Actualizar datos"
          >
            <RefreshCw
              size={14}
              className={refreshing ? 'meca-warehouse-spin' : undefined}
              aria-hidden="true"
            />
            <span>{refreshing ? 'Actualizando...' : 'Actualizar'}</span>
          </Button>

          {canReceive && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenReceipt}
              data-testid="btn-open-receipt"
            >
              Recepción Externa
            </Button>
          )}

          {canReceive && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenProductionReceipt}
              data-testid="btn-open-prod-receipt"
            >
              Recepción Producción
            </Button>
          )}

          {canIssue && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenIssue}
              data-testid="btn-open-issue"
            >
              Despacho
            </Button>
          )}

          {canIssue && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenProductionConsumption}
              data-testid="btn-open-prod-consumption"
            >
              Consumo Producción
            </Button>
          )}

          {canTransfer && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenTransfer}
              data-testid="btn-open-transfer"
            >
              Transferencia
            </Button>
          )}

          {canAdjust && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenAdjustment}
              data-testid="btn-open-adjustment"
            >
              Ajuste Stock
            </Button>
          )}

          {canManageItems && (
            <Button
              type="button"
              variant="secondary"
              onClick={onOpenCreateItem}
              data-testid="btn-open-create-item"
            >
              <Plus size={14} strokeWidth={2.2} aria-hidden="true" />
              <span>Artículo</span>
            </Button>
          )}

          {canManageWarehouses && (
            <>
              <Button
                type="button"
                variant="secondary"
                onClick={onOpenCreateWarehouse}
                data-testid="btn-open-create-warehouse"
              >
                <Plus size={14} strokeWidth={2.2} aria-hidden="true" />
                <span>Almacén</span>
              </Button>
              <Button
                type="button"
                variant="secondary"
                onClick={onOpenCreateLocation}
                data-testid="btn-open-create-location"
              >
                <Plus size={14} strokeWidth={2.2} aria-hidden="true" />
                <span>Ubicación</span>
              </Button>
            </>
          )}
        </div>
      </div>

      {/* Subnav Navigation */}
      <nav className="meca-warehouse-nav" aria-label="Secciones de almacén">
        <button
          type="button"
          onClick={() => onSelectTab('overview')}
          className={`meca-warehouse-nav-tab ${activeTab === 'overview' ? 'active' : ''}`}
          data-testid="tab-warehouse-overview"
        >
          Resumen
        </button>

        <button
          type="button"
          onClick={() => onSelectTab('stock')}
          className={`meca-warehouse-nav-tab ${activeTab === 'stock' ? 'active' : ''}`}
          data-testid="tab-warehouse-stock"
        >
          Existencias
          {lowStockCount > 0 && (
            <span
              className="meca-warehouse-nav-badge warning"
              data-testid="nav-low-stock-badge"
              title={`${lowStockCount} artículos bajo stock mínimo`}
            >
              {lowStockCount} bajo mín.
            </span>
          )}
        </button>

        <button
          type="button"
          onClick={() => onSelectTab('movements')}
          className={`meca-warehouse-nav-tab ${activeTab === 'movements' ? 'active' : ''}`}
          data-testid="tab-warehouse-movements"
        >
          Movimientos
        </button>

        <button
          type="button"
          onClick={() => onSelectTab('items')}
          className={`meca-warehouse-nav-tab ${activeTab === 'items' ? 'active' : ''}`}
          data-testid="tab-warehouse-items"
        >
          Artículos
        </button>

        <button
          type="button"
          onClick={() => onSelectTab('warehouses')}
          className={`meca-warehouse-nav-tab ${activeTab === 'warehouses' ? 'active' : ''}`}
          data-testid="tab-warehouse-warehouses"
        >
          Almacenes y Ubicaciones
        </button>

        <button
          type="button"
          onClick={() => onSelectTab('lots')}
          className={`meca-warehouse-nav-tab ${activeTab === 'lots' ? 'active' : ''}`}
          data-testid="tab-warehouse-lots"
        >
          Lotes
        </button>
      </nav>
    </div>
  );
};
