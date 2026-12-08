import React, { useMemo } from 'react';
import { Cell, Pie, PieChart } from 'recharts';

export interface WorkersSummaryChartProps {
  total: number;
  active: number;
  inactive: number;
}

function formatShare(count: number, total: number): string {
  if (total <= 0) return '0%';
  return `${Math.round((count / total) * 100)}%`;
}

/**
 * Gráfico de dona (Recharts) para la distribución de trabajadores activos e inactivos
 * dentro del alcance autorizado cargado en la vista Identidad > Trabajadores.
 */
export const WorkersSummaryChart: React.FC<WorkersSummaryChartProps> = ({
  total,
  active,
  inactive,
}) => {
  const prefersReducedMotion =
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const categories = useMemo(
    () => [
      {
        key: 'active',
        label: 'Activos',
        value: active,
        color: '#9ec015',
        swatchClass: 'meca-workers-summary-swatch--active',
      },
      {
        key: 'inactive',
        label: 'Inactivos',
        value: inactive,
        color: '#7f9aa9',
        swatchClass: 'meca-workers-summary-swatch--inactive',
      },
    ],
    [active, inactive],
  );

  const nonZeroSlices = useMemo(
    () => categories.filter((c) => c.value > 0),
    [categories],
  );

  const accessibleSummary =
    total > 0
      ? `Distribución de ${total} trabajadores en alcance: ${active} activos (${formatShare(active, total)}) y ${inactive} inactivos (${formatShare(inactive, total)}).`
      : 'Sin trabajadores registrados en tu alcance: 0 activos y 0 inactivos.';

  return (
    <div
      className="meca-workers-chart-card"
      data-testid="workers-summary-chart"
    >
      <div className="meca-workers-chart-head">
        <span className="meca-workers-chart-title">
          Distribución por estado
        </span>
      </div>

      <div className="meca-workers-chart-body">
        <div
          className="meca-workers-donut-wrap"
          role="img"
          aria-label={accessibleSummary}
        >
          <PieChart width={136} height={136}>
            {nonZeroSlices.length > 0 ? (
              <Pie
                data={nonZeroSlices}
                dataKey="value"
                nameKey="label"
                cx="50%"
                cy="50%"
                innerRadius={40}
                outerRadius={58}
                paddingAngle={nonZeroSlices.length > 1 ? 3 : 0}
                startAngle={90}
                endAngle={-270}
                stroke="none"
                isAnimationActive={!prefersReducedMotion}
              >
                {nonZeroSlices.map((entry) => (
                  <Cell key={entry.key} fill={entry.color} />
                ))}
              </Pie>
            ) : (
              <Pie
                data={[{ key: 'empty', label: 'Sin registros', value: 1 }]}
                dataKey="value"
                cx="50%"
                cy="50%"
                innerRadius={40}
                outerRadius={58}
                startAngle={90}
                endAngle={-270}
                stroke="none"
                isAnimationActive={false}
              >
                <Cell fill="#d7e1e5" />
              </Pie>
            )}
          </PieChart>
          <div className="meca-workers-donut-center" aria-hidden="true">
            <strong>{total}</strong>
            <small>{total === 1 ? 'registro' : 'registros'}</small>
          </div>
        </div>

        <ul
          className="meca-workers-chart-legend"
          aria-label="Leyenda de distribución de trabajadores"
        >
          {categories.map((cat) => (
            <li
              key={cat.key}
              className={`meca-workers-chart-legend-item ${
                cat.value === 0 ? 'is-zero' : ''
              }`}
              data-testid={`workers-chart-legend-${cat.key}`}
            >
              <span className="meca-workers-chart-legend-label">
                <span
                  className={`meca-workers-summary-swatch ${cat.swatchClass}`}
                  aria-hidden="true"
                />
                <span>{cat.label}</span>
              </span>
              <span className="meca-workers-chart-legend-values">
                <strong>{cat.value}</strong>
                <span className="meca-workers-chart-legend-pct">
                  ({formatShare(cat.value, total)})
                </span>
              </span>
            </li>
          ))}
        </ul>
      </div>

      <p
        className="meca-workers-chart-caption"
        data-testid="workers-chart-caption"
      >
        {accessibleSummary}
      </p>
    </div>
  );
};
