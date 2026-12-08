import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  LabelList,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  Activity,
  ArrowRight,
  BarChart3,
  Boxes,
  CircleAlert,
  Factory,
  Package,
  RefreshCw,
} from 'lucide-react';
import { resourcesApi } from '../../api/resources';
import { productionApi } from '../../api/productionApi';
import { maintenanceApi } from '../../api/maintenanceApi';
import { organizationApi } from '../../api/organization';
import { warehouseApi } from '../../api/warehouseApi';
import type {
  FailureReport,
  Machine,
  StockBalance,
  UserScope,
  WorkOrderResponse,
} from '../../api/types';
import { formatScopeLabel } from '../../utils/scope';
import { MachineStatusCard, machineStates } from './MachineStatusCard';
import '../../styles/dashboard.css';

type Destination = 'resources' | 'production' | 'maintenance' | 'warehouse';
interface Props {
  name: string;
  scope: UserScope | null;
  canMachines: boolean;
  canOrders: boolean;
  canMaintenance: boolean;
  canWarehouse?: boolean;
  onNavigate: (destination: Destination) => void;
  onOpenOrder?: (id: string) => void;
}
type Loadable<T> = { data: T[]; error: boolean };
const orderStates = [
  { key: 'DRAFT', label: 'Borrador' },
  { key: 'CONFIRMED', label: 'Confirmadas' },
  { key: 'IN_PRODUCTION', label: 'En producción' },
  { key: 'COMPLETED', label: 'Finalizadas' },
  { key: 'CANCELLED', label: 'Canceladas' },
] as const;
type OrderFilter = (typeof orderStates)[number]['key'];

