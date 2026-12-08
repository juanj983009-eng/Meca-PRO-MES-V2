import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { MecaSelect } from '../common/MecaSelect';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type {
  CreateHpRequest,
  HpPriority,
  HpResponse,
  WorkOrderResponse,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface CreateHpModalProps {
  isOpen: boolean;
  onClose: () => void;
  workOrder: WorkOrderResponse;
  existingHps: HpResponse[];
  onSuccess: (createdHp: HpResponse) => void;
}

export const CreateHpModal: React.FC<CreateHpModalProps> = ({
  isOpen,
  onClose,
  workOrder,
  existingHps,
  onSuccess,
}) => {
  // Compute next sequence
  const maxSeq = existingHps.reduce(
    (max, h) => (h.sequenceInOrder > max ? h.sequenceInOrder : max),
    0,
  );
  const nextSeq = maxSeq + 1;

  // Compute quantity balance
  const totalAllocated = existingHps
    .filter((h) => h.status !== 'CANCELLED')
    .reduce((sum, h) => sum + Number(h.plannedQty), 0);
  const availableQty = Math.max(
    0,
    Number(workOrder.requestedQty) - totalAllocated,
  );

  const [code, setCode] = useState<string>(
    `HP-${String(nextSeq).padStart(3, '0')}`,
  );
  const [sequenceInOrder, setSequenceInOrder] = useState<number>(nextSeq);
  const [plannedQty, setPlannedQty] = useState<string>(
    availableQty > 0 ? String(availableQty) : '1',
  );
  const [unitOfMeasure, setUnitOfMeasure] = useState<string>(
    workOrder.unitOfMeasure,
  );
  const [priority, setPriority] = useState<HpPriority>('NORMAL');
  const [description, setDescription] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const parsedQty = parseFloat(plannedQty);
  const isExceeded = !isNaN(parsedQty) && parsedQty > availableQty;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (isNaN(parsedQty) || parsedQty <= 0) {
      setError('La cantidad planificada debe ser mayor que cero.');
      return;
    }

    if (!code.trim()) {
      setError('El código de la HP es obligatorio.');
      return;
    }

    const payload: CreateHpRequest = {
      code: code.trim(),
      sequenceInOrder: Number(sequenceInOrder),
      plannedQty: parsedQty,
      unitOfMeasure: unitOfMeasure.trim().toUpperCase(),
      priority,
      description: description.trim() || undefined,
    };

    setSubmitting(true);
    try {
      const created = await productionApi.createHp(workOrder.id, payload);
      onSuccess(created);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo crear la HP en la orden de trabajo.',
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
      title={`Añadir HP — ${workOrder.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-create-hp"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="create-hp-form"
            disabled={submitting}
            data-testid="submit-create-hp"
          >
            {submitting ? 'Añadiendo...' : 'Añadir HP'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="create-hp-error"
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

      {/* Balance helper panel */}
      <div
        data-testid="hp-balance-helper"
        style={{
          padding: '0.75rem 1rem',
          backgroundColor: '#f8fafc',
          border: '1px solid #e2e8f0',
          borderRadius: '0.375rem',
          marginBottom: '1rem',
          display: 'flex',
          justifyContent: 'space-between',
          fontSize: '0.8125rem',
          color: '#334155',
        }}
      >
        <div>
          <span style={{ color: '#64748b' }}>Solicitado:</span>{' '}
          <strong>
            {workOrder.requestedQty} {workOrder.unitOfMeasure}
          </strong>
        </div>
        <div>
          <span style={{ color: '#64748b' }}>Asignado:</span>{' '}
          <strong>
            {totalAllocated} {workOrder.unitOfMeasure}
          </strong>
        </div>
        <div>
          <span style={{ color: '#64748b' }}>Disponible:</span>{' '}
          <strong
            style={{
              color:
                availableQty > 0
                  ? 'var(--color-brand-cyprus)'
                  : 'var(--color-danger)',
            }}
          >
            {availableQty} {workOrder.unitOfMeasure}
          </strong>
        </div>
      </div>

      {isExceeded && (
        <div
          role="alert"
          data-testid="quantity-exceeded-warning"
          style={{
            padding: '0.625rem 0.875rem',
            backgroundColor: 'rgba(215, 139, 33, 0.08)',
            border: '1px solid var(--color-warning)',
            borderRadius: '0.375rem',
            color: 'var(--color-text-primary)',
            fontSize: '0.8125rem',
            marginBottom: '1rem',
          }}
        >
          Atención: La cantidad ingresada ({parsedQty} {unitOfMeasure}) excede
          el saldo disponible de la orden ({availableQty}{' '}
          {workOrder.unitOfMeasure}). El servidor rechazará la asignación si
          sobrepasa el total.
        </div>
      )}

      <form
        id="create-hp-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: '1rem',
          }}
        >
          <div>
            <label
              htmlFor="hp-code"
              style={{
                display: 'block',
                fontSize: '0.875rem',
                fontWeight: 500,
                marginBottom: '0.25rem',
              }}
            >
              Código HP *
            </label>
            <input
              id="hp-code"
              type="text"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="ej. HP-001"
              required
              maxLength={32}
              data-testid="input-hp-code"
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
              htmlFor="hp-sequence"
              style={{
                display: 'block',
                fontSize: '0.875rem',
                fontWeight: 500,
                marginBottom: '0.25rem',
              }}
            >
              Secuencia en Orden *
            </label>
            <input
              id="hp-sequence"
              type="number"
              min="1"
              value={sequenceInOrder}
              onChange={(e) =>
                setSequenceInOrder(parseInt(e.target.value, 10) || 1)
              }
              required
              data-testid="input-hp-sequence"
              style={{
                width: '100%',
                padding: '0.5rem',
                border: '1px solid #d1d5db',
                borderRadius: '0.375rem',
                fontSize: '0.875rem',
              }}
            />
          </div>
        </div>

        <div
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: '1rem',
          }}
        >
          <div>
            <label
              htmlFor="hp-planned-qty"
              style={{
                display: 'block',
                fontSize: '0.875rem',
                fontWeight: 500,
                marginBottom: '0.25rem',
              }}
            >
              Cantidad Planificada *
            </label>
            <input
              id="hp-planned-qty"
              type="number"
              step="any"
              min="0.01"
              value={plannedQty}
              onChange={(e) => setPlannedQty(e.target.value)}
              required
              data-testid="input-hp-planned-qty"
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
              htmlFor="hp-uom"
              style={{
                display: 'block',
                fontSize: '0.875rem',
                fontWeight: 500,
                marginBottom: '0.25rem',
              }}
            >
              Unidad de Medida (UoM) *
            </label>
            <input
              id="hp-uom"
              type="text"
              value={unitOfMeasure}
              onChange={(e) => setUnitOfMeasure(e.target.value.toUpperCase())}
              required
              maxLength={16}
              data-testid="input-hp-uom"
              style={{
                width: '100%',
                padding: '0.5rem',
                border: '1px solid #d1d5db',
                borderRadius: '0.375rem',
                fontSize: '0.875rem',
              }}
            />
          </div>
        </div>

        <div>
          <label
            htmlFor="hp-priority"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Prioridad Inicial *
          </label>
          <MecaSelect
            id="hp-priority"
            value={priority}
            onChange={(val) => setPriority(val as HpPriority)}
            testId="select-hp-priority"
            options={[
              { value: 'LOW', label: 'Baja (LOW)' },
              { value: 'NORMAL', label: 'Normal (NORMAL)' },
              { value: 'HIGH', label: 'Alta (HIGH)' },
              { value: 'URGENT', label: 'Urgente (URGENT)' },
            ]}
          />
        </div>

        <div>
          <label
            htmlFor="hp-description"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Descripción / Observaciones
          </label>
          <textarea
            id="hp-description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={2}
            maxLength={255}
            placeholder="Detalles sobre el lote, serie o partición..."
            data-testid="input-hp-description"
            style={{
              width: '100%',
              padding: '0.5rem',
              border: '1px solid #d1d5db',
              borderRadius: '0.375rem',
              fontSize: '0.875rem',
            }}
          />
        </div>
      </form>
    </Modal>
  );
};
