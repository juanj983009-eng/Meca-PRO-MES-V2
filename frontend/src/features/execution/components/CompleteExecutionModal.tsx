import React, { useEffect, useRef, useState } from 'react';
import type { EnrichedActiveExecution } from '../execution.types';
import { Button } from '../../../components/common/Button';
import { X } from 'lucide-react';

export interface CompleteExecutionModalProps {
  isOpen: boolean;
  execution: EnrichedActiveExecution | null;
  onClose: () => void;
  onConfirm: (processedQty: number) => Promise<void>;
  isSubmitting: boolean;
  errorMessage: string | null;
}

export const CompleteExecutionModal: React.FC<CompleteExecutionModalProps> = ({
  isOpen,
  execution,
  onClose,
  onConfirm,
  isSubmitting,
  errorMessage,
}) => {
  const [prevExecutionId, setPrevExecutionId] = useState<string | null>(null);
  const [processedQty, setProcessedQty] = useState<string>('');
  const [localValidation, setLocalValidation] = useState<string | null>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  // Sync state when modal opens or execution changes
  if (isOpen && execution && execution.executionId !== prevExecutionId) {
    setPrevExecutionId(execution.executionId);
    setProcessedQty(
      execution.plannedQty !== undefined && execution.plannedQty !== null
        ? String(execution.plannedQty)
        : '',
    );
    setLocalValidation(null);
  } else if (!isOpen && prevExecutionId !== null) {
    setPrevExecutionId(null);
  }

  useEffect(() => {
    if (isOpen) {
      const timer = setTimeout(() => {
        inputRef.current?.focus();
        inputRef.current?.select();
      }, 50);
      return () => clearTimeout(timer);
    }
  }, [isOpen]);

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

  if (!isOpen || !execution) {
    return null;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalValidation(null);

    const qty = parseFloat(processedQty);
    if (isNaN(qty) || qty <= 0) {
      setLocalValidation('Ingrese una cantidad procesada válida mayor a cero.');
      return;
    }

    await onConfirm(qty);
  };

  return (
    <div
      data-testid="complete-execution-modal"
      role="dialog"
      aria-labelledby="complete-modal-title"
      aria-modal="true"
      className="meca-modal-overlay"
    >
      <div className="meca-modal-dialog">
        {/* Header with Close X */}
        <div className="meca-modal-header">
          <div>
            <h2 id="complete-modal-title" className="meca-modal-title">
              Finalizar Operación
            </h2>
            <p className="meca-modal-subtitle">
              Confirme el registro de la cantidad procesada para cerrar la
              ejecución.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isSubmitting}
            className="meca-modal-close"
            aria-label="Cerrar modal"
          >
            <X size={16} strokeWidth={1.75} aria-hidden="true" />
          </button>
        </div>

        {/* Operational Context Summary */}
        <div className="meca-modal-body">
          <div className="meca-modal-summary-rows">
            <div className="meca-modal-summary-row">
              <div className="meca-modal-summary-col">
                <span className="meca-queue-label">ORDEN DE TRABAJO</span>
                <div
                  data-testid="complete-modal-wo"
                  className="meca-modal-summary-val"
                >
                  {execution.workOrderCode}
                </div>
              </div>
              <div className="meca-modal-summary-col">
                <span className="meca-queue-label">LOTE (HP)</span>
                <div
                  data-testid="complete-modal-hp"
                  className="meca-modal-summary-val"
                >
                  {execution.hpCode}
                </div>
              </div>
            </div>

            <div className="meca-modal-summary-row">
              <div className="meca-modal-summary-col">
                <span className="meca-queue-label">OPERACIÓN</span>
                <div
                  data-testid="complete-modal-op"
                  className="meca-modal-summary-val"
                >
                  {execution.operationCode}
                </div>
              </div>
              <div className="meca-modal-summary-col">
                <span className="meca-queue-label">PLANIFICADA</span>
                <div
                  data-testid="complete-modal-planned"
                  className="meca-modal-summary-val"
                >
                  {execution.plannedQty} {execution.unitOfMeasure || ''}
                </div>
              </div>
            </div>
          </div>

          {/* Form */}
          <form onSubmit={handleSubmit}>
            {/* Error Alert */}
            {(errorMessage || localValidation) && (
              <div
                data-testid="complete-error-alert"
                role="alert"
                className="meca-modal-alert-error"
              >
                {errorMessage || localValidation}
              </div>
            )}

            <div className="meca-modal-input-group">
              <label
                htmlFor="processed-qty-input"
                className="meca-modal-input-label"
              >
                Cantidad Procesada{' '}
                {execution.unitOfMeasure ? `(${execution.unitOfMeasure})` : ''}
              </label>
              <input
                id="processed-qty-input"
                ref={inputRef}
                data-testid="processed-qty-input"
                type="number"
                inputMode="decimal"
                step="0.001"
                min="0.001"
                value={processedQty}
                onChange={(e) => setProcessedQty(e.target.value)}
                disabled={isSubmitting}
                required
                className="meca-modal-input"
              />
              <p className="meca-modal-helper-text">
                En esta fase, la cantidad procesada debe coincidir con la
                cantidad planificada del lote.
              </p>
            </div>

            {/* Action Buttons */}
            <div className="meca-modal-footer">
              <Button
                type="button"
                variant="secondary"
                dominant={true}
                onClick={onClose}
                disabled={isSubmitting}
                data-testid="cancel-complete-button"
              >
                Cancelar
              </Button>
              <Button
                type="submit"
                variant="success"
                dominant={true}
                disabled={isSubmitting || !processedQty}
                data-testid="confirm-complete-button"
              >
                {isSubmitting ? 'Finalizando...' : 'Confirmar Finalización'}
              </Button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
