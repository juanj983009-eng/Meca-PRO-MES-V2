import React, { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, Layers } from 'lucide-react';
import type {
  HpResponse,
  OperationResponse,
  WorkOrderResponse,
} from '../../api/types';
import { productionApi } from '../../api/productionApi';
import { useAuth } from '../../context/useAuth';
import { StatusBadge } from '../common/StatusBadge';
import { LoadingState } from '../common/LoadingState';
import { ErrorState } from '../common/ErrorState';
import { Button } from '../common/Button';
import { HpCard } from './HpCard';
import { EditWorkOrderModal } from './EditWorkOrderModal';
import { ConfirmWorkOrderModal } from './ConfirmWorkOrderModal';
import { CancelReasonModal } from './CancelReasonModal';
import { CreateHpModal } from './CreateHpModal';
import { EditHpModal } from './EditHpModal';
import { ChangePriorityModal } from './ChangePriorityModal';
import { CreateOperationModal } from './CreateOperationModal';
import { EditOperationModal } from './EditOperationModal';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface WorkOrderDetailPageProps {
  workOrderId: string;
  onBack: () => void;
}

export const WorkOrderDetailPage: React.FC<WorkOrderDetailPageProps> = ({
  workOrderId,
  onBack,
}) => {
  const { hasPermission } = useAuth();

  const [workOrder, setWorkOrder] = useState<WorkOrderResponse | null>(null);
  const [hps, setHps] = useState<HpResponse[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  // Modals state
  const [isEditWoOpen, setIsEditWoOpen] = useState<boolean>(false);
  const [isConfirmWoOpen, setIsConfirmWoOpen] = useState<boolean>(false);
  const [isCancelWoOpen, setIsCancelWoOpen] = useState<boolean>(false);

  const [isCreateHpOpen, setIsCreateHpOpen] = useState<boolean>(false);
  const [editingHp, setEditingHp] = useState<HpResponse | null>(null);
  const [prioritizingHp, setPrioritizingHp] = useState<HpResponse | null>(null);
  const [cancellingHp, setCancellingHp] = useState<HpResponse | null>(null);

  const [addingOpToHp, setAddingOpToHp] = useState<{
    hp: HpResponse;
    currentOps: OperationResponse[];
  } | null>(null);
  const [editingOp, setEditingOp] = useState<OperationResponse | null>(null);
  const [cancellingOp, setCancellingOp] = useState<OperationResponse | null>(
    null,
  );

  // Permission checks
  const canEditWo = hasPermission('ORDEN_TRABAJO_EDITAR');
  const canConfirmWo = hasPermission('ORDEN_TRABAJO_CONFIRMAR');
  const canCancelWo = hasPermission('ORDEN_TRABAJO_CANCELAR');

  const canCreateHp = hasPermission('HP_CREAR');
  const canEditHp = hasPermission('HP_EDITAR');
  const canPrioritizeHp = hasPermission('HP_PRIORIZAR');
  const canCancelHp = hasPermission('HP_CANCELAR');

  const canCreateOp = hasPermission('OPERACION_CREAR');
  const canEditOp = hasPermission('OPERACION_EDITAR');
  const canCancelOp = hasPermission('OPERACION_CANCELAR');

  const fetchWorkOrderData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [woData, hpsData] = await Promise.all([
        productionApi.getWorkOrder(workOrderId),
        productionApi.getHpsByWorkOrder(workOrderId),
      ]);
      setWorkOrder(woData);
      // Sort HPs by sequenceInOrder ASC
      setHps(
        [...hpsData].sort((a, b) => a.sequenceInOrder - b.sequenceInOrder),
      );
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo cargar la información de la orden de trabajo.',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [workOrderId]);

  useEffect(() => {
    let isMounted = true;
    const init = async () => {
      try {
        const [woData, hpsData] = await Promise.all([
          productionApi.getWorkOrder(workOrderId),
          productionApi.getHpsByWorkOrder(workOrderId),
        ]);
        if (isMounted) {
          setWorkOrder(woData);
          setHps(
            [...hpsData].sort((a, b) => a.sequenceInOrder - b.sequenceInOrder),
          );
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(
            formatApiErrorMessage(
              err,
              'No se pudo cargar la información de la orden de trabajo.',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };
    void init();
    return () => {
      isMounted = false;
    };
  }, [workOrderId]);

  if (loading) {
    return (
      <LoadingState message="Cargando detalle de la orden de trabajo..." />
    );
  }

  if (error || !workOrder) {
    return (
      <ErrorState
        title="Error al consultar orden de trabajo"
        message={error || 'La orden no existe o no se encuentra accesible.'}
        onRetry={() => void fetchWorkOrderData()}
      />
    );
  }

  const isDraft = workOrder.status === 'DRAFT';
  const isCancelled = workOrder.status === 'CANCELLED';

  // Balance calculation
  const totalPlannedQty = hps
    .filter((h) => h.status !== 'CANCELLED')
    .reduce((sum, h) => sum + Number(h.plannedQty), 0);
  const remainingQty = Math.max(
    0,
    Number(workOrder.requestedQty) - totalPlannedQty,
  );
  const activeHpsCount = hps.filter((h) => h.status !== 'CANCELLED').length;
  const requestedQtyNum = Number(workOrder.requestedQty) || 0;
  const percentageAllocated =
    requestedQtyNum > 0
      ? Math.min(100, (totalPlannedQty / requestedQtyNum) * 100)
      : 0;
  const isAllocationComplete =
    requestedQtyNum > 0 && remainingQty === 0 && totalPlannedQty > 0;

  return (
    <div data-testid="work-order-detail-page" className="meca-production-page">
      {/* Navigation breadcrumb / back button */}
      <div>
        <button
          type="button"
          onClick={onBack}
          data-testid="back-to-orders-btn"
          className="meca-back-link"
        >
          <ArrowLeft size={15} aria-hidden="true" />
          <span>Volver a Órdenes de Trabajo</span>
        </button>
      </div>

      {/* Main Order Header Card */}
      <div data-testid="wo-header-card" className="meca-wo-detail-card">
        <div className="meca-wo-detail-header">
          <div className="meca-wo-detail-title-group">
            <div className="meca-wo-detail-title-row">
              <h1 data-testid="wo-detail-code" className="meca-wo-detail-code">
                {workOrder.code}
              </h1>
              <span data-testid="wo-detail-status">
                <StatusBadge status={workOrder.status} />
              </span>
              <span
                data-testid="wo-detail-origin"
                className="meca-wo-origin-badge"
              >
                {workOrder.origin === 'CUSTOMER'
                  ? 'Pedido de cliente'
                  : 'Interna'}
              </span>
            </div>
            <p data-testid="wo-detail-desc" className="meca-wo-detail-desc">
              {workOrder.description}
            </p>
          </div>

          {/* Action buttons on OT */}
          <div className="meca-wo-detail-actions">
            {isDraft && canCreateHp && (
              <Button
                type="button"
                variant="primary"
                onClick={() => setIsCreateHpOpen(true)}
                data-testid="btn-add-hp"
              >
                + Añadir HP
              </Button>
            )}

            {isDraft && canEditWo && (
              <Button
                type="button"
                variant="secondary"
                onClick={() => setIsEditWoOpen(true)}
                data-testid="btn-edit-wo"
              >
                Editar OT
              </Button>
            )}

            {isDraft && canConfirmWo && (
              <Button
                type="button"
                variant="primary"
                onClick={() => setIsConfirmWoOpen(true)}
                data-testid="btn-confirm-wo"
              >
                Confirmar OT
              </Button>
            )}

            {!isCancelled && canCancelWo && (
              <Button
                type="button"
                variant="danger"
                onClick={() => setIsCancelWoOpen(true)}
                data-testid="btn-cancel-wo"
              >
                Cancelar OT
              </Button>
            )}
          </div>
        </div>

        {/* Metadata Details Grid */}
        <div className="meca-wo-detail-grid">
          <div className="meca-wo-data-col">
            <span className="meca-wo-data-label">Planta fabril</span>
            <strong
              data-testid="wo-detail-plant"
              className="meca-wo-data-value--sans"
            >
              {workOrder.plant.code} — {workOrder.plant.name}
            </strong>
          </div>

          <div className="meca-wo-data-col">
            <span className="meca-wo-data-label">Cliente</span>
            <strong
              data-testid="wo-detail-customer"
              className="meca-wo-data-value--sans"
            >
              {workOrder.customer
                ? `${workOrder.customer.code} — ${workOrder.customer.name}`
                : 'Sin cliente (Orden Interna)'}
            </strong>
          </div>

          <div className="meca-wo-data-col">
            <span className="meca-wo-data-label">
              Ref. cliente (OC / Pedido)
            </span>
            <span data-testid="wo-detail-ref" className="meca-wo-data-value">
              {workOrder.customerReference || '—'}
            </span>
          </div>

          <div className="meca-wo-data-col">
            <span className="meca-wo-data-label">
              Fecha requerida de entrega
            </span>
            <span data-testid="wo-detail-date" className="meca-wo-data-value">
              {workOrder.requiredDate || 'No especificada'}
            </span>
          </div>
        </div>

        {/* Cancelled Banner if applicable */}
        {isCancelled && (
          <div
            data-testid="wo-cancelled-banner"
            className="meca-wo-cancelled-banner"
          >
            <strong>Orden cancelada:</strong>{' '}
            {workOrder.cancellationReason || 'Sin motivo registrado.'}
          </div>
        )}
      </div>

      {/* Industrial Balance & Quantity Summary */}
      <div data-testid="wo-balance-section" className="meca-balance-section">
        <div className="meca-balance-head">
          <h3 className="meca-balance-title">
            Balance de cantidades y lotes (HPs)
          </h3>
          <span
            className={`meca-balance-status-pill ${
              isAllocationComplete ? 'meca-balance-status-pill--complete' : ''
            }`.trim()}
          >
            {Math.round(percentageAllocated)}% asignado ·{' '}
            {isAllocationComplete
              ? 'Asignación completa'
              : 'Saldo pendiente por asignar'}
          </span>
        </div>

        <div className="meca-balance-grid">
          <div className="meca-balance-card">
            <span className="meca-balance-card-label">Cantidad solicitada</span>
            <span
              data-testid="qty-requested"
              className="meca-balance-card-value"
            >
              {workOrder.requestedQty} {workOrder.unitOfMeasure}
            </span>
          </div>

          <div className="meca-balance-card">
            <span className="meca-balance-card-label">Asignado en HPs</span>
            <span
              data-testid="qty-allocated"
              className="meca-balance-card-value meca-balance-card-value--allocated"
            >
              {totalPlannedQty} {workOrder.unitOfMeasure}
            </span>
          </div>

          <div className="meca-balance-card">
            <span className="meca-balance-card-label">Saldo disponible</span>
            <span
              data-testid="qty-remaining"
              className="meca-balance-card-value meca-balance-card-value--remaining"
            >
              {remainingQty} {workOrder.unitOfMeasure}
            </span>
          </div>

          <div className="meca-balance-card">
            <span className="meca-balance-card-label">Total HPs activas</span>
            <span data-testid="hps-count" className="meca-balance-card-value">
              {activeHpsCount}
            </span>
          </div>
        </div>

        {/* Progress Bar of allocation (totalPlannedQty / requestedQty) */}
        <div
          className="meca-progress-track"
          role="progressbar"
          aria-label="Porcentaje de cantidad solicitada asignada en HPs"
          aria-valuenow={Math.round(percentageAllocated)}
          aria-valuemin={0}
          aria-valuemax={100}
        >
          <div
            data-testid="allocation-progress-bar"
            className={`meca-progress-fill ${isAllocationComplete ? 'meca-progress-fill--complete' : ''}`.trim()}
            style={{
              width: `${percentageAllocated}%`,
            }}
          />
        </div>
      </div>

      {/* HPs List Section */}
      <div data-testid="wo-hps-section" className="meca-hps-section">
        <div className="meca-hps-header">
          <h2 className="meca-hps-title">
            HPs — Unidades trazables y priorizables ({hps.length})
          </h2>
          {isDraft && canCreateHp && hps.length > 0 && (
            <Button
              type="button"
              variant="primary"
              size="sm"
              onClick={() => setIsCreateHpOpen(true)}
              data-testid="btn-add-hp-secondary"
            >
              + Añadir HP
            </Button>
          )}
        </div>

        {hps.length === 0 && (
          <div data-testid="hps-empty-state" className="meca-hps-empty">
            <Layers size={24} color="#4f6671" aria-hidden="true" />
            <h3>Esta orden todavía no tiene HPs.</h3>
            <p>
              {isDraft
                ? 'Comience dividiendo o asignando la cantidad solicitada en una o más HPs para construir su ruta técnica.'
                : 'No se registraron unidades trazables para esta orden.'}
            </p>
            {isDraft && canCreateHp && (
              <div style={{ marginTop: '6px' }}>
                <Button
                  type="button"
                  variant="primary"
                  onClick={() => setIsCreateHpOpen(true)}
                  data-testid="btn-add-first-hp"
                >
                  + Añadir primera HP
                </Button>
              </div>
            )}
          </div>
        )}

        {hps.map((hp) => (
          <HpCard
            key={hp.id}
            hp={hp}
            orderStatus={workOrder.status}
            canEditHp={canEditHp}
            canPrioritizeHp={canPrioritizeHp}
            canCancelHp={canCancelHp}
            canCreateOperation={canCreateOp}
            canEditOperation={canEditOp}
            canCancelOperation={canCancelOp}
            onEditHp={(target) => setEditingHp(target)}
            onChangePriority={(target) => setPrioritizingHp(target)}
            onCancelHp={(target) => setCancellingHp(target)}
            onAddOperation={(targetHp, currentOps) =>
              setAddingOpToHp({ hp: targetHp, currentOps })
            }
            onEditOperation={(targetOp) => setEditingOp(targetOp)}
            onCancelOperation={(targetOp) => setCancellingOp(targetOp)}
          />
        ))}
      </div>

      {/* Modals */}
      {isEditWoOpen && (
        <EditWorkOrderModal
          isOpen={isEditWoOpen}
          onClose={() => setIsEditWoOpen(false)}
          workOrder={workOrder}
          onSuccess={(updated) => setWorkOrder(updated)}
        />
      )}

      {isConfirmWoOpen && (
        <ConfirmWorkOrderModal
          isOpen={isConfirmWoOpen}
          onClose={() => setIsConfirmWoOpen(false)}
          workOrder={workOrder}
          onSuccess={(confirmed) => {
            setWorkOrder(confirmed);
            void fetchWorkOrderData();
          }}
        />
      )}

      {isCancelWoOpen && (
        <CancelReasonModal
          isOpen={isCancelWoOpen}
          onClose={() => setIsCancelWoOpen(false)}
          title={`Cancelar Orden de Trabajo — ${workOrder.code}`}
          itemCode={workOrder.code}
          testIdPrefix="cancel-wo"
          onConfirm={async (reason) => {
            const cancelled = await productionApi.cancelWorkOrder(
              workOrder.id,
              {
                reason,
              },
            );
            setWorkOrder(cancelled);
            void fetchWorkOrderData();
          }}
        />
      )}

      {isCreateHpOpen && (
        <CreateHpModal
          isOpen={isCreateHpOpen}
          onClose={() => setIsCreateHpOpen(false)}
          workOrder={workOrder}
          existingHps={hps}
          onSuccess={(newHp) => {
            setHps((prev) =>
              [...prev, newHp].sort(
                (a, b) => a.sequenceInOrder - b.sequenceInOrder,
              ),
            );
          }}
        />
      )}

      {editingHp && (
        <EditHpModal
          isOpen={Boolean(editingHp)}
          onClose={() => setEditingHp(null)}
          hp={editingHp}
          onSuccess={(updatedHp) => {
            setHps((prev) =>
              prev.map((h) => (h.id === updatedHp.id ? updatedHp : h)),
            );
          }}
        />
      )}

      {prioritizingHp && (
        <ChangePriorityModal
          isOpen={Boolean(prioritizingHp)}
          onClose={() => setPrioritizingHp(null)}
          hp={prioritizingHp}
          onSuccess={(updatedHp) => {
            setHps((prev) =>
              prev.map((h) => (h.id === updatedHp.id ? updatedHp : h)),
            );
          }}
        />
      )}

      {cancellingHp && (
        <CancelReasonModal
          isOpen={Boolean(cancellingHp)}
          onClose={() => setCancellingHp(null)}
          title={`Cancelar HP — ${cancellingHp.code}`}
          itemCode={cancellingHp.code}
          testIdPrefix="cancel-hp"
          onConfirm={async (reason) => {
            const cancelled = await productionApi.cancelHp(cancellingHp.id, {
              reason,
            });
            setHps((prev) =>
              prev.map((h) => (h.id === cancelled.id ? cancelled : h)),
            );
          }}
        />
      )}

      {addingOpToHp && (
        <CreateOperationModal
          isOpen={Boolean(addingOpToHp)}
          onClose={() => setAddingOpToHp(null)}
          hp={addingOpToHp.hp}
          existingOperations={addingOpToHp.currentOps}
          onSuccess={() => {
            void fetchWorkOrderData();
          }}
        />
      )}

      {editingOp && (
        <EditOperationModal
          isOpen={Boolean(editingOp)}
          onClose={() => setEditingOp(null)}
          operation={editingOp}
          onSuccess={() => {
            void fetchWorkOrderData();
          }}
        />
      )}

      {cancellingOp && (
        <CancelReasonModal
          isOpen={Boolean(cancellingOp)}
          onClose={() => setCancellingOp(null)}
          title={`Cancelar Operación — ${cancellingOp.code}`}
          itemCode={cancellingOp.code}
          testIdPrefix="cancel-op"
          onConfirm={async (reason) => {
            await productionApi.cancelOperation(cancellingOp.id, { reason });
            void fetchWorkOrderData();
          }}
        />
      )}
    </div>
  );
};
