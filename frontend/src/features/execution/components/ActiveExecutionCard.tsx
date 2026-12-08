import React, { useEffect, useState } from 'react';
import type {
  EnrichedActiveExecution,
  DowntimeEvent,
  ActiveDowntimeStatus,
} from '../execution.types';
import { formatElapsedTime } from '../utils/timer';
import { Button } from '../../../components/common/Button';
import { CheckCircle2, Pause, Play, AlertTriangle } from 'lucide-react';
import { DowntimeHistoryPanel } from './DowntimeHistoryPanel';

export interface ActiveExecutionCardProps {
  execution: EnrichedActiveExecution;
  canFinalizeExecution?: boolean;
  canStartDowntime?: boolean;
  canEndDowntime?: boolean;
  canViewDowntime?: boolean;
  /** Backward compatibility aliases */
  canFinalize?: boolean;
  canStart?: boolean;
  activeDowntime?: DowntimeEvent | null;
  activeDowntimeStatus?: ActiveDowntimeStatus;
  activeDowntimeError?: string | null;
  downtimeHistory?: DowntimeEvent[];
  downtimeHistoryError?: string | null;
  onOpenComplete: () => void;
  onOpenStartDowntime?: () => void;
  onEndDowntime?: () => void;
  isSubmittingEndDowntime?: boolean;
  disabled?: boolean;
}

