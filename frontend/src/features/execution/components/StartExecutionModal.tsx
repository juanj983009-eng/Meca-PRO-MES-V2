import React, { useEffect } from 'react';
import { Play, X } from 'lucide-react';
import type { ExecutionQueueItemResponse } from '../execution.types';
import { Button } from '../../../components/common/Button';

export interface StartExecutionModalProps {
  isOpen: boolean;
  item: ExecutionQueueItemResponse | null;
  onClose: () => void;
  onConfirm: () => Promise<void>;
  isSubmitting: boolean;
  errorMessage: string | null;
}

export const StartExecutionModal: React.FC<StartExecutionModalProps> = ({
  isOpen,
  item,
  onClose,
  onConfirm,
  isSubmitting,
  errorMessage,
}) => {
  // Escape key handler
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen && !isSubmitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isSubmitting, onClose]);

  if (!isOpen || !item) {
    return null;
  }

  const shiftLabel = item.shiftName
    ? item.shiftCode
      ? `${item.shiftName} (${item.shiftCode})`
      : item.shiftName
    : item.shiftCode || null;

  return (
    <div
      data-testid="start-execution-modal"
      role="dialog"
      aria-labelledby="start-modal-title"
      aria-modal="true"
      className="meca-modal-overlay meca-start-modal-overlay"
      onClick={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) {
          onClose();
        }
      }}
    >
      <div className="meca-modal-dialog meca-start-modal-dialog">
        {/* Header */}
        <div className="meca-start-modal-header">
          <div className="meca-start-modal-title-wrap">
            <span className="meca-start-modal-eyebrow">
              Confirmación de inicio
            </span>
            <h2 id="start-modal-title" className="meca-start-modal-title">
              Iniciar Operación
            </h2>
            <p className="meca-start-modal-subtitle">
              Confirme que va a comenzar el trabajo en el puesto seleccionado.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isSubmitting}
            className="meca-start-modal-close"
            aria-label="Cerrar modal"
          >
            <X size={18} strokeWidth={2} aria-hidden="true" />
          </button>
        </div>

        {/* Body */}
        <div className="meca-start-modal-body">
          {errorMessage && (
            <div
              data-testid="start-error-alert"
              role="alert"
              className="meca-start-modal-error"
            >
              {errorMessage}
            </div>
          )}

          {/* Primary Operation Hero */}
          <div className="meca-start-hero">
            <div className="meca-start-hero-main">
              <span className="meca-start-label">Operación</span>
              <div data-testid="start-modal-op" className="meca-start-hero-op">
                <span className="meca-start-op-code">{item.operationCode}</span>
                {item.operationType && (
                  <span className="meca-start-op-type">
                    {item.operationType}
                  </span>
                )}
              </div>
            </div>

            {item.plannedQty !== null && item.plannedQty !== undefined && (
              <div className="meca-start-hero-qty">
                <span className="meca-start-label">Cantidad planificada</span>
                <span
                  data-testid="start-modal-planned"
                  className="meca-start-qty-val"
                >
                  {item.plannedQty} {item.unitOfMeasure}
                </span>
              </div>
            )}
          </div>

          {/* Operational Context Grid */}
          <div className="meca-start-details">
            {item.workOrderCode && (
              <div className="meca-start-detail-item">
                <span className="meca-start-label">Orden de trabajo</span>
                <span data-testid="start-modal-wo" className="meca-start-value">
                  {item.workOrderCode}
                </span>
              </div>
            )}

            {item.hpCode && (
              <div className="meca-start-detail-item">
                <span className="meca-start-label">Lote HP</span>
                <span data-testid="start-modal-hp" className="meca-start-value">
                  {item.hpCode}
                </span>
              </div>
            )}

            {item.workstationCode && (
              <div className="meca-start-detail-item">
                <span className="meca-start-label">Puesto de trabajo</span>
                <span data-testid="start-modal-ws" className="meca-start-value">
                  {item.workstationCode}
                </span>
              </div>
            )}

            {shiftLabel && (
              <div className="meca-start-detail-item">
                <span className="meca-start-label">Turno</span>
                <span
                  data-testid="start-modal-shift"
                  className="meca-start-value"
                >
                  {shiftLabel}
                </span>
              </div>
            )}
          </div>

          {/* Actions Footer */}
          <div className="meca-start-modal-footer">
            <Button
              type="button"
              variant="secondary"
              dominant={true}
              onClick={onClose}
              disabled={isSubmitting}
              data-testid="cancel-start-button"
              className="meca-start-btn-cancel"
            >
              Cancelar
            </Button>
            <Button
              type="button"
              variant="primary"
              dominant={true}
              onClick={onConfirm}
              disabled={isSubmitting}
              data-testid="confirm-start-button"
              className="meca-start-btn-confirm"
              icon={<Play size={15} strokeWidth={2.2} aria-hidden="true" />}
            >
              {isSubmitting ? 'Iniciando...' : 'Iniciar Trabajo'}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
};
