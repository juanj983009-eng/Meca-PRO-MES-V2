import React, { useEffect, useState } from 'react';
import { Modal } from '../common/Modal';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type {
  CapabilitySummaryDto,
  OperationResponse,
  UpdateOperationRequest,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface EditOperationModalProps {
  isOpen: boolean;
  onClose: () => void;
  operation: OperationResponse;
  onSuccess: (updatedOp: OperationResponse) => void;
}

export const EditOperationModal: React.FC<EditOperationModalProps> = ({
  isOpen,
  onClose,
  operation,
  onSuccess,
}) => {
  const [description, setDescription] = useState<string>(
    operation.description || '',
  );
  const [estimatedDurationMinutes, setEstimatedDurationMinutes] =
    useState<string>(
      operation.estimatedDurationMinutes
        ? String(operation.estimatedDurationMinutes)
        : '',
    );

  // Dynamic capabilities state
  const [capabilitiesCatalog, setCapabilitiesCatalog] = useState<
    CapabilitySummaryDto[]
  >([]);
  const [loadingCapabilities, setLoadingCapabilities] =
    useState<boolean>(false);
  const [capabilitiesError, setCapabilitiesError] = useState<string | null>(
    null,
  );
  const [selectedCapabilityIds, setSelectedCapabilityIds] = useState<string[]>(
    operation.requiredCapabilities
      ? operation.requiredCapabilities.map((c) => c.id)
      : [],
  );

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  // Fetch capabilities dynamically on modal open
  useEffect(() => {
    if (!isOpen) return;
    let isMounted = true;
    const fetchCaps = async () => {
      setLoadingCapabilities(true);
      setCapabilitiesError(null);
      try {
        const data = await productionApi.getCapabilities();
        if (isMounted) {
          setCapabilitiesCatalog(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setCapabilitiesError(
            formatApiErrorMessage(
              err,
              'Error al cargar el catálogo de capacidades.',
            ),
          );
        }
      } finally {
        if (isMounted) setLoadingCapabilities(false);
      }
    };
    void fetchCaps();
    return () => {
      isMounted = false;
    };
  }, [isOpen]);

  const toggleCapability = (capId: string) => {
    setSelectedCapabilityIds((prev) =>
      prev.includes(capId)
        ? prev.filter((id) => id !== capId)
        : [...prev, capId],
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (!description.trim()) {
      setError('La descripción de la operación es obligatoria.');
      return;
    }

    const durationNum = estimatedDurationMinutes
      ? parseInt(estimatedDurationMinutes, 10)
      : undefined;
    if (durationNum !== undefined && (isNaN(durationNum) || durationNum <= 0)) {
      setError('La duración estimada debe ser un número entero positivo.');
      return;
    }

    const payload: UpdateOperationRequest = {
      description: description.trim(),
      estimatedDurationMinutes: durationNum,
      requiredCapabilityIds: selectedCapabilityIds,
    };

    setSubmitting(true);
    try {
      const updated = await productionApi.updateOperation(
        operation.id,
        payload,
      );
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo actualizar la operación en la ruta.',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Editar Operación — ${operation.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-edit-op"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="edit-operation-form"
            disabled={submitting}
            data-testid="submit-edit-op"
          >
            {submitting ? 'Guardando...' : 'Guardar Cambios'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="edit-op-error"
          style={{
            padding: '0.75rem',
            backgroundColor: '#fef2f2',
            border: '1px solid #f87171',
            borderRadius: '0.375rem',
            color: '#991b1b',
            fontSize: '0.875rem',
            marginBottom: '1rem',
          }}
        >
          {error}
        </div>
      )}

      <form
        id="edit-operation-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <p style={{ margin: 0, fontSize: '0.875rem', color: '#4b5563' }}>
          Secuencia: <strong>{operation.sequenceNo}</strong> | Tipo:{' '}
          <strong>{operation.operationType}</strong>
        </p>

        <div>
          <label
            htmlFor="edit-op-duration"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Duración Estimada (minutos)
          </label>
          <input
            id="edit-op-duration"
            type="number"
            min="1"
            value={estimatedDurationMinutes}
            onChange={(e) => setEstimatedDurationMinutes(e.target.value)}
            placeholder="ej. 45"
            data-testid="input-edit-op-duration"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>

        <div>
          <label
            htmlFor="edit-op-description"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Descripción / Instrucción
          </label>
          <textarea
            id="edit-op-description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            maxLength={255}
            data-testid="input-edit-op-desc"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>

        <div>
          <label
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.5rem',
            }}
          >
            Capacidades Requeridas (0..N)
          </label>
          {loadingCapabilities && (
            <p style={{ fontSize: '0.8125rem', color: '#6b7280', margin: 0 }}>
              Cargando catálogo dinámico de capacidades...
            </p>
          )}
          {capabilitiesError && (
            <p
              style={{
                fontSize: '0.8125rem',
                color: 'var(--color-danger)',
                margin: 0,
              }}
            >
              {capabilitiesError}
            </p>
          )}

          <div
            data-testid="edit-capabilities-selector"
            style={{
              display: 'flex',
              flexWrap: 'wrap',
              gap: '0.5rem',
              maxHeight: '180px',
              overflowY: 'auto',
              padding: '0.5rem',
              border: '1px solid var(--color-border-default)',
              borderRadius: 'var(--radius-input)',
              backgroundColor: 'var(--color-surface-muted)',
            }}
          >
            {capabilitiesCatalog.map((cap) => {
              const isSelected = selectedCapabilityIds.includes(cap.id);
              return (
                <button
                  type="button"
                  key={cap.id}
                  onClick={() => toggleCapability(cap.id)}
                  data-testid={`edit-cap-chip-${cap.code}`}
                  aria-pressed={isSelected}
                  style={{
                    minHeight: 'var(--control-height-base)',
                    padding: '0 0.75rem',
                    borderRadius: 'var(--radius-button)',
                    border: `1px solid ${isSelected ? 'var(--color-brand-cyprus)' : 'var(--color-border-default)'}`,
                    backgroundColor: isSelected
                      ? 'rgba(0, 71, 65, 0.08)'
                      : 'var(--color-surface-white)',
                    color: isSelected
                      ? 'var(--color-brand-cyprus)'
                      : 'var(--color-text-primary)',
                    fontSize: 'var(--font-size-label)',
                    fontWeight: isSelected ? 600 : 400,
                    cursor: 'pointer',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: '0.375rem',
                  }}
                >
                  <span>{isSelected ? '✓' : '+'}</span>
                  <span>
                    {cap.code} — {cap.name}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      </form>
    </Modal>
  );
};
