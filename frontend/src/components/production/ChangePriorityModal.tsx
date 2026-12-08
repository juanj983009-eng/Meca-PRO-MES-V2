import React, { useState } from 'react';
import { Modal } from '../common/Modal';
import { MecaSelect } from '../common/MecaSelect';
import { Button } from '../common/Button';
import { productionApi } from '../../api/productionApi';
import type {
  ChangeHpPriorityRequest,
  HpPriority,
  HpResponse,
} from '../../api/types';
import { formatApiErrorMessage } from '../../utils/errorUtils';

export interface ChangePriorityModalProps {
  isOpen: boolean;
  onClose: () => void;
  hp: HpResponse;
  onSuccess: (updatedHp: HpResponse) => void;
}

export const ChangePriorityModal: React.FC<ChangePriorityModalProps> = ({
  isOpen,
  onClose,
  hp,
  onSuccess,
}) => {
  const [priority, setPriority] = useState<HpPriority>(hp.priority);
  const [reason, setReason] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reason.trim()) {
      setError('El motivo del cambio de prioridad es obligatorio.');
      return;
    }

    // Explicitly send ONLY priority and reason. No actor or other fields.
    const payload: ChangeHpPriorityRequest = {
      priority,
      reason: reason.trim(),
    };

    setError(null);
    setSubmitting(true);
    try {
      const updated = await productionApi.changeHpPriority(hp.id, payload);
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo actualizar la prioridad de la HP.',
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
      title={`Cambiar Prioridad — ${hp.code}`}
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            data-testid="cancel-priority-change"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="change-priority-form"
            disabled={submitting}
            data-testid="submit-priority-change"
          >
            {submitting ? 'Actualizando...' : 'Actualizar Prioridad'}
          </Button>
        </>
      }
    >
      {error && (
        <div
          role="alert"
          data-testid="change-priority-error"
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
        id="change-priority-form"
        onSubmit={handleSubmit}
        style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}
      >
        <p style={{ margin: 0, fontSize: '0.875rem', color: '#4b5563' }}>
          Prioridad actual:{' '}
          <strong style={{ color: '#111827' }}>{hp.priority}</strong>
        </p>

        <div>
          <label
            htmlFor="change-priority-select"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Nueva Prioridad Operacional *
          </label>
          <MecaSelect
            id="change-priority-select"
            value={priority}
            onChange={(val) => setPriority(val as HpPriority)}
            testId="select-new-priority"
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
            htmlFor="change-priority-reason"
            style={{
              display: 'block',
              fontSize: '0.875rem',
              fontWeight: 500,
              marginBottom: '0.25rem',
            }}
          >
            Motivo / Justificación *
          </label>
          <textarea
            id="change-priority-reason"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            required
            rows={3}
            maxLength={255}
            placeholder="Justifique el cambio de prioridad (ej. requerimiento urgente de cliente, cuello de botella, etc.)..."
            data-testid="input-priority-reason"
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
