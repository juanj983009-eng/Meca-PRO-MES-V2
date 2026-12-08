import React, { useState } from 'react';
import { Info } from 'lucide-react';
import type {
  ReadyOperationDto,
  ScheduleOperationRequest,
  ShiftDto,
  Workstation,
} from '../../../api/types';
import { Modal } from '../../../components/common/Modal';
import { PriorityBadge } from '../../../components/common/PriorityBadge';
import { Button } from '../../../components/common/Button';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { planningApi } from '../../../api/planningApi';

export interface ScheduleModalProps {
  isOpen: boolean;
  onClose: () => void;
  operation: ReadyOperationDto | null;
  workstations: (Workstation & { areaName?: string })[];
  shifts: ShiftDto[];
  defaultDate: string;
  defaultWorkstationId?: string;
  defaultShiftId?: string;
  onSuccess: (message: string) => void;
}

export const ScheduleModal: React.FC<ScheduleModalProps> = ({
  isOpen,
  onClose,
  operation,
  workstations,
  shifts,
  defaultDate,
  defaultWorkstationId,
  defaultShiftId,
  onSuccess,
}) => {
  const [workstationId, setWorkstationId] = useState<string>(
    defaultWorkstationId || (workstations[0]?.id ?? ''),
  );
  const [shiftId, setShiftId] = useState<string>(
    defaultShiftId || (shifts[0]?.id ?? ''),
  );
  const [scheduledDate, setScheduledDate] = useState<string>(defaultDate);
  const [queuePosition, setQueuePosition] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!operation) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workstationId) {
      setError('Debe seleccionar una estación de trabajo.');
      return;
    }
    if (!shiftId) {
      setError('Debe seleccionar un turno.');
      return;
    }
    if (!scheduledDate) {
      setError('Debe indicar una fecha de programación.');
      return;
    }

    setSubmitting(true);
    setError(null);

    const parsedPos =
      queuePosition.trim() === '' ? null : parseInt(queuePosition, 10);
    if (parsedPos !== null && (isNaN(parsedPos) || parsedPos < 1)) {
      setError('La posición en cola debe ser un número entero positivo.');
      setSubmitting(false);
      return;
    }

    const payload: ScheduleOperationRequest = {
      workstationId,
      shiftId,
      scheduledDate,
      queuePosition: parsedPos,
    };

    try {
      await planningApi.scheduleOperation(operation.operationId, payload);
      onSuccess('Operación programada correctamente.');
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo programar la operación. Verifique la compatibilidad.',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={submitting ? () => {} : onClose}
      title={`Programar Operación: ${operation.operationCode}`}
      footer={
        <div
          style={{
            display: 'flex',
            justifyContent: 'flex-end',
            gap: 'var(--space-3)',
          }}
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
            variant="primary"
            form="schedule-operation-form"
            data-testid="submit-schedule-btn"
            disabled={submitting}
          >
            {submitting ? 'Programando...' : 'Confirmar Programación'}
          </Button>
        </div>
      }
    >
      <form
        id="schedule-operation-form"
        onSubmit={handleSubmit}
        className="meca-schedule-form"
      >
        {/* Compact Operation Summary */}
        <div className="meca-schedule-summary">
          <div className="meca-schedule-summary-top">
            <div className="meca-schedule-summary-ident">
              <span className="meca-schedule-op-code">
                {operation.operationCode}
              </span>
              <PriorityBadge priority={operation.hpPriority} />
              <span className="meca-schedule-op-type">
                {operation.operationType}
              </span>
            </div>
            {operation.estimatedDurationMinutes !== null &&
              operation.estimatedDurationMinutes !== undefined && (
                <span className="meca-schedule-duration">
                  {operation.estimatedDurationMinutes} min
                </span>
              )}
          </div>

          <div className="meca-schedule-summary-meta">
            <span>
              <span className="meca-schedule-meta-label">OT</span>{' '}
              <strong>{operation.workOrderCode}</strong>
            </span>
            <span aria-hidden="true">·</span>
            <span>
              <span className="meca-schedule-meta-label">HP</span>{' '}
              <strong>{operation.hpCode}</strong>
            </span>
            {operation.requiredCapabilities &&
              operation.requiredCapabilities.length > 0 && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="meca-schedule-caps">
                    <span className="meca-schedule-meta-label">Req.</span>
                    {operation.requiredCapabilities.map((c) => (
                      <span key={c.id} className="meca-schedule-cap-chip">
                        {c.code}
                      </span>
                    ))}
                  </span>
                </>
              )}
          </div>

          <p className="meca-schedule-compat">
            <Info size={13} strokeWidth={2} aria-hidden="true" />
            <span>La compatibilidad técnica será validada por el sistema.</span>
          </p>
        </div>

        {error && (
          <div
            role="alert"
            data-testid="schedule-error-message"
            className="meca-modal-alert-error"
          >
            {error}
          </div>
        )}

        {/* Workstation (full width) */}
        <div className="meca-schedule-field">
          <label htmlFor="schedule-workstation" className="meca-modal-label">
            Estación de Trabajo *
          </label>
          <MecaSelect
            id="schedule-workstation"
            testId="schedule-workstation-select"
            value={workstationId}
            onChange={setWorkstationId}
            required
            options={[
              { value: '', label: '-- Seleccione una estación --' },
              ...workstations.map((ws) => ({
                value: ws.id,
                label: `${ws.code} - ${ws.name}${ws.areaName ? ` (${ws.areaName})` : ''}`,
              })),
            ]}
          />
        </div>

        {/* Date + Shift (2-column row on desktop/tablet) */}
        <div className="meca-schedule-row-2col">
          <div className="meca-schedule-field">
            <label htmlFor="schedule-date" className="meca-modal-label">
              Fecha de Programación *
            </label>
            <MecaDatePicker
              id="schedule-date"
              testId="schedule-date-input"
              value={scheduledDate}
              onChange={setScheduledDate}
              required
            />
          </div>

          <div className="meca-schedule-field">
            <label htmlFor="schedule-shift" className="meca-modal-label">
              Turno *
            </label>
            <MecaSelect
              id="schedule-shift"
              testId="schedule-shift-select"
              value={shiftId}
              onChange={setShiftId}
              required
              options={[
                { value: '', label: '-- Seleccione un turno --' },
                ...shifts.map((s) => ({
                  value: s.id,
                  label: `${s.name} (${s.startTime.slice(0, 5)} - ${s.endTime.slice(0, 5)})`,
                })),
              ]}
            />
          </div>
        </div>

        {/* Queue Position */}
        <div className="meca-schedule-field meca-schedule-field--last">
          <label htmlFor="schedule-position" className="meca-modal-label">
            Posición en cola (opcional)
          </label>
          <input
            id="schedule-position"
            data-testid="schedule-position-input"
            type="number"
            min="1"
            placeholder="Dejar vacío para añadir al final"
            value={queuePosition}
            onChange={(e) => setQueuePosition(e.target.value)}
            className="meca-planning-filter-control meca-schedule-control"
          />
          <p className="meca-modal-hint">
            Si se deja en blanco, se añadirá al final de la cola activa.
          </p>
        </div>
      </form>
    </Modal>
  );
};
