import React, { useEffect, useRef, useState } from 'react';
import type { DowntimeReason } from '../execution.types';
import { Button } from '../../../components/common/Button';
import { X, AlertTriangle, Check, ChevronDown } from 'lucide-react';

export interface StartDowntimeModalProps {
  isOpen: boolean;
  reasons: DowntimeReason[];
  loadingReasons?: boolean;
  reasonsError?: string | null;
  onClose: () => void;
  onConfirm: (reasonId: string, note?: string) => Promise<void> | void;
  isSubmitting: boolean;
  errorMessage: string | null;
}

export const StartDowntimeModal: React.FC<StartDowntimeModalProps> = ({
  isOpen,
  reasons,
  loadingReasons = false,
  reasonsError = null,
  onClose,
  onConfirm,
  isSubmitting,
  errorMessage,
}) => {
  const [prevIsOpen, setPrevIsOpen] = useState<boolean>(false);
  const [selectedReasonId, setSelectedReasonId] = useState<string>('');
  const [note, setNote] = useState<string>('');
  const comboboxRef = useRef<HTMLButtonElement>(null);
  const [isReasonListOpen, setIsReasonListOpen] = useState(false);
  const [activeReasonIndex, setActiveReasonIndex] = useState(0);
  const selectedReason = reasons.find(
    (reason) => reason.id === selectedReasonId,
  );

  // Reset internal form and manage autofocus when modal opens
  if (isOpen && !prevIsOpen) {
    setPrevIsOpen(true);
    setSelectedReasonId('');
    setNote('');
    setIsReasonListOpen(false);
    setActiveReasonIndex(0);
  } else if (!isOpen && prevIsOpen) {
    setPrevIsOpen(false);
  }

  useEffect(() => {
    if (isOpen) {
      const timer = setTimeout(() => {
        comboboxRef.current?.focus();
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

  if (!isOpen) {
    return null;
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (
      !selectedReasonId ||
      isSubmitting ||
      loadingReasons ||
      reasons.length === 0
    )
      return;
    const trimmedNote = note.trim();
    void onConfirm(selectedReasonId, trimmedNote ? trimmedNote : undefined);
  };

  const categories = Array.from(new Set(reasons.map((r) => r.category)));
  const isReasonSelectorDisabled =
    isSubmitting || loadingReasons || reasons.length === 0;
  const selectorLabel = loadingReasons
    ? 'Cargando motivos...'
    : reasons.length === 0
      ? '-- No hay motivos de parada disponibles --'
      : selectedReason
        ? `[${selectedReason.code}] ${selectedReason.name}`
        : '-- Selecciona un motivo de parada --';

  const selectReason = (reasonId: string) => {
    setSelectedReasonId(reasonId);
    setIsReasonListOpen(false);
    comboboxRef.current?.focus();
  };

  const handleReasonKeyDown = (
    event: React.KeyboardEvent<HTMLButtonElement>,
  ) => {
    if (isReasonSelectorDisabled) return;

    if (event.key === 'Escape' && isReasonListOpen) {
      event.preventDefault();
      event.stopPropagation();
      setIsReasonListOpen(false);
      return;
    }

    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      const direction = event.key === 'ArrowDown' ? 1 : -1;
      if (!isReasonListOpen) {
        setActiveReasonIndex(direction === 1 ? 0 : reasons.length - 1);
        setIsReasonListOpen(true);
        return;
      }
      setIsReasonListOpen(true);
      setActiveReasonIndex(
        (current) => (current + direction + reasons.length) % reasons.length,
      );
      return;
    }

    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      if (isReasonListOpen) {
        selectReason(reasons[activeReasonIndex].id);
      } else {
        setIsReasonListOpen(true);
      }
    }
  };

  return (
    <div
      data-testid="start-downtime-modal"
      role="dialog"
      aria-labelledby="start-downtime-title"
      aria-modal="true"
      className="meca-modal-overlay"
    >
      <div className="meca-modal-dialog">
        {/* Header with Close button */}
        <div className="meca-modal-header">
          <div>
            <h2
              id="start-downtime-title"
              className="meca-modal-title meca-downtime-modal-title"
            >
              <AlertTriangle
                size={20}
                className="meca-downtime-icon-warning"
                aria-hidden="true"
              />
              Registrar Parada de Producción
            </h2>
            <p className="meca-modal-subtitle">
              Indica el motivo de la detención de la operación en curso.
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

        {/* Modal Body / Form */}
        <form onSubmit={handleSubmit} className="meca-modal-body">
          {(errorMessage || reasonsError) && (
            <div
              data-testid="start-downtime-error-alert"
              role="alert"
              className="meca-modal-alert-error"
            >
              {errorMessage || reasonsError}
            </div>
          )}

          {/* Reason Selector */}
          <div className="meca-modal-input-group">
            <span id="downtime-reason-label" className="meca-modal-input-label">
              Motivo de Parada{' '}
              <span className="meca-required-indicator">*</span>
            </span>
            <div className="meca-downtime-combobox">
              <button
                ref={comboboxRef}
                id="downtime-reason-select"
                data-testid="downtime-reason-select"
                type="button"
                role="combobox"
                aria-labelledby="downtime-reason-label"
                aria-controls="downtime-reason-listbox"
                aria-expanded={isReasonListOpen}
                aria-activedescendant={
                  isReasonListOpen
                    ? `downtime-reason-option-${reasons[activeReasonIndex]?.id}`
                    : undefined
                }
                disabled={isReasonSelectorDisabled}
                className="meca-downtime-combobox-trigger"
                onClick={() => setIsReasonListOpen((isOpen) => !isOpen)}
                onKeyDown={handleReasonKeyDown}
              >
                <span className="meca-downtime-combobox-value">
                  {selectorLabel}
                </span>
                <ChevronDown size={18} aria-hidden="true" />
              </button>

              {isReasonListOpen && (
                <div
                  id="downtime-reason-listbox"
                  role="listbox"
                  aria-labelledby="downtime-reason-label"
                  className="meca-downtime-combobox-list"
                >
                  {categories.map((category) => (
                    <div
                      key={category}
                      role="group"
                      aria-label={category}
                      className="meca-downtime-combobox-group"
                    >
                      <div className="meca-downtime-combobox-category">
                        {category}
                      </div>
                      {reasons
                        .filter((reason) => reason.category === category)
                        .map((reason) => {
                          const reasonIndex = reasons.findIndex(
                            (item) => item.id === reason.id,
                          );
                          const isSelected = selectedReasonId === reason.id;
                          return (
                            <button
                              key={reason.id}
                              id={`downtime-reason-option-${reason.id}`}
                              type="button"
                              role="option"
                              tabIndex={-1}
                              aria-selected={isSelected}
                              className={`meca-downtime-combobox-option ${
                                activeReasonIndex === reasonIndex
                                  ? 'meca-downtime-combobox-option--active'
                                  : ''
                              }`}
                              onMouseMove={() =>
                                setActiveReasonIndex(reasonIndex)
                              }
                              onClick={() => selectReason(reason.id)}
                            >
                              <span className="meca-downtime-combobox-option-main">
                                <span className="meca-downtime-combobox-code">
                                  [{reason.code}]
                                </span>{' '}
                                {reason.name}
                              </span>
                              <span className="meca-downtime-combobox-option-meta">
                                <span>
                                  {reason.planned
                                    ? 'Planificada'
                                    : 'No planificada'}
                                </span>
                                {isSelected && (
                                  <Check size={16} aria-label="Seleccionado" />
                                )}
                              </span>
                            </button>
                          );
                        })}
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Optional Note with 500 Char Counter */}
          <div className="meca-modal-input-group">
            <div className="meca-modal-label-row">
              <label
                htmlFor="downtime-note-input"
                className="meca-modal-input-label"
              >
                Observaciones (Opcional)
              </label>
              <span
                data-testid="downtime-note-counter"
                className="meca-modal-char-counter"
                aria-live="polite"
              >
                {note.length} / 500
              </span>
            </div>
            <textarea
              id="downtime-note-input"
              data-testid="downtime-note-input"
              value={note}
              onChange={(e) => setNote(e.target.value.slice(0, 500))}
              placeholder="Detalles adicionales sobre la parada (máx. 500 caracteres)..."
              maxLength={500}
              rows={3}
              disabled={isSubmitting}
              className="meca-modal-textarea"
            />
          </div>

          {/* Action Buttons */}
          <div className="meca-modal-footer">
            <Button
              type="button"
              variant="secondary"
              dominant={true}
              onClick={onClose}
              disabled={isSubmitting}
              data-testid="cancel-downtime-button"
            >
              Cancelar
            </Button>
            <Button
              type="submit"
              variant="primary"
              dominant={true}
              disabled={
                !selectedReasonId ||
                isSubmitting ||
                loadingReasons ||
                reasons.length === 0
              }
              data-testid="confirm-downtime-button"
            >
              {isSubmitting ? 'Iniciando Parada...' : 'Iniciar Parada'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
};
