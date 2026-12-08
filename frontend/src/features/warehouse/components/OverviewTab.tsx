import React from 'react';
import {
  AlertTriangle,
  ArrowLeftRight,
  ArrowRight,
  CheckCircle2,
  Layers,
  Package,
  Warehouse as WarehouseIcon,
} from 'lucide-react';
import { RecentMovementsTable } from './RecentMovementsTable';
import type {
  InventoryMovement,
  Item,
  Lot,
  StockBalance,
  StorageLocation,
  Warehouse,
} from '../../../api/types';

export interface WarehouseResourceErrors {
  items?: string | null;
  warehouses?: string | null;
  locations?: string | null;
  stock?: string | null;
  lots?: string | null;
  movements?: string | null;
}

export interface OverviewTabProps {
  items: Item[];
  warehouses: Warehouse[];
  locations: StorageLocation[];
  lots: Lot[];
  stock: StockBalance[];
  movements: InventoryMovement[];
  loading?: boolean;
  error?: string | null;
  resourceErrors?: WarehouseResourceErrors;
  allFailed?: boolean;
  onRetry?: () => void;
  onSelectTab: (
    tab: 'stock' | 'movements' | 'items' | 'warehouses' | 'lots',
  ) => void;
}

export const OverviewTab: React.FC<OverviewTabProps> = ({
  items,
  warehouses,
  locations,
  lots,
  stock,
  movements,
  loading = false,
  error = null,
  resourceErrors,
  allFailed = false,
  onRetry,
  onSelectTab,
}) => {
  const itemsError = resourceErrors ? (resourceErrors.items ?? null) : error;
  const warehousesError = resourceErrors
    ? (resourceErrors.warehouses ?? null)
    : error;
  const locationsError = resourceErrors
    ? (resourceErrors.locations ?? null)
    : error;
  const lotsError = resourceErrors ? (resourceErrors.lots ?? null) : error;
  const stockError = resourceErrors ? (resourceErrors.stock ?? null) : error;
  const movementsError = resourceErrors
    ? (resourceErrors.movements ?? null)
    : error;

  const activeItemsCount = items.filter((i) => i.active).length;
  const lowStockBalances = stock.filter((s) => s.lowStock === true);
  const activeWarehousesCount = warehouses.filter((w) => w.active).length;
  const activeLocationsCount = locations.filter((l) => l.active).length;

  return (
    <div className="meca-warehouse-overview" data-testid="tab-content-overview">
      {/* Real Metric Cards */}
      <div className="meca-warehouse-metrics-grid">
        <button
          type="button"
          className="meca-warehouse-metric-card meca-warehouse-metric-card--primary"
          data-testid="kpi-card-items"
          onClick={() => onSelectTab('items')}
        >
          <div className="meca-warehouse-metric-head">
            <span className="meca-warehouse-metric-label">
              <span className="meca-warehouse-metric-dot" aria-hidden="true" />
              Artículos en Catálogo
            </span>
            <Package
              size={15}
              strokeWidth={1.9}
              className="meca-warehouse-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span className="meca-warehouse-metric-value">
            {loading ? '…' : itemsError ? '—' : items.length}
          </span>
          <span className="meca-warehouse-metric-subtext">
            {loading
              ? 'Cargando catálogo...'
              : itemsError
                ? 'Dato no disponible'
                : `${activeItemsCount} activos / ${items.length - activeItemsCount} inactivos`}
          </span>
        </button>

        <button
          type="button"
          className="meca-warehouse-metric-card meca-warehouse-metric-card--slate"
          data-testid="kpi-card-warehouses"
          onClick={() => onSelectTab('warehouses')}
        >
          <div className="meca-warehouse-metric-head">
            <span className="meca-warehouse-metric-label">
              Almacenes y Ubicaciones
            </span>
            <WarehouseIcon
              size={15}
              strokeWidth={1.9}
              className="meca-warehouse-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span className="meca-warehouse-metric-value">
            {loading ? '…' : warehousesError ? '—' : warehouses.length}
          </span>
          <span className="meca-warehouse-metric-subtext">
            {loading
              ? 'Cargando almacenes...'
              : warehousesError && locationsError
                ? 'Dato no disponible'
                : warehousesError
                  ? `Almacenes no disponibles · ${activeLocationsCount} ubicaciones activas`
                  : locationsError
                    ? `${activeWarehousesCount} almacenes activos · ubicaciones no disponibles`
                    : `${activeWarehousesCount} almacenes activos · ${activeLocationsCount} ubicaciones activas`}
          </span>
        </button>

        <button
          type="button"
          className="meca-warehouse-metric-card meca-warehouse-metric-card--soft"
          data-testid="kpi-card-lots"
          onClick={() => onSelectTab('lots')}
        >
          <div className="meca-warehouse-metric-head">
            <span className="meca-warehouse-metric-label">
              Lotes Registrados
            </span>
            <Layers
              size={15}
              strokeWidth={1.9}
              className="meca-warehouse-metric-icon"
              aria-hidden="true"
            />
          </div>
          <span className="meca-warehouse-metric-value">
            {loading ? '…' : lotsError ? '—' : lots.length}
          </span>
          <span className="meca-warehouse-metric-subtext">
            {loading
              ? 'Cargando lotes...'
              : lotsError
                ? 'Dato no disponible'
                : `${lots.filter((l) => l.hpId != null).length} de producción · ${lots.filter((l) => l.hpId == null).length} externos`}
          </span>
        </button>

        <button
          type="button"
          className={`meca-warehouse-metric-card ${
            !loading && !stockError && lowStockBalances.length > 0
              ? 'meca-warehouse-metric-card--alert'
              : 'meca-warehouse-metric-card--calm'
          }`}
          data-testid="kpi-card-low-stock"
          onClick={() => onSelectTab('stock')}
        >
          <div className="meca-warehouse-metric-head">
            <span className="meca-warehouse-metric-label">
              Stock Bajo Mínimo
            </span>
            {!loading && (stockError || lowStockBalances.length > 0) ? (
              <AlertTriangle
                size={15}
                strokeWidth={2}
                className="meca-warehouse-metric-icon meca-warehouse-metric-icon--warning"
                aria-hidden="true"
              />
            ) : (
              <CheckCircle2
                size={15}
                strokeWidth={1.9}
                className="meca-warehouse-metric-icon"
                aria-hidden="true"
              />
            )}
          </div>
          <span
            className={`meca-warehouse-metric-value ${
              !loading && !stockError && lowStockBalances.length > 0
                ? 'warning'
                : 'zero'
            }`}
          >
            {loading ? '…' : stockError ? '—' : lowStockBalances.length}
          </span>
          <span className="meca-warehouse-metric-subtext">
            {loading
              ? 'Cargando existencias...'
              : stockError
                ? 'Dato no disponible'
                : lowStockBalances.length > 0
                  ? 'Posiciones de stock por debajo del umbral de seguridad'
                  : 'Todas las existencias están sobre el mínimo'}
          </span>
        </button>

        <button
          type="button"
          className="meca-warehouse-metric-card meca-warehouse-metric-card--charcoal"
          data-testid="kpi-card-movements"
          onClick={() => onSelectTab('movements')}
        >
          <div className="meca-warehouse-metric-head">
            <span className="meca-warehouse-metric-label">
              Movimientos Registrados
            </span>
            <ArrowLeftRight
              size={15}
              strokeWidth={2}
              className="meca-warehouse-metric-icon meca-warehouse-metric-icon--lime"
              aria-hidden="true"
            />
          </div>
          <span className="meca-warehouse-metric-value">
            {loading ? '…' : movementsError ? '—' : movements.length}
          </span>
          <span className="meca-warehouse-metric-subtext">
            {loading
              ? 'Cargando movimientos...'
              : movementsError
                ? 'Dato no disponible'
                : 'Auditoría inmutable de transacciones de stock'}
          </span>
        </button>
      </div>

      {/* Low Stock Alerts Section */}
      {!loading && !stockError && lowStockBalances.length > 0 && (
        <section className="meca-warehouse-section">
          <div className="meca-warehouse-section-head">
            <h2 className="meca-warehouse-section-title meca-warehouse-section-title--warning">
              <AlertTriangle size={17} aria-hidden="true" />
              <span>
                Alertas de Stock Bajo Mínimo ({lowStockBalances.length})
              </span>
            </h2>
            <button
              type="button"
              className="meca-warehouse-section-link"
              onClick={() => onSelectTab('stock')}
            >
              <span>Ver todas en Existencias</span>
              <ArrowRight size={14} aria-hidden="true" />
            </button>
          </div>

          <div className="meca-warehouse-table-container">
            <table className="meca-warehouse-table">
              <thead>
                <tr>
                  <th scope="col">Artículo</th>
                  <th scope="col">Almacén</th>
                  <th scope="col">Ubicación</th>
                  <th scope="col">Lote</th>
                  <th scope="col" style={{ textAlign: 'right' }}>
                    Cantidad
                  </th>
                  <th scope="col" style={{ textAlign: 'right' }}>
                    Disponible
                  </th>
                  <th scope="col">Estado</th>
                </tr>
              </thead>
              <tbody>
                {lowStockBalances.slice(0, 5).map((bal) => (
                  <tr key={bal.id}>
                    <td>
                      <span className="code-cell">{bal.itemCode}</span> —{' '}
                      {bal.itemName}
                    </td>
                    <td className="code-cell">{bal.warehouseCode}</td>
                    <td className="code-cell">{bal.storageLocationCode}</td>
                    <td className="code-cell">{bal.lotNumber || '—'}</td>
                    <td className="numeric-cell">{bal.quantity}</td>
                    <td className="numeric-cell">{bal.availableQty}</td>
                    <td>
                      <span className="meca-badge meca-badge-warning">
                        BAJO MÍNIMO
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* Recent Movements Section (TanStack Table) */}
      <RecentMovementsTable
        movements={movements}
        loading={loading}
        error={allFailed ? null : movementsError}
        unavailableMessage={
          allFailed
            ? 'Los últimos movimientos no están disponibles hasta restablecer la conexión.'
            : null
        }
        onRetry={onRetry}
        onViewAll={() => onSelectTab('movements')}
      />
    </div>
  );
};
