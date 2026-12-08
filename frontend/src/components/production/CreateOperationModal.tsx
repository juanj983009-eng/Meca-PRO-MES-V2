import React, { useEffect, useState } from 'react';
import { Modal } from '../common/Modal';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type {
  CapabilitySummaryDto,
  CreateOperationRequest,
  HpResponse,
  OperationResponse,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface CreateOperationModalProps {
  isOpen: boolean;
  onClose: () => void;
  hp: HpResponse;
  existingOperations: OperationResponse[];
  onSuccess: (createdOp: OperationResponse) => void;
}

export const CreateOperationModal: React.FC<CreateOperationModalProps> = ({
  isOpen,
  onClose,
  hp,
  existingOperations,
  onSuccess,
}) => {
  // Compute next sequence: 10, 20, 30...
  const maxSeq = existingOperations.reduce(
    (max, op) => (op.sequenceNo > max ? op.sequenceNo : max),
    0,
  );
  const nextSeq = maxSeq > 0 ? maxSeq + 10 : 10;

  const [sequenceNo, setSequenceNo] = useState<number>(nextSeq);
  const [code, setCode] = useState<string>(`OP-${nextSeq}`);
  const [operationType, setOperationType] = useState<string>('MECANIZADO');
  const [description, setDescription] = useState<string>('');
  const [estimatedDurationMinutes, setEstimatedDurationMinutes] =
    useState<string>('60');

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
    [],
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

    const dur = parseInt(estimatedDurationMinutes, 10);
    if (isNaN(dur) || dur <= 0) {
      setError('La duración estimada debe ser un entero positivo en minutos.');
      return;
    }

    if (!code.trim()) {
      setError('El código de la operación es obligatorio.');
      return;
    }

    if (!description.trim()) {
      setError('La descripción de la operación es obligatoria.');
      return;
    }

    const payload: CreateOperationRequest = {
      code: code.trim(),
      sequenceNo: Number(sequenceNo),
      operationType: operationType.trim(),
      description: description.trim(),
      estimatedDurationMinutes: dur,
      requiredCapabilityIds: selectedCapabilityIds,
    };

    setSubmitting(true);
    try {
      const created = await productionApi.addOperation(hp.id, payload);
      onSuccess(created);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo añadir la operación a la Hoja de Proceso.',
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
      title={`Añadir Operación — ${hp.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-create-op"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="create-operation-form"
            disabled={submitting}
            data-testid="submit-create-op"
          >
            {submitting ? 'Añadiendo...' : 'Añadir Operación'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="create-op-error"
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
        id="create-operation-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <div>
          <label
            htmlFor="op-sequence"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Número de Secuencia *
          </label>
          <input
            id="op-sequence"
            type="number"
            value={sequenceNo}
            onChange={(e) => setSequenceNo(Number(e.target.value))}
            min={1}
            required
            data-testid="input-op-sequence"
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
            htmlFor="op-code"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Código de Operación *
          </label>
          <input
            id="op-code"
            type="text"
            value={code}
            onChange={(e) => setCode(e.target.value.toUpperCase())}
            placeholder="ej. OP-10"
            required
            maxLength={32}
            data-testid="input-op-code"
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
            htmlFor="op-type"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Tipo de Operación *
          </label>
          <input
            id="op-type"
            type="text"
            value={operationType}
            onChange={(e) => setOperationType(e.target.value)}
            placeholder="ej. TORNEADO, FRESADO, TRATAMIENTO"
            required
            maxLength={64}
            data-testid="input-op-type"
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
            htmlFor="op-duration"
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
            id="op-duration"
            type="number"
            value={estimatedDurationMinutes}
            onChange={(e) => setEstimatedDurationMinutes(e.target.value)}
            min={1}
            placeholder="ej. 60"
            data-testid="input-op-duration"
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
            htmlFor="op-desc"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Descripción *
          </label>
          <textarea
            id="op-desc"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Detalles operacionales del paso de manufactura..."
            required
            rows={3}
            data-testid="input-op-description"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
              resize: 'vertical',
            }}
          />
        </div>

        {/* Dynamic Capabilities selector */}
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
          {!loadingCapabilities && capabilitiesCatalog.length === 0 && (
            <p style={{ fontSize: '0.8125rem', color: '#6b7280', margin: 0 }}>
              No hay capacidades registradas en el sistema.
            </p>
          )}

          <div
            data-testid="capabilities-selector"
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
                  data-testid={`cap-chip-${cap.code}`}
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
