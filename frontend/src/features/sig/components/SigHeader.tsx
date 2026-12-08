import React from 'react';
import {
  AlertTriangle,
  CheckSquare,
  FileSpreadsheet,
  HardHat,
  Plus,
  RefreshCw,
  Trash2,
} from 'lucide-react';
import { Button } from '../../../components/common/Button';
import type { SigTab } from '../sig.types';

export interface SigHeaderProps {
  activeTab: SigTab;
  onSelectTab: (tab: SigTab) => void;
  onRefresh: () => void;
  refreshing: boolean;
  scopeLabel?: string;
  // Counters
  openEventsCount: number;
  pendingActionsCount: number;
  activeIpercCount: number;
  // Permissions
  canRegisterEvent: boolean;
  canManageIperc: boolean;
  canManagePpe: boolean;
  canManageWaste: boolean;
  // Modal open triggers
  onOpenCreateEvent: () => void;
  onOpenCreateIperc: () => void;
  onOpenDeliverPpe: () => void;
  onOpenCreatePpeDef: () => void;
  onOpenRecordWaste: () => void;
  onOpenCreateWasteType: () => void;
}

export const SigHeader: React.FC<SigHeaderProps> = ({
  activeTab,
  onSelectTab,
  onRefresh,
  refreshing,
  openEventsCount,
  pendingActionsCount,
  activeIpercCount,
  canRegisterEvent,
  canManageIperc,
  canManagePpe,
  canManageWaste,
  onOpenCreateEvent,
  onOpenCreateIperc,
  onOpenDeliverPpe,
  onOpenCreatePpeDef,
  onOpenRecordWaste,
  onOpenCreateWasteType,
}) => {
  return (
    <div className="meca-sig-header" data-testid="sig-header">
      <div className="meca-sig-header-top">
        <div className="meca-sig-title-group">
          <p className="meca-sig-eyebrow">
            <span className="meca-sig-eyebrow-dot" aria-hidden="true" />
            SISTEMA INTEGRADO DE GESTIÓN
          </p>
          <h1 className="meca-sig-title" data-testid="sig-header-title">
            Sistema Integrado de Gestión (SIG)
          </h1>
          <p className="meca-sig-subtitle">
            Seguridad, Salud en el Trabajo, Matriz IPERC, Control de EPPs y
            Gestión Integral de Residuos
          </p>
        </div>

        <div className="meca-sig-header-actions">
          <Button
            type="button"
            variant="secondary"
            onClick={onRefresh}
            disabled={refreshing}
            data-testid="sig-refresh-btn"
            title="Actualizar datos"
          >
            <RefreshCw
              size={14}
              className={refreshing ? 'meca-sig-spin' : undefined}
              aria-hidden="true"
            />
            <span>{refreshing ? 'Actualizando...' : 'Actualizar'}</span>
          </Button>

          {canRegisterEvent && (
            <Button
              type="button"
              variant="primary"
              onClick={onOpenCreateEvent}
              data-testid="btn-open-create-event"
            >
              <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
              <span>Registrar Evento</span>
            </Button>
          )}

          {canManageIperc && activeTab === 'iperc' && (
            <Button
              type="button"
              variant="primary"
              onClick={onOpenCreateIperc}
              data-testid="btn-open-create-iperc"
            >
              <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
              <span>Nueva Matriz IPERC</span>
            </Button>
          )}

          {canManagePpe && activeTab === 'ppe' && (
            <>
              <Button
                type="button"
                variant="secondary"
                onClick={onOpenCreatePpeDef}
                data-testid="btn-open-create-ppe-def"
              >
                <Plus size={14} strokeWidth={2.2} aria-hidden="true" />
                <span>Nuevo Tipo EPP</span>
              </Button>
              <Button
                type="button"
                variant="primary"
                onClick={onOpenDeliverPpe}
                data-testid="btn-open-deliver-ppe"
              >
                <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
                <span>Entregar EPP</span>
              </Button>
            </>
          )}

          {canManageWaste && activeTab === 'waste' && (
            <>
              <Button
                type="button"
                variant="secondary"
                onClick={onOpenCreateWasteType}
                data-testid="btn-open-create-waste-type"
              >
                <Plus size={14} strokeWidth={2.2} aria-hidden="true" />
                <span>Nuevo Tipo Residuo</span>
              </Button>
              <Button
                type="button"
                variant="primary"
                onClick={onOpenRecordWaste}
                data-testid="btn-open-record-waste"
              >
                <Plus size={14} strokeWidth={2.3} aria-hidden="true" />
                <span>Registrar Residuo</span>
              </Button>
            </>
          )}
        </div>
      </div>

      {/* Subnav Tabs (charcoal pill group, wraps cleanly without scrollbar) */}
      <nav
        className="meca-sig-nav"
        aria-label="Secciones del Sistema Integrado de Gestión"
        data-testid="sig-nav"
      >
        <button
          type="button"
          className={`meca-sig-nav-tab ${activeTab === 'events' ? 'active' : ''}`}
          onClick={() => onSelectTab('events')}
          data-testid="sig-tab-events"
        >
          <AlertTriangle size={15} aria-hidden="true" />
          <span>Seguridad (Eventos)</span>
          {openEventsCount > 0 && (
            <span
              className="meca-sig-nav-badge warning"
              data-testid="events-badge-count"
            >
              {openEventsCount}
            </span>
          )}
        </button>

        <button
          type="button"
          className={`meca-sig-nav-tab ${activeTab === 'actions' ? 'active' : ''}`}
          onClick={() => onSelectTab('actions')}
          data-testid="sig-tab-actions"
        >
          <CheckSquare size={15} aria-hidden="true" />
          <span>Acciones Correctivas</span>
          {pendingActionsCount > 0 && (
            <span
              className="meca-sig-nav-badge warning"
              data-testid="actions-badge-count"
            >
              {pendingActionsCount}
            </span>
          )}
        </button>

        <button
          type="button"
          className={`meca-sig-nav-tab ${activeTab === 'iperc' ? 'active' : ''}`}
          onClick={() => onSelectTab('iperc')}
          data-testid="sig-tab-iperc"
        >
          <FileSpreadsheet size={15} aria-hidden="true" />
          <span>Matriz IPERC</span>
          {activeIpercCount > 0 && (
            <span
              className="meca-sig-nav-badge"
              data-testid="iperc-badge-count"
            >
              {activeIpercCount}
            </span>
          )}
        </button>

        <button
          type="button"
          className={`meca-sig-nav-tab ${activeTab === 'ppe' ? 'active' : ''}`}
          onClick={() => onSelectTab('ppe')}
          data-testid="sig-tab-ppe"
        >
          <HardHat size={15} aria-hidden="true" />
          <span>Equipos de Protección (EPP)</span>
        </button>

        <button
          type="button"
          className={`meca-sig-nav-tab ${activeTab === 'waste' ? 'active' : ''}`}
          onClick={() => onSelectTab('waste')}
          data-testid="sig-tab-waste"
        >
          <Trash2 size={15} aria-hidden="true" />
          <span>Gestión de Residuos</span>
        </button>
      </nav>
    </div>
  );
};