export function OperationsDashboard({
  name,
  scope,
  canMachines,
  canOrders,
  canMaintenance,
  canWarehouse = false,
  onNavigate,
  onOpenOrder,
}: Props) {
  const [machines, setMachines] = useState<Loadable<Machine>>({
    data: [],
    error: false,
  });
  const [orders, setOrders] = useState<Loadable<WorkOrderResponse>>({
    data: [],
    error: false,
  });
  const [reports, setReports] = useState<Loadable<FailureReport>>({
    data: [],
    error: false,
  });
  const [stock, setStock] = useState<Loadable<StockBalance>>({
    data: [],
    error: false,
  });
  const [loadingMachines, setLoadingMachines] = useState(true);
  const [loadingOrders, setLoadingOrders] = useState(true);
  const [loadingReports, setLoadingReports] = useState(true);
  const [loadingStock, setLoadingStock] = useState(true);
  const loading =
    loadingMachines || loadingOrders || loadingReports || loadingStock;
  const [refresh, setRefresh] = useState(0);
  const [orderFilter, setOrderFilter] = useState<OrderFilter | null>(null);
  const scopeType = scope?.scopeType;
  const companyId = scope?.companyId;
  const plantId = scope?.plantId;
  const areaId = scope?.areaId;
  const showOrders = canOrders && scopeType !== 'AREA';

  useEffect(() => {
    let cancelled = false;
    const load = () => {
      setLoadingMachines(canMachines);
      setLoadingOrders(showOrders);
      setLoadingReports(canMaintenance);
      setLoadingStock(canWarehouse && scopeType !== 'AREA');
      setMachines({ data: [], error: false });
      setOrders({ data: [], error: false });
      setReports({ data: [], error: false });
      setStock({ data: [], error: false });
      const plantsPromise =
        scopeType === 'COMPANY' && companyId && (showOrders || canWarehouse)
          ? organizationApi.getPlants()
          : Promise.resolve([]);
      if (canMachines)
        void resourcesApi
          .getMachines()
          .then(
            (data) => {
              if (!cancelled) setMachines({ data, error: false });
            },
            () => {
              if (!cancelled) setMachines({ data: [], error: true });
            },
          )
          .finally(() => {
            if (!cancelled) setLoadingMachines(false);
          });
      if (showOrders) {
        const ordersPromise = showOrders
          ? scopeType === 'COMPANY' && companyId
            ? Promise.all([productionApi.getWorkOrders(), plantsPromise]).then(
                ([allOrders, plants]) => {
                  const allowedPlants = new Set(
                    plants
                      .filter((p) => p.companyId === companyId)
                      .map((p) => p.id),
                  );
                  return allOrders.filter((o) => allowedPlants.has(o.plant.id));
                },
              )
            : productionApi.getWorkOrders(plantId ? { plantId } : undefined)
          : Promise.resolve([]);
        void ordersPromise
          .then(
            (data) => {
              if (!cancelled) {
                setOrders({ data, error: false });
                setOrderFilter((current) =>
                  data.some((order) => order.status === current)
                    ? current
                    : null,
                );
              }
            },
            () => {
              if (!cancelled) setOrders({ data: [], error: true });
            },
          )
          .finally(() => {
            if (!cancelled) setLoadingOrders(false);
          });
      }
      if (canMaintenance)
        void maintenanceApi
          .listFailureReports({
            ...(companyId ? { companyId } : {}),
            ...(plantId ? { plantId } : {}),
            ...(areaId ? { areaId } : {}),
          })
          .then(
            (data) => {
              if (!cancelled) setReports({ data, error: false });
            },
            () => {
              if (!cancelled) setReports({ data: [], error: true });
            },
          )
          .finally(() => {
            if (!cancelled) setLoadingReports(false);
          });
      if (canWarehouse && scopeType !== 'AREA') {
        const stockPromise =
          scopeType === 'COMPANY' && companyId
            ? plantsPromise
                .then((plants) =>
                  Promise.all(
                    plants
                      .filter((p) => p.companyId === companyId)
                      .map((p) =>
                        warehouseApi.getStock({
                          plantId: p.id,
                          lowStock: true,
                        }),
                      ),
                  ),
                )
                .then((results) => results.flat())
            : warehouseApi.getStock({
                ...(plantId ? { plantId } : {}),
                lowStock: true,
              });
        void stockPromise
          .then(
            (data) => {
              if (!cancelled) setStock({ data, error: false });
            },
            () => {
              if (!cancelled) setStock({ data: [], error: true });
            },
          )
          .finally(() => {
            if (!cancelled) setLoadingStock(false);
          });
      }
    };
    void load();
    return () => {
      cancelled = true;
    };
  }, [
    canMachines,
    showOrders,
    canMaintenance,
    canWarehouse,
    scopeType,
    companyId,
    plantId,
    areaId,
    refresh,
  ]);

  const scopedMachines = useMemo(
    () =>
      (loadingMachines ? [] : machines.data).filter((m) => {
        if (!m.active) return false;
        if (scopeType === 'COMPANY' && companyId)
          return m.companyId === companyId;
        if (scopeType === 'PLANT')
          return m.currentLocation?.plantId === plantId;
        if (scopeType === 'AREA') return m.currentLocation?.areaId === areaId;
        return true;
      }),
    [machines.data, loadingMachines, scopeType, companyId, plantId, areaId],
  );
  const machineCounts = machineStates.map((s) => ({
    ...s,
    count: scopedMachines.filter((m) => m.operationalStatus === s.key).length,
  }));
  const activeOrders = orders.data.filter((o) =>
    ['CONFIRMED', 'IN_PRODUCTION'].includes(o.status),
  ).length;
  const openReports = (loadingReports ? [] : reports.data).filter(
    (r) => !['CLOSED', 'CANCELLED', 'RESOLVED'].includes(r.status),
  );
  const matchingOrders = loadingOrders
    ? []
    : orders.data.filter(
        (order) => !orderFilter || order.status === orderFilter,
      );
  const recentOrders = [...matchingOrders]
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    .slice(0, 5);
  const dayKey = (date: Date) =>
    `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  const failureDays = Array.from({ length: 7 }, (_, index) => {
    const date = new Date();
    date.setDate(date.getDate() - (6 - index));
    const key = dayKey(date);
    return {
      key,
      label: date.toLocaleDateString('es-PE', {
        day: '2-digit',
        month: 'short',
      }),
      count: (loadingReports ? [] : reports.data).filter(
        (report) => dayKey(new Date(report.reportedAt)) === key,
      ).length,
    };
  });
  const reduceMotion =
    typeof window !== 'undefined' &&
    window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  const refreshData = useCallback(() => setRefresh((value) => value + 1), []);
  const noModules =
    !canMachines && !showOrders && !canMaintenance && !canWarehouse;
  const showWarehouse = canWarehouse && scopeType !== 'AREA';
  const showAlerts = canMaintenance || showWarehouse;

  return (
    <div className="ops-dashboard" data-testid="dashboard-summary">
      <div className="ops-heading">
        <div>
          <p className="ops-eyebrow">
            <span /> CENTRO DE OPERACIONES
          </p>
          <h1>
            Resumen de operaciones<span>.</span>
          </h1>
          <p className="ops-intro">Bienvenido, {name}.</p>
        </div>
        <div className="ops-heading-actions">
          <div className="ops-context" data-testid="active-scope-banner">
            <span>CONTEXTO ACTIVO</span>
            <strong>
              {scope ? formatScopeLabel(scope) : 'Sin contexto seleccionado'}
            </strong>
          </div>
          <button
            type="button"
            className="ops-refresh"
            onClick={refreshData}
            aria-label="Actualizar resumen"
          >
            <RefreshCw size={16} /> <span>Actualizar</span>
          </button>
        </div>
      </div>
      {!scope && (
        <p className="ops-notice">
          Selecciona un contexto en la barra superior para consultar tu
          operación.
        </p>
      )}
      {noModules && (
        <p className="ops-notice">
          No tienes módulos disponibles para mostrar en este resumen.
        </p>
      )}
      <div className="ops-kpis" aria-busy={loading}>
        {canMachines && (
          <div className="ops-kpi">
            <div className="ops-kpi-top">
              <span>Máquinas activas</span>
              <Factory size={17} />
            </div>
            <strong>
              {loadingMachines
                ? '—'
                : machines.error
                  ? '—'
                  : scopedMachines.length}
            </strong>
            <small>En el contexto seleccionado</small>
          </div>
        )}
        {canMachines && (
          <div className="ops-kpi">
            <div className="ops-kpi-top">
              <span>En producción</span>
              <Activity size={17} />
            </div>
            <strong>
              {loadingMachines || machines.error ? '—' : machineCounts[0].count}
            </strong>
            <small>Máquinas trabajando</small>
          </div>
        )}
        {showOrders && (
          <div className="ops-kpi">
            <div className="ops-kpi-top">
              <span>Órdenes activas</span>
              <Boxes size={17} />
            </div>
            <strong>
              {loadingOrders || orders.error ? '—' : activeOrders}
            </strong>
            <small>Confirmadas y en producción</small>
          </div>
        )}
        {canMaintenance && (
          <div className="ops-kpi">
            <div className="ops-kpi-top">
              <span>Fallas abiertas</span>
              <CircleAlert size={17} />
            </div>
            <strong>
              {loadingReports || reports.error ? '—' : openReports.length}
            </strong>
            <small>Requieren seguimiento</small>
          </div>
        )}
      </div>
      <div className="ops-analytics">
        {(canMachines || showOrders || showWarehouse || canMaintenance) && (
          <div className="ops-analytics-top">
            {canMachines && (
              <MachineStatusCard
                key={`${scopeType ?? 'NONE'}:${companyId ?? ''}:${plantId ?? ''}:${areaId ?? ''}`}
                machines={scopedMachines}
                loading={loadingMachines}
                error={machines.error}
                onNavigateResources={() => onNavigate('resources')}
              />
            )}
            {showWarehouse && (
              <section className="ops-status-card ops-status-card--stock">
                <div className="ops-status-head">
                  <span className="ops-status-icon">
                    <Package size={19} aria-hidden="true" />
                  </span>
                  <h2>Inventario bajo</h2>
                  <button
                    type="button"
                    className="ops-status-action"
                    onClick={() => onNavigate('warehouse')}
                    aria-label="Ver almacén"
                    title="Ver almacén"
                  >
                    <ArrowRight size={16} aria-hidden="true" />
                  </button>
                </div>
                <div className="ops-attention-number">
                  <strong>
                    {loadingStock || stock.error ? '—' : stock.data.length}
                  </strong>
                  <span>saldos bajo el mínimo</span>
                </div>
                {stock.error ? (
                  <p className="ops-empty">No se pudo cargar el inventario.</p>
                ) : loadingStock ? (
                  <p className="ops-empty">Consultando inventario…</p>
                ) : stock.data.length ? (
                  <div className="ops-stock-list">
                    {stock.data.slice(0, 5).map((balance) => (
                      <div key={balance.id}>
                        <span>
                          <strong>{balance.itemName}</strong>
                          <small>
                            {balance.itemCode} · {balance.storageLocationCode}
                          </small>
                        </span>
                        <strong>{balance.availableQty}</strong>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="ops-empty">
                    {loadingStock
                      ? 'Consultando inventario…'
                      : 'No hay saldos bajo el mínimo en este contexto.'}
                  </p>
                )}
              </section>
            )}
            {showOrders && (
              <div className="ops-order-panels">
                <section className="ops-panel ops-order-chart">
                  <div className="ops-panel-heading">
                    <div>
                      <p className="ops-section-label">PRODUCCIÓN</p>
                      <h2>Órdenes por estado</h2>
                      <p>
                        {loadingOrders || orders.error
                          ? '—'
                          : orders.data.length}{' '}
                        órdenes en el contexto
                      </p>
                    </div>
                    <button
                      type="button"
                      className="ops-link"
                      onClick={() => onNavigate('production')}
                    >
                      Ver órdenes <ArrowRight size={15} />
                    </button>
                  </div>
                  {orders.error ? (
                    <p className="ops-empty">
                      No se pudieron cargar las órdenes. Intenta actualizar.
                    </p>
                  ) : (
                    <div className="ops-bars">
                      {orderStates.map((state) => {
                        const count = orders.data.filter(
                          (o) => o.status === state.key,
                        ).length;
                        return (
                          <button
                            type="button"
                            className="ops-bar-row"
                            key={state.key}
                            aria-pressed={orderFilter === state.key}
                            aria-controls="ops-recent-orders"
                            disabled={loadingOrders || count === 0}
                            onClick={() =>
                              setOrderFilter((current) =>
                                current === state.key ? null : state.key,
                              )
                            }
                          >
                            <span className="ops-bar-caption">
                              <span>{state.label}</span>
                              <strong>{loadingOrders ? '—' : count}</strong>
                            </span>
                            <span className="ops-bar-track" aria-hidden="true">
                              <span
                                style={{
                                  width: `${orders.data.length ? (count / orders.data.length) * 100 : 0}%`,
                                }}
                              />
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                  {!loadingOrders &&
                    !orders.error &&
                    orders.data.length > 0 && (
                      <div className="ops-order-chart-footer">
                        <span role="status">
                          {orderFilter
                            ? `${orderStates.find((state) => state.key === orderFilter)?.label} · ${matchingOrders.length} de ${orders.data.length} órdenes`
                            : 'Selecciona un estado para filtrar.'}
                        </span>
                        {orderFilter && (
                          <button
                            type="button"
                            className="ops-filter-clear"
                            onClick={() => setOrderFilter(null)}
                          >
                            Ver todas
                          </button>
                        )}
                      </div>
                    )}
                </section>
              </div>
            )}
            {canMaintenance && (
              <section className="ops-status-card ops-status-card--attention">
                <div className="ops-status-head">
                  <span className="ops-status-icon">
                    <CircleAlert size={19} aria-hidden="true" />
                  </span>
                  <h2>Fallas abiertas</h2>
                  <button
                    type="button"
                    className="ops-status-action"
                    onClick={() => onNavigate('maintenance')}
                    aria-label="Ir a mantenimiento"
                    title="Ir a mantenimiento"
                  >
                    <ArrowRight size={16} aria-hidden="true" />
                  </button>
                </div>

                <div className="ops-attention-number">
                  <strong>
                    {loadingReports || reports.error ? '—' : openReports.length}
                  </strong>
                  <span>reportes abiertos</span>
                </div>
                {reports.error ? (
                  <p className="ops-empty">No se pudieron cargar las fallas.</p>
                ) : openReports.length ? (
                  <ul>
                    {openReports.slice(0, 3).map((r) => (
                      <li key={r.id}>
                        <strong>{r.code}</strong>
                        <span>{r.symptomDescription}</span>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="ops-attention-empty">
                    {loadingReports
                      ? 'Consultando…'
                      : 'Sin fallas abiertas en este contexto.'}
                  </p>
                )}
              </section>
            )}
          </div>
        )}
        {(showAlerts || showOrders) && (
          <div className="ops-alerts">
            {showOrders && (
              <section className="ops-work" id="ops-recent-orders">
                <div className="ops-work-heading">
                  <div>
                    <p className="ops-section-label">SEGUIMIENTO</p>
                    <h2>Órdenes recientes</h2>
                  </div>
                  <button
                    type="button"
                    className="ops-work-link"
                    onClick={() => onNavigate('production')}
                  >
                    Todas las órdenes <ArrowRight size={15} />
                  </button>
                </div>
                {orders.error ? (
                  <p className="ops-work-empty">
                    No se pudieron cargar las órdenes.
                  </p>
                ) : recentOrders.length ? (
                  <div className="ops-order-list">
                    {recentOrders.map((o) => (
                      <button
                        type="button"
                        key={o.id}
                        className="ops-order-row"
                        onClick={() =>
                          onOpenOrder
                            ? onOpenOrder(o.id)
                            : onNavigate('production')
                        }
                      >
                        <span className="ops-order-mark">
                          <Boxes size={16} />
                        </span>
                        <span className="ops-order-info">
                          <strong>{o.code}</strong>
                          <small>{o.description}</small>
                        </span>
                        <span className="ops-order-status">
                          {orderStates.find((s) => s.key === o.status)?.label ??
                            o.status}
                        </span>
                        <ArrowRight size={15} />
                      </button>
                    ))}
                  </div>
                ) : (
                  <p className="ops-work-empty">
                    {loadingOrders
                      ? 'Cargando órdenes…'
                      : orderFilter
                        ? 'No hay órdenes en este estado.'
                        : 'No hay órdenes para este contexto.'}
                  </p>
                )}
              </section>
            )}
            {canMaintenance && (
              <section className="ops-status-card ops-status-card--history">
                <div className="ops-status-head">
                  <span className="ops-status-icon">
                    <BarChart3 size={19} aria-hidden="true" />
                  </span>
                  <h2>Fallas registradas</h2>
                </div>
                <div className="ops-attention-number">
                  <strong>
                    {loadingReports || reports.error
                      ? '—'
                      : failureDays.reduce(
                          (total, day) => total + day.count,
                          0,
                        )}
                  </strong>
                  <span>en los últimos 7 días</span>
                </div>
                {reports.error ? (
                  <p className="ops-empty">No se pudieron cargar las fallas.</p>
                ) : loadingReports ? (
                  <p className="ops-empty">Consultando fallas…</p>
                ) : (
                  <div
                    className="ops-failure-chart"
                    role="group"
                    aria-label={`Fallas registradas por día: ${failureDays.map((day) => `${day.label}: ${day.count}`).join(', ')}`}
                  >
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart
                        data={failureDays}
                        margin={{ top: 22, right: 4, left: 4, bottom: 0 }}
                        accessibilityLayer
                      >
                        <defs>
                          <linearGradient
                            id="failure-bar-gradient"
                            x1="0"
                            y1="0"
                            x2="0"
                            y2="1"
                          >
                            <stop offset="0%" stopColor="#d7f83b" />
                            <stop offset="100%" stopColor="#94c91c" />
                          </linearGradient>
                        </defs>
                        <CartesianGrid
                          vertical={false}
                          stroke="#c7dce7"
                          strokeDasharray="3 5"
                        />
                        <XAxis
                          dataKey="label"
                          axisLine={false}
                          tickLine={false}
                          tickMargin={10}
                          interval={0}
                          tick={{ fill: '#4d6b79', fontSize: 10 }}
                        />
                        <YAxis
                          hide
                          allowDecimals={false}
                          domain={[0, 'dataMax + 1']}
                          tickCount={4}
                        />
                        <Tooltip
                          cursor={{ fill: '#cbdfe9', opacity: 0.45, radius: 7 }}
                          contentStyle={{
                            background: '#1d2c32',
                            border: 0,
                            borderRadius: 10,
                            color: '#fff',
                            fontSize: 12,
                          }}
                          labelStyle={{ color: '#cfe1e8', marginBottom: 4 }}
                          itemStyle={{ color: '#d7f83b' }}
                          formatter={(value) => [
                            `${value ?? 0} ${value === 1 ? 'falla' : 'fallas'}`,
                            'Registradas',
                          ]}
                        />
                        <Bar
                          dataKey="count"
                          fill="url(#failure-bar-gradient)"
                          radius={[7, 7, 2, 2]}
                          maxBarSize={28}
                          minPointSize={3}
                          isAnimationActive={!reduceMotion}
                          animationDuration={650}
                        >
                          {failureDays.map((day) => (
                            <Cell
                              key={day.key}
                              fill={
                                day.count
                                  ? 'url(#failure-bar-gradient)'
                                  : '#a9c1cd'
                              }
                            />
                          ))}
                          <LabelList
                            dataKey="count"
                            position="top"
                            fill="#42616e"
                            fontSize={10}
                            fontWeight={600}
                          />
                        </Bar>
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </section>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
