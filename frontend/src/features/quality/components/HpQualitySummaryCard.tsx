import React from 'react';
import { AlertTriangle, RotateCw } from 'lucide-react';
import type { HpQualitySummary } from '../quality.types';
import { QualityStateBadge } from './QualityStateBadge';

export interface HpQualitySummaryCardProps {
  summary: HpQualitySummary;
}

export const HpQualitySummaryCard: React.FC<HpQualitySummaryCardProps> = ({
  summary,
}) => {
  const getReworkStatusLabel = () => {
    if (!summary.activeReworkCycleId) return null;
    if (summary.activeReworkOperationStatus === 'COMPLETED') {
      return 'Reproceso completado · pendiente de reinspección';
    }
    return 'Reproceso en curso';
  };

  const reworkStatus = getReworkStatusLabel();
  const hasPendingDisposition = summary.pendingDispositionQty > 0;
  const isNcPendingState =
    summary.qualityState === 'NON_CONFORMING_PENDING_DISPOSITION';
  const showCombinedNcIndicator = isNcPendingState && hasPendingDisposition;
  const pendingUnitLabel =
    summary.pendingDispositionQty === 1
      ? 'unidad pendiente de disposición'
      : 'unidades pendientes de disposición';

  return (
    <section
      className="meca-quality-summary-card"
      data-testid="hp-quality-summary-card"
      aria-labelledby="summary-title"
    >
      <div className="meca-quality-summary-header">
        <div className="meca-quality-summary-header-top">
          <div className="meca-quality-summary-ident">
            <h2 id="summary-title" className="meca-quality-summary-hp">
              {summary.hpCode}
            </h2>
            {showCombinedNcIndicator ? (
              <span
                className="meca-quality-summary-pill meca-quality-summary-pill--alert"
                data-testid="summary-combined-nc-indicator"
              >
                <AlertTriangle size={12} strokeWidth={2.1} aria-hidden="true" />
                <span>
                  <span className="meca-quality-summary-pill-qty">
                    {summary.pendingDispositionQty}
                  </span>{' '}
                  {pendingUnitLabel}
                </span>
              </span>
            ) : (
              <QualityStateBadge state={summary.qualityState} />
            )}
          </div>

          <span className="meca-quality-summary-meta">
            Total Inspecciones: <strong>{summary.inspectionsCount}</strong>
            {summary.reworkCyclesCount > 0 && (
              <>
                {' · '}
                Ciclos Reproceso: <strong>{summary.reworkCyclesCount}</strong>
              </>
            )}
          </span>
        </div>

        {(reworkStatus ||
          (!showCombinedNcIndicator && hasPendingDisposition)) && (
          <div className="meca-quality-summary-subrow">
            {!showCombinedNcIndicator && hasPendingDisposition && (
              <span
                className="meca-quality-summary-pill meca-quality-summary-pill--alert"
                data-testid="summary-pending-disposition-pill"
              >
                <AlertTriangle size={12} strokeWidth={2.1} aria-hidden="true" />
                <span>
                  <span className="meca-quality-summary-pill-qty">
                    {summary.pendingDispositionQty}
                  </span>{' '}
                  {pendingUnitLabel}
                </span>
              </span>
            )}

            {reworkStatus && (
              <span className="meca-quality-summary-pill meca-quality-summary-pill--info">
                <RotateCw size={12} strokeWidth={2.1} aria-hidden="true" />
                <span>Estado de reproceso: {reworkStatus}</span>
              </span>
            )}
          </div>
        )}
      </div>

      {/* 4 Balance Metrics: independent, compact, left-aligned cards */}
      <div className="meca-quality-balance-strip">
        <div className="meca-quality-balance-item meca-quality-balance-item--primary">
          <span className="meca-quality-balance-label meca-quality-balance-label--primary">
            <span className="meca-quality-balance-dot" aria-hidden="true" />
            Planificado
          </span>
          <span
            className="meca-quality-balance-val meca-quality-balance-val--primary"
            data-testid="summary-planned-qty"
          >
            {summary.plannedQty}
          </span>
        </div>

        <div
          className={`meca-quality-balance-item ${
            summary.totalReleasedQty > 0
              ? 'meca-quality-balance-item--released'
              : ''
          }`}
        >
          <span className="meca-quality-balance-label">Total Liberado</span>
          <span
            className={`meca-quality-balance-val ${
              summary.totalReleasedQty > 0
                ? 'meca-quality-balance-val--released'
                : 'meca-quality-balance-val--zero'
            }`}
            data-testid="summary-released-qty"
          >
            {summary.totalReleasedQty}
          </span>
        </div>

        <div
          className={`meca-quality-balance-item ${
            summary.totalScrapQty > 0 ? 'meca-quality-balance-item--scrap' : ''
          }`}
        >
          <span className="meca-quality-balance-label">Total Scrap</span>
          <span
            className={`meca-quality-balance-val ${
              summary.totalScrapQty > 0
                ? 'meca-quality-balance-val--scrap'
                : 'meca-quality-balance-val--zero'
            }`}
            data-testid="summary-scrap-qty"
          >
            {summary.totalScrapQty}
          </span>
        </div>

        <div
          className={`meca-quality-balance-item ${
            summary.pendingInspectionQty > 0
              ? 'meca-quality-balance-item--pending'
              : ''
          }`}
        >
          <span className="meca-quality-balance-label">Pendiente Insp.</span>
          <span
            className={`meca-quality-balance-val ${
              summary.pendingInspectionQty > 0
                ? 'meca-quality-balance-val--pending'
                : 'meca-quality-balance-val--zero'
            }`}
            data-testid="summary-pending-qty"
          >
            {summary.pendingInspectionQty}
          </span>
        </div>
      </div>
    </section>
  );
};
