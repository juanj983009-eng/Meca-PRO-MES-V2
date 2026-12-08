import { useMemo, useState } from 'react';
import { ArrowRight } from 'lucide-react';
import { Cell, Pie, PieChart } from 'recharts';
import type { Machine } from '../../api/types';

export const machineStates = [
  { key: 'EN_PRODUCCION', label: 'En producción', color: '#bdf135' },
  { key: 'OPERATIVA', label: 'Operativas', color: '#6795a4' },
  { key: 'DETENIDA', label: 'Detenidas', color: '#e4ae60' },
  { key: 'MANTENIMIENTO', label: 'Mantenimiento', color: '#de8469' },
  { key: 'FUERA_DE_SERVICIO', label: 'Fuera de servicio', color: '#9cabb1' },
] as const;

export type MachineStateKey = (typeof machineStates)[number]['key'];

const PREVIEW_LIMIT = 3;

interface Props {
  machines: Machine[];
  loading: boolean;
  error: boolean;
  onNavigateResources: () => void;
}

function formatPercent(count: number, total: number): string {
  if (total <= 0) return '0%';
  const pct = (count / total) * 100;
  const rounded = Number(pct.toFixed(1));
  return `${rounded}%`;
}

export function MachineStatusCard({
  machines,
  loading,
  error,
  onNavigateResources,
}: Props) {
  const [selectedStatus, setSelectedStatus] = useState<MachineStateKey | null>(
    null,
  );
  const [hoveredStatus, setHoveredStatus] = useState<MachineStateKey | null>(
    null,
  );
  const [focusedStatus, setFocusedStatus] = useState<MachineStateKey | null>(
    null,
  );

  const machineCounts = useMemo(
    () =>
      machineStates.map((s) => ({
        ...s,
        count: machines.filter((m) => m.operationalStatus === s.key).length,
      })),
    [machines],
  );

  const activeSlices = useMemo(
    () => machineCounts.filter((s) => s.count > 0),
    [machineCounts],
  );

  const activeSelectedStatus = useMemo(
    () =>
      selectedStatus && activeSlices.some((s) => s.key === selectedStatus)
        ? selectedStatus
        : null,
    [activeSlices, selectedStatus],
  );

  const toggleStatus = (key: MachineStateKey) => {
    setSelectedStatus((prev) => (prev === key ? null : key));
  };

  const inspectedKey = hoveredStatus ?? focusedStatus;
  const inspectedState = useMemo(
    () =>
      inspectedKey
        ? (activeSlices.find((s) => s.key === inspectedKey) ?? null)
        : null,
    [activeSlices, inspectedKey],
  );

  const selectedState = useMemo(
    () =>
      activeSelectedStatus
        ? (machineCounts.find((s) => s.key === activeSelectedStatus) ?? null)
        : null,
    [machineCounts, activeSelectedStatus],
  );

  const filteredMachines = useMemo(
    () =>
      activeSelectedStatus
        ? machines.filter((m) => m.operationalStatus === activeSelectedStatus)
        : machines,
    [machines, activeSelectedStatus],
  );

  const visibleMachines = filteredMachines.slice(0, PREVIEW_LIMIT);
  const hasChartData = !loading && activeSlices.length > 0;
  const reduceMotion =
    typeof window === 'undefined' ||
    !window.matchMedia ||
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  return (
    <section className="ops-panel" aria-busy={loading}>
      <div className="ops-panel-heading">
        <div>
          <p className="ops-section-label">RECURSOS</p>
          <h2>Estado de máquinas</h2>
          <p>Distribución de equipos activos</p>
        </div>
        <button
          type="button"
          className="ops-link"
          onClick={onNavigateResources}
        >
          Ver recursos <ArrowRight size={15} />
        </button>
      </div>

      {error ? (
        <p className="ops-empty">
          No se pudieron cargar las máquinas. Intenta actualizar.
        </p>
      ) : (
        <>
          <div className="ops-machine-chart">
            <div className="ops-donut-wrap">
              <PieChart
                width={112}
                height={112}
                aria-label="Gráfico de estado de máquinas"
              >
                {hasChartData ? (
                  <Pie
                    data={activeSlices}
                    dataKey="count"
                    nameKey="label"
                    cx="50%"
                    cy="50%"
                    innerRadius={38}
                    outerRadius={52}
                    paddingAngle={activeSlices.length > 1 ? 2 : 0}
                    startAngle={90}
                    endAngle={-270}
                    stroke="none"
                    isAnimationActive={!reduceMotion}
                    animationBegin={0}
                    animationDuration={850}
                    animationEasing="ease-out"
                    onMouseEnter={(_, index) => {
                      const slice = activeSlices[index];
                      if (slice) setHoveredStatus(slice.key);
                    }}
                    onMouseLeave={() => setHoveredStatus(null)}
                    onClick={(data) => {
                      const key = (data as { key?: MachineStateKey })?.key;
                      if (key) toggleStatus(key);
                    }}
                  >
                    {activeSlices.map((entry) => {
                      const isSelected = activeSelectedStatus === entry.key;
                      const isDimmed =
                        activeSelectedStatus !== null && !isSelected;
                      return (
                        <Cell
                          key={entry.key}
                          fill={entry.color}
                          fillOpacity={
                            isDimmed
                              ? 0.3
                              : inspectedKey && inspectedKey !== entry.key
                                ? 0.55
                                : 1
                          }
                          stroke={isSelected ? '#1d2c32' : 'none'}
                          strokeWidth={isSelected ? 2 : 0}
                          style={{ cursor: 'pointer', outline: 'none' }}
                          tabIndex={0}
                          role="button"
                          aria-label={`${entry.label}: ${entry.count} máquinas (${formatPercent(entry.count, machines.length)})`}
                          aria-pressed={isSelected}
                          onFocus={() => setFocusedStatus(entry.key)}
                          onBlur={() =>
                            setFocusedStatus((prev) =>
                              prev === entry.key ? null : prev,
                            )
                          }
                          onKeyDown={(e) => {
                            if (e.key === 'Enter' || e.key === ' ') {
                              e.preventDefault();
                              toggleStatus(entry.key);
                            }
                          }}
                        />
                      );
                    })}
                  </Pie>
                ) : (
                  <Pie
                    data={[{ key: 'EMPTY', label: 'Sin datos', count: 1 }]}
                    dataKey="count"
                    cx="50%"
                    cy="50%"
                    innerRadius={38}
                    outerRadius={52}
                    startAngle={90}
                    endAngle={-270}
                    stroke="none"
                    isAnimationActive={false}
                  >
                    <Cell fill="#d7e1e5" />
                  </Pie>
                )}
              </PieChart>
              <div className="ops-donut-center" aria-hidden="true">
                <strong>{loading ? '—' : machines.length}</strong>
                <small>máquinas</small>
              </div>
              {inspectedState && (
                <div className="ops-donut-tooltip" aria-hidden="true">
                  <span className="ops-donut-tooltip-label">
                    <span
                      className="ops-dot"
                      style={{ background: inspectedState.color }}
                    />
                    {inspectedState.label}
                  </span>
                  <strong>
                    {inspectedState.count}{' '}
                    {inspectedState.count === 1 ? 'máquina' : 'máquinas'}
                  </strong>
                  <small>
                    {formatPercent(inspectedState.count, machines.length)} del
                    total
                  </small>
                </div>
              )}
            </div>

            <ul
              className="ops-legend"
              aria-label="Leyenda de estado de máquinas"
            >
              {machineCounts.map((s) => {
                const isZero = !loading && s.count === 0;
                const isSelected = activeSelectedStatus === s.key;
                return (
                  <li key={s.key}>
                    <button
                      type="button"
                      className={`ops-legend-btn${isSelected ? ' is-selected' : ''}${isZero ? ' is-zero' : ''}`}
                      disabled={loading || isZero}
                      aria-pressed={isSelected}
                      title={
                        isZero
                          ? `Sin máquinas en estado ${s.label.toLowerCase()}`
                          : `Filtrar por ${s.label}`
                      }
                      onClick={() => toggleStatus(s.key)}
                      onMouseEnter={() => {
                        if (!loading && s.count > 0) setHoveredStatus(s.key);
                      }}
                      onMouseLeave={() =>
                        setHoveredStatus((prev) =>
                          prev === s.key ? null : prev,
                        )
                      }
                      onFocus={() => {
                        if (!loading && s.count > 0) setFocusedStatus(s.key);
                      }}
                      onBlur={() =>
                        setFocusedStatus((prev) =>
                          prev === s.key ? null : prev,
                        )
                      }
                    >
                      <span
                        className="ops-dot"
                        style={{ background: s.color }}
                      />
                      <span className="ops-legend-label">{s.label}</span>
                      <strong>{loading ? '—' : s.count}</strong>
                    </button>
                  </li>
                );
              })}
            </ul>
          </div>

          {selectedState && !loading && (
            <div className="ops-filter-bar">
              <span>
                Filtro: <strong>{selectedState.label}</strong> (
                {filteredMachines.length})
              </span>
              <button
                type="button"
                className="ops-filter-clear"
                onClick={() => setSelectedStatus(null)}
              >
                Ver todas
              </button>
            </div>
          )}

          {!loading && machines.length > 0 && (
            <div
              className="ops-machine-readout"
              role="status"
              aria-live="polite"
            >
              {inspectedState ? (
                <>
                  <span
                    className="ops-dot"
                    style={{ background: inspectedState.color }}
                    aria-hidden="true"
                  />
                  <span>
                    <strong>{inspectedState.label}</strong>:{' '}
                    {inspectedState.count}{' '}
                    {inspectedState.count === 1 ? 'máquina' : 'máquinas'} (
                    {formatPercent(inspectedState.count, machines.length)})
                  </span>
                </>
              ) : (
                <span>Selecciona un estado para filtrar.</span>
              )}
            </div>
          )}

          {loading ? (
            <p className="ops-empty">Consultando máquinas…</p>
          ) : machines.length === 0 ? (
            <p className="ops-empty">
              No hay máquinas activas en este contexto.
            </p>
          ) : (
            <>
              <div className="ops-machine-list">
                {visibleMachines.map((machine) => (
                  <div key={machine.id}>
                    <span>
                      <strong>{machine.name}</strong>
                      <small>
                        {machine.code} ·{' '}
                        {machine.currentLocation?.workstationCode ||
                          'Sin estación'}
                      </small>
                    </span>
                    <span>
                      {machineStates.find(
                        (state) => state.key === machine.operationalStatus,
                      )?.label ?? machine.operationalStatus}
                    </span>
                  </div>
                ))}
              </div>
              {filteredMachines.length > PREVIEW_LIMIT && (
                <div className="ops-machine-more">
                  <span>
                    Mostrando {visibleMachines.length} de{' '}
                    {filteredMachines.length} máquinas
                  </span>
                  <button
                    type="button"
                    className="ops-link-inline"
                    onClick={onNavigateResources}
                  >
                    Ir a Recursos <ArrowRight size={13} />
                  </button>
                </div>
              )}
            </>
          )}
        </>
      )}
    </section>
  );
}
