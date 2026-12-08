import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  CreateSigCorrectiveActionRequest,
  SigEvent,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CreateActionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  events: SigEvent[];
  preselectedEventId?: string | null;
}

const getDefaultDueDate = (): string => {
  const d = new Date();
  d.setDate(d.getDate() + 7);
  return d.toISOString().slice(0, 10);
};

export const CreateActionModal: React.FC<CreateActionModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  events,
  preselectedEventId,
}) => {
  const [internalEventId, setInternalEventId] = useState<string>('');
  const [description, setDescription] = useState<string>('');
  const [responsibleWorkerId, setResponsibleWorkerId] = useState<string>('');
  const [dueDate, setDueDate] = useState<string>(getDefaultDueDate);

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const effectiveEventId =
    preselectedEventId ||
    internalEventId ||
    (events.length > 0 ? events[0].id : '');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!effectiveEventId || !description.trim() || !dueDate) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: CreateSigCorrectiveActionRequest = {
        description: description.trim(),
        responsibleWorkerId: responsibleWorkerId.trim() || undefined,
        dueDate,
      };

      await sigApi.createAction(effectiveEventId, payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al registrar la acción'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Nueva Acción Correctiva / Preventiva"
      footer={
        <div
          style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}
        >
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            form="create-sig-action-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-create-action"
          >
            {submitting ? 'Guardando...' : 'Crear Acción'}
          </Button>
        </div>
      }
    >
      <form
        id="create-sig-action-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="create-action-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="action-event">
            Evento de Seguridad Vinculado *
          </label>
          <MecaSelect
            id="action-event"
            value={effectiveEventId}
            onChange={setInternalEventId}
            required
            testId="select-action-event"
            disabled={Boolean(preselectedEventId)}
            options={[
              { value: '', label: '-- Seleccione Evento --' },
              ...events.map((ev) => ({
                value: ev.id,
                label: `${ev.id.slice(0, 8)}… — ${ev.title} (${ev.status})`,
              })),
            ]}
          />
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="action-worker">
              Trabajador Responsable (UUID opcional)
            </label>
            <input
              id="action-worker"
              type="text"
              className="meca-sig-input"
              value={responsibleWorkerId}
              onChange={(e) => setResponsibleWorkerId(e.target.value)}
              placeholder="UUID del responsable asignado"
              data-testid="input-action-worker"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="action-due-date">
              Fecha Límite (Due Date) *
            </label>
            <MecaDatePicker
              id="action-due-date"
              value={dueDate}
              onChange={setDueDate}
              required
              testId="input-action-due-date"
            />
          </div>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="action-description">
            Descripción de la Acción *
          </label>
          <textarea
            id="action-description"
            className="meca-sig-textarea"
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Detalle la medida correctiva/preventiva a implementar..."
            required
            data-testid="input-action-description"
          />
        </div>
      </form>
    </Modal>
  );
};