export const ActiveExecutionCard: React.FC<ActiveExecutionCardProps> = ({
  execution,
  canFinalizeExecution,
  canStartDowntime,
  canEndDowntime,
  canViewDowntime = true,
  canFinalize,
  canStart,
  activeDowntime = null,
  activeDowntimeStatus = 'NONE',
  activeDowntimeError = null,
  downtimeHistory = [],
  downtimeHistoryError = null,
  onOpenComplete,
  onOpenStartDowntime,
  onEndDowntime,
  isSubmittingEndDowntime = false,
  disabled = false,
}) => {
  const [now, setNow] = useState<Date>(() => new Date());

  useEffect(() => {
    // Client-side timer tick every 1000ms
    const timer = setInterval(() => {
      setNow(new Date());
    }, 1000);

    return () => {
      clearInterval(timer);
    };
  }, []);

  const effectiveCanFinalize = canFinalizeExecution ?? canFinalize ?? false;
  const effectiveCanStartDowntime = canStartDowntime ?? canStart ?? false;
  const effectiveCanEndDowntime = canEndDowntime ?? canFinalize ?? false;
  const effectiveCanViewDowntime = canViewDowntime;

  const isDowntimeActive =
    activeDowntimeStatus === 'ACTIVE' || Boolean(activeDowntime);
  const isDowntimeError =
    activeDowntimeStatus === 'ERROR' || Boolean(activeDowntimeError);

  const elapsed = formatElapsedTime(execution.startedAt, now);
  const downtimeElapsed =
    isDowntimeActive && activeDowntime
      ? formatElapsedTime(activeDowntime.startedAt, now)
      : null;

  const startedTimeFormatted = new Date(execution.startedAt).toLocaleTimeString(
    [],
    {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    },
  );

  const downtimeStartedTimeFormatted = activeDowntime
    ? new Date(activeDowntime.startedAt).toLocaleTimeString([], {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
      })
    : null;

  return (
    <section
      data-testid="active-execution-card"
      aria-label="Operación activa en curso"
      className={`meca-active-execution ${
        isDowntimeActive ? 'meca-active-execution--downtime' : ''
      }`}
    >
      {/* Header Operational Surface */}
      <div className="meca-active-header">
        <div className="meca-active-header-top">
          <div className="meca-active-status-wrap">
            {isDowntimeActive ? (
              <span
                data-testid="active-downtime-badge"
                className="meca-active-badge meca-active-badge--warning"
              >
                <span
                  className="meca-active-dot meca-active-dot--warning"
                  aria-hidden="true"
                />
                Parada activa
              </span>
            ) : (
              <span
                data-testid="active-execution-badge"
                className="meca-active-badge"
              >
                <span className="meca-active-dot" aria-hidden="true" />
                En Ejecución
              </span>
            )}
            <span className="meca-active-started">
              Iniciada a las {startedTimeFormatted}
            </span>
          </div>
        </div>

        <div className="meca-active-op-row">
          <h2 className="meca-active-op-title">
            <span data-testid="active-operation-code">
              {execution.operationCode || '—'}
            </span>
            {execution.operationType && (
              <span
                data-testid="active-operation-type"
                className="meca-active-op-type"
              >
                {' · '}
                {execution.operationType}
              </span>
            )}
          </h2>

          <div className="meca-active-identifiers">
            <span className="meca-active-id-block">
              <span className="meca-active-id-label">OT:</span>
              <strong
                data-testid="active-work-order-code"
                className="meca-active-id-val"
              >
                {execution.workOrderCode || '—'}
              </strong>
            </span>
            <span className="meca-active-id-sep">·</span>
            <span className="meca-active-id-block">
              <span className="meca-active-id-label">HP:</span>
              <strong
                data-testid="active-hp-code"
                className="meca-active-id-val"
              >
                {execution.hpCode || '—'}
              </strong>
            </span>
          </div>
        </div>
      </div>

      {/* Active Downtime Error Notice (when GET active downtime failed) */}
      {isDowntimeError && (
        <div
          data-testid="active-downtime-error-banner"
          role="alert"
          className="meca-active-downtime-error-banner"
        >
          <AlertTriangle
            size={18}
            className="meca-downtime-icon-warning"
            aria-hidden="true"
          />
          <span>
            {activeDowntimeError ||
              'No se pudo verificar el estado de paradas. Actualiza para continuar.'}
          </span>
        </div>
      )}

      {/* Active Downtime Notice & Reason Details */}
      {isDowntimeActive && activeDowntime && (
        <div
          data-testid="active-downtime-banner"
          className="meca-active-downtime-banner"
        >
          <div className="meca-active-downtime-info">
            <div className="meca-active-downtime-headline">
              <AlertTriangle
                size={18}
                className="meca-downtime-icon-warning"
                aria-hidden="true"
              />
              <span className="meca-active-downtime-title">
                Motivo de parada:{' '}
                <strong
                  data-testid="active-downtime-reason"
                  className="meca-active-downtime-reason-text"
                >
                  [{activeDowntime.reasonCode}] {activeDowntime.reasonName}
                </strong>
              </span>
            </div>
            <div className="meca-active-downtime-meta">
              <span className="meca-downtime-category-badge">
                {activeDowntime.reasonCategory}
              </span>
              <span
                className={`meca-downtime-planned-badge ${
                  activeDowntime.planned
                    ? 'meca-downtime-planned'
                    : 'meca-downtime-unplanned'
                }`}
              >
                {activeDowntime.planned ? 'Planificada' : 'No planificada'}
              </span>
              {downtimeStartedTimeFormatted && (
                <span className="meca-active-downtime-time">
                  Iniciada a las {downtimeStartedTimeFormatted}
                </span>
              )}
            </div>
            {activeDowntime.note && (
              <p
                data-testid="active-downtime-note"
                className="meca-active-downtime-note"
              >
                {activeDowntime.note}
              </p>
            )}
          </div>
        </div>
      )}

      {/* Center: Timers Section */}
      <div
        className={`meca-active-timers-container ${
          isDowntimeActive ? 'meca-active-timers-container--dual' : ''
        }`}
      >
        {/* Gross Cycle Timer */}
        <div className="meca-active-timer-section">
          <span className="meca-active-timer-label">
            TIEMPO TRANSCURRIDO DE CICLO
          </span>
          <div
            data-testid="active-execution-timer"
            className="meca-active-timer"
          >
            {elapsed}
          </div>
        </div>

        {/* Active Downtime Timer (if downtime is active) */}
        {isDowntimeActive && downtimeElapsed && (
          <div className="meca-active-timer-section meca-active-timer-section--downtime">
            <span className="meca-active-timer-label meca-active-timer-label--warning">
              TIEMPO EN PARADA
            </span>
            <div
              data-testid="active-downtime-timer"
              className="meca-active-timer meca-active-timer--warning"
            >
              {downtimeElapsed}
            </div>
          </div>
        )}
      </div>

      {/* Below: Structured Row of Data */}
      <div className="meca-active-data-row">
        <div className="meca-active-data-col">
          <span className="meca-active-data-label">CANTIDAD PLANIFICADA</span>
          <span
            data-testid="active-planned-qty"
            className="meca-active-data-val"
          >
            {execution.plannedQty !== undefined && execution.plannedQty !== null
              ? execution.plannedQty
              : '—'}
            {execution.unitOfMeasure ? ` ${execution.unitOfMeasure}` : ''}
          </span>
        </div>

        <div className="meca-active-data-col">
          <span className="meca-active-data-label">ESTACIÓN</span>
          <span className="meca-active-data-val">
            {execution.workstationCode || '—'}
          </span>
        </div>

        <div className="meca-active-data-col">
          <span className="meca-active-data-label">MÁQUINA</span>
          <span className="meca-active-data-val">
            {execution.machineCode || '—'}
          </span>
        </div>

        <div className="meca-active-data-col">
          <span className="meca-active-data-label">HORA INICIO</span>
          <span className="meca-active-data-val">{startedTimeFormatted}</span>
        </div>
      </div>

      {/* Action Bar */}
      <div className="meca-active-actions">
        {isDowntimeActive ? (
          <div className="meca-active-actions-downtime">
            {/* Dominant Primary CTA: Reanudar producción (gated by PARADA_FINALIZAR) */}
            {effectiveCanEndDowntime && (
              <Button
                type="button"
                variant="primary"
                dominant={true}
                onClick={onEndDowntime}
                disabled={disabled || isSubmittingEndDowntime}
                data-testid="resume-production-button"
                icon={<Play size={18} strokeWidth={2} aria-hidden="true" />}
                style={{ width: '100%', minHeight: '48px' }}
              >
                {isSubmittingEndDowntime
                  ? 'Reanudando...'
                  : 'Reanudar producción'}
              </Button>
            )}

            {/* Finalizar Operación is disabled with explanatory hint */}
            {effectiveCanFinalize && (
              <div className="meca-active-disabled-action-wrap">
                <Button
                  type="button"
                  variant="secondary"
                  dominant={false}
                  onClick={onOpenComplete}
                  disabled={true}
                  data-testid="finish-execution-button"
                  icon={
                    <CheckCircle2
                      size={18}
                      strokeWidth={1.75}
                      aria-hidden="true"
                    />
                  }
                  style={{ width: '100%', minHeight: '40px' }}
                >
                  Finalizar Operación
                </Button>
                <span
                  data-testid="finish-execution-disabled-hint"
                  className="meca-active-disabled-hint"
                >
                  Finaliza la parada antes de completar la ejecución.
                </span>
              </div>
            )}
          </div>
        ) : isDowntimeError ? (
          <div className="meca-active-actions-downtime">
            {/* When downtime state is UNKNOWN/ERROR, Finalizar Operación remains disabled */}
            {effectiveCanFinalize && (
              <div className="meca-active-disabled-action-wrap">
                <Button
                  type="button"
                  variant="secondary"
                  dominant={false}
                  onClick={onOpenComplete}
                  disabled={true}
                  data-testid="finish-execution-button"
                  icon={
                    <CheckCircle2
                      size={18}
                      strokeWidth={1.75}
                      aria-hidden="true"
                    />
                  }
                  style={{ width: '100%', minHeight: '48px' }}
                >
                  Finalizar Operación
                </Button>
                <span
                  data-testid="finish-execution-disabled-hint"
                  className="meca-active-disabled-hint"
                >
                  No se pudo verificar el estado de paradas. Actualiza para
                  continuar.
                </span>
              </div>
            )}
          </div>
        ) : (
          <div className="meca-active-actions-normal">
            {effectiveCanStartDowntime && (
              <Button
                type="button"
                variant="secondary"
                dominant={false}
                onClick={onOpenStartDowntime}
                disabled={disabled}
                data-testid="start-downtime-button"
                icon={<Pause size={18} strokeWidth={1.75} aria-hidden="true" />}
                style={{ minHeight: '48px', flex: '1' }}
              >
                Iniciar parada
              </Button>
            )}

            {effectiveCanFinalize && (
              <Button
                type="button"
                variant="success"
                dominant={true}
                onClick={onOpenComplete}
                disabled={disabled}
                data-testid="finish-execution-button"
                icon={
                  <CheckCircle2
                    size={18}
                    strokeWidth={1.75}
                    aria-hidden="true"
                  />
                }
                style={{ minHeight: '48px', flex: '2' }}
              >
                Finalizar Operación
              </Button>
            )}
          </div>
        )}
      </div>

      {/* Compact Downtime History Panel */}
      {effectiveCanViewDowntime &&
        (downtimeHistory.length > 0 || Boolean(downtimeHistoryError)) && (
          <DowntimeHistoryPanel
            events={downtimeHistory}
            errorMessage={downtimeHistoryError}
          />
        )}
    </section>
  );
};
