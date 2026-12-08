import React from 'react';
import type { DeviceContextResponse } from '../execution.types';
import { StatusBadge } from '../../../components/common/StatusBadge';
import { AlertTriangle, Cpu, MapPin, RefreshCw, Tablet } from 'lucide-react';

export interface OperatorStationHeaderProps {
  context: DeviceContextResponse;
  onRefresh: () => void;
  refreshing: boolean;
  canReportFailure?: boolean;
  onOpenReportFailure?: () => void;
}

export const OperatorStationHeader: React.FC<OperatorStationHeaderProps> = ({
  context,
  onRefresh,
  refreshing,
  canReportFailure = false,
  onOpenReportFailure,
}) => {
  const workstation = context.workstation;
  const area = context.area;
  const plant = context.plant;
  const machine = context.currentMachine;
  const device = context.device;

  return (
    <header
      data-testid="operator-station-header"
      className="meca-station-header"
    >
      {/* Zona 1: Estación */}
      <div className="meca-station-zone-primary">
        <p className="meca-station-eyebrow">
          <span className="meca-station-eyebrow-dot" aria-hidden="true" />
          PUESTO DE TRABAJO
        </p>

        <h1
          data-testid="station-workstation-title"
          className="meca-station-title"
        >
          <span className="meca-station-code">{workstation?.code}</span>
          {workstation?.name && (
            <>
              <span className="meca-station-sep" aria-hidden="true">
                {' — '}
              </span>
              <span className="meca-station-name">{workstation.name}</span>
            </>
          )}
        </h1>

        <p
          data-testid="station-location-subtitle"
          className="meca-station-location"
        >
          <MapPin size={13} strokeWidth={1.8} aria-hidden="true" />
          <span>
            {plant?.name || plant?.code} · {area?.name || area?.code}
          </span>
        </p>
      </div>

      {/* Zona 2: Máquina y terminal */}
      <div className="meca-station-zone-machine">
        <div className="meca-station-machine-row">
          {machine ? (
            <span
              data-testid="station-machine-assigned"
              className="meca-station-machine"
            >
              <Cpu size={14} strokeWidth={1.8} aria-hidden="true" />
              <span className="meca-station-machine-text">
                Máquina:{' '}
                <strong className="meca-machine-code">{machine.code}</strong>
                {machine.name ? ` (${machine.name})` : ''}
              </span>
              <StatusBadge status={machine.status} />
            </span>
          ) : (
            <span
              data-testid="station-no-machine"
              className="meca-station-no-machine"
            >
              Sin máquina asignada actualmente
            </span>
          )}
        </div>

        {device && (
          <div className="meca-station-device-row">
            <span
              data-testid="station-device-badge"
              className="meca-station-device-badge"
            >
              <Tablet size={13} strokeWidth={1.8} aria-hidden="true" />
              <span>Terminal {device.code}</span>
            </span>
          </div>
        )}
      </div>

      {/* Zona 3: Acciones */}
      <div className="meca-station-zone-actions">
        <button
          type="button"
          className="meca-station-btn meca-station-btn--secondary"
          onClick={onRefresh}
          disabled={refreshing}
          data-testid="station-refresh-button"
          aria-label="Actualizar puesto de trabajo"
        >
          <RefreshCw
            size={15}
            strokeWidth={1.9}
            className={refreshing ? 'meca-spin' : undefined}
            aria-hidden="true"
          />
          <span>{refreshing ? 'Actualizando...' : 'Actualizar'}</span>
        </button>

        {canReportFailure && machine && onOpenReportFailure && (
          <button
            type="button"
            className="meca-station-btn meca-station-btn--danger"
            onClick={onOpenReportFailure}
            data-testid="operator-report-failure-button"
          >
            <AlertTriangle size={15} strokeWidth={1.9} aria-hidden="true" />
            <span>Reportar Falla</span>
          </button>
        )}
      </div>
    </header>
  );
};
