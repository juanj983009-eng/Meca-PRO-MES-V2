import React, { useEffect, useState, useCallback } from 'react';
import { ListOrdered, RefreshCw } from 'lucide-react';
import type {
  HpResponse,
  OperationResponse,
  WorkOrderStatus,
} from '../../api/types';
import { PriorityBadge } from '../common/PriorityBadge';
import { StatusBadge } from '../common/StatusBadge';
import { Button } from '../common/Button';
import { RouteTimeline } from './RouteTimeline';
import { productionApi } from '../../api/productionApi';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface HpCardProps {
  hp: HpResponse;
  orderStatus: WorkOrderStatus;
  canEditHp: boolean;
  canPrioritizeHp: boolean;
  canCancelHp: boolean;
  canCreateOperation: boolean;
  canEditOperation: boolean;
  canCancelOperation: boolean;
  onEditHp: (hp: HpResponse) => void;
  onChangePriority: (hp: HpResponse) => void;
  onCancelHp: (hp: HpResponse) => void;
  onAddOperation: (hp: HpResponse, currentOps: OperationResponse[]) => void;
  onEditOperation: (op: OperationResponse) => void;
  onCancelOperation: (op: OperationResponse) => void;
}

export const HpCard: React.FC<HpCardProps> = ({
  hp,
  orderStatus,
  canEditHp,
  canPrioritizeHp,
  canCancelHp,
  canCreateOperation,
  canEditOperation,
  canCancelOperation,
  onEditHp,
  onChangePriority,
  onCancelHp,
  onAddOperation,
  onEditOperation,
  onCancelOperation,
}) => {
  const [operations, setOperations] = useState<OperationResponse[]>([]);
  const [loadingOps, setLoadingOps] = useState<boolean>(false);
  const [opsError, setOpsError] = useState<string | null>(null);

  const isDraftOrder = orderStatus === 'DRAFT';
  const isHpCancelled = hp.status === 'CANCELLED';

  const fetchOperations = useCallback(async () => {
    setLoadingOps(true);
    setOpsError(null);
    try {
      const data = await productionApi.getOperationsByHp(hp.id);
      setOperations(data);
    } catch (err: unknown) {
      setOpsError(
        formatApiErrorMessage(
          err,
          'No se pudieron cargar las operaciones de la HP.',
        ),
      );
    } finally {
      setLoadingOps(false);
    }
  }, [hp.id]);

  useEffect(() => {
    let isMounted = true;
    const load = async () => {
      setLoadingOps(true);
      setOpsError(null);
      try {
        const data = await productionApi.getOperationsByHp(hp.id);
        if (isMounted) setOperations(data);
      } catch (err: unknown) {
        if (isMounted) {
          setOpsError(
            formatApiErrorMessage(
              err,
              'No se pudieron cargar las operaciones de la HP.',
            ),
          );
        }
      } finally {
        if (isMounted) setLoadingOps(false);
      }
    };
    void load();
    return () => {
      isMounted = false;
    };
  }, [hp.id]);

  return (
    <div data-testid={`hp-card-${hp.code}`} className="meca-hp-card">
      {/* HP Card Header */}
      <div className="meca-hp-header">
        <div className="meca-hp-ident">
          <span data-testid="hp-seq" className="meca-hp-seq">
            HP #{hp.sequenceInOrder}
          </span>
          <h3 data-testid="hp-code-title" className="meca-hp-code">
            {hp.code}
          </h3>
          <PriorityBadge priority={hp.priority} />
          <StatusBadge status={hp.status} />
        </div>

        {/* Action buttons for HP */}
        <div className="meca-hp-actions">
          {isDraftOrder && !isHpCancelled && canCreateOperation && (
            <Button
              type="button"
              variant="primary"
              size="sm"
              onClick={() => onAddOperation(hp, operations)}
              data-testid={`btn-add-op-${hp.code}`}
            >
              + Añadir Operación
            </Button>
          )}

          {/* Priority can be changed in DRAFT or CONFIRMED if HP is active */}
          {!isHpCancelled && canPrioritizeHp && (
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={() => onChangePriority(hp)}
              data-testid={`btn-prioritize-${hp.code}`}
            >
              Prioridad
            </Button>
          )}

          {isDraftOrder && !isHpCancelled && canEditHp && (
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={() => onEditHp(hp)}
              data-testid={`btn-edit-hp-${hp.code}`}
            >
              Editar HP
            </Button>
          )}

          {isDraftOrder && !isHpCancelled && canCancelHp && (
            <Button
              type="button"
              variant="danger"
              size="sm"
              onClick={() => onCancelHp(hp)}
              data-testid={`btn-cancel-hp-${hp.code}`}
            >
              Cancelar HP
            </Button>
          )}
        </div>
      </div>

      {/* HP Details and Quantity Info */}
      <div className="meca-hp-meta-grid">
        <div className="meca-wo-data-col">
          <span className="meca-wo-data-label">Cantidad planificada</span>
          <strong className="meca-wo-data-value">
            {hp.plannedQty} {hp.unitOfMeasure}
          </strong>
        </div>
        <div className="meca-wo-data-col">
          <span className="meca-wo-data-label">Operaciones en ruta</span>
          <strong className="meca-wo-data-value">{operations.length}</strong>
        </div>
        {hp.priorityReason && (
          <div className="meca-wo-data-col" style={{ gridColumn: 'span 2' }}>
            <span className="meca-wo-data-label">Motivo de prioridad</span>
            <span className="meca-wo-data-value--sans">
              &ldquo;{hp.priorityReason}&rdquo;
            </span>
          </div>
        )}
      </div>

      {hp.description && <p className="meca-hp-desc">{hp.description}</p>}

      {/* Operations Route Sub-section */}
      <div>
        <div className="meca-hp-route-header">
          <h4 className="meca-hp-route-title">
            <ListOrdered size={16} aria-hidden="true" />
            Ruta de fabricación (Operaciones)
          </h4>
          <button
            type="button"
            className="meca-hp-reload-btn"
            onClick={() => void fetchOperations()}
          >
            <RefreshCw size={13} aria-hidden="true" />
            <span>Recargar ruta</span>
          </button>
        </div>

        {loadingOps && (
          <p className="meca-hp-desc" style={{ margin: '6px 0' }}>
            Cargando etapas de proceso...
          </p>
        )}

        {opsError && (
          <p
            style={{
              fontSize: '0.8125rem',
              color: 'var(--color-danger)',
              margin: '0.5rem 0',
            }}
          >
            {opsError}
          </p>
        )}

        {!loadingOps && !opsError && (
          <RouteTimeline
            operations={operations}
            isDraftOrder={isDraftOrder}
            canEditOperation={canEditOperation}
            canCancelOperation={canCancelOperation}
            onEditOperation={onEditOperation}
            onCancelOperation={onCancelOperation}
          />
        )}
      </div>
    </div>
  );
};
