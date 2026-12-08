import React, { useState } from 'react';
import type {
  PlanningQueueItemDto,
  RescheduleOperationRequest,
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

export interface RescheduleModalProps {
  isOpen: boolean;
  onClose: () => void;
  item: PlanningQueueItemDto | null;
  workstations: (Workstation & { areaName?: string })[];
  shifts: ShiftDto[];
  onSuccess: (message: string) => void;
}

export const RescheduleModal: React.FC<RescheduleModalProps> = ({
  isOpen,
  onClose,
  item,
  workstations,
  shifts,
  onSuccess,
}) => {
  const [targetWorkstationId, setTargetWorkstationId] = useState<string>(
    item?.workstationId || '',
  );
  const [targetShiftId, setTargetShiftId] = useState<string>(
    item?.shiftId || '',
  );
  const [targetScheduledDate, setTargetScheduledDate] = useState<string>(
    item?.scheduledDate || '',
  );
  const [targetQueuePosition, setTargetQueuePosition] = useState<string>(
    item?.queuePosition ? String(item.queuePosition) : '',
  );
  const [reason, setReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!item) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!targetWorkstationId) {
      setError('Debe seleccionar la estación de destino.');
      return;
    }
    if (!targetShiftId) {
      setError('Debe seleccionar el turno de destino.');
      return;
    }
    if (!targetScheduledDate) {
      setError('Debe indicar la fecha de destino.');
      return;
    }
    if (!reason.trim()) {
      setError('El motivo de reprogramación es obligatorio.');
      return;
    }
    if (reason.length > 255) {
      setError('El motivo no puede exceder los 255 caracteres.');
      return;
    }

    setSubmitting(true);
    setError(null);

    const parsedPos =
      targetQueuePosition.trim() === ''
        ? null
        : parseInt(targetQueuePosition, 10);
    if (parsedPos !== null && (isNaN(parsedPos) || parsedPos < 1)) {
      setError('La posición en cola debe ser un número entero positivo.');
      setSubmitting(false);
      return;
    }

    const payload: RescheduleOperationRequest = {
      targetWorkstationId,
      targetShiftId,
      targetScheduledDate,
      targetQueuePosition: parsedPos,
      reason: reason.trim(),
    };

    try {
      await planningApi.rescheduleOperation(item.scheduleId, payload);
      onSuccess('Programación actualizada.');
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo reprogramar la operación. Verifique la fecha y la disponibilidad.',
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
      title={`Reprogramar Operación: ${item.operationCode}`}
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
            form="reschedule-operation-form"
            data-testid="submit-reschedule-btn"
            disabled={submitting}
          >
            {submitting ? 'Reprogramando...' : 'Guardar Reprogramación'}
          </Button>
        </div>
      }
    >
      <form id="reschedule-operation-form" onSubmit={handleSubmit}>
        {/* Readonly Summary: Programación Actual */}
        <div className="meca-modal-summary-rows">
          <div className="meca-modal-summary-row">
            <div className="meca-modal-summary-col">
              <span className="meca-queue-label">ORDEN DE TRABAJO</span>
              <div className="meca-modal-summary-val">{item.workOrderCode}</div>
            </div>
            <div className="meca-modal-summary-col">
              <span className="meca-queue-label">LOTE (HP)</span>
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 'var(--space-2)',
                }}
              >
                <span className="meca-modal-summary-val">{item.hpCode}</span>
                <PriorityBadge priority={item.hpPriority} />
              </div>
            </div>
          </div>

          <div className="meca-modal-summary-row">
            <div className="meca-modal-summary-col">
              <span className="meca-queue-label">ESTACIÓN ACTUAL</span>
              <div className="meca-modal-summary-val-subtle">
                {item.workstationCode} ({item.workstationName})
              </div>
            </div>
            <div className="meca-modal-summary-col">
              <span className="meca-queue-label">TURNO ACTUAL</span>
              <div className="meca-modal-summary-val-subtle">
                {item.shiftName}
              </div>
            </div>
          </div>
        </div>

        {error && (
          <div
            role="alert"
            data-testid="reschedule-error-message"
            className="meca-modal-alert-error"
          >
            {error}
          </div>
        )}

        {/* Target Workstation */}
        <div className="meca-modal-field">
          <label htmlFor="reschedule-workstation" className="meca-modal-label">
            Estación de Destino *
          </label>
          <MecaSelect
            id="reschedule-workstation"
            testId="reschedule-workstation-select"
            value={targetWorkstationId}
            onChange={setTargetWorkstationId}
            required
            options={workstations.map((ws) => ({
              value: ws.id,
              label: `${ws.code} - ${ws.name}${ws.areaName ? ` (${ws.areaName})` : ''}`,
            }))}
          />
        </div>

        {/* Target Date */}
        <div className="meca-modal-field">
          <label htmlFor="reschedule-date" className="meca-modal-label">
            Fecha de Destino *
          </label>
          <MecaDatePicker
            id="reschedule-date"
            testId="reschedule-date-input"
            value={targetScheduledDate}
            onChange={setTargetScheduledDate}
            required
          />
        </div>

        {/* Target Shift */}
        <div className="meca-modal-field">
          <label htmlFor="reschedule-shift" className="meca-modal-label">
            Turno de Destino *
          </label>
          <MecaSelect
            id="reschedule-shift"
            testId="reschedule-shift-select"
            value={targetShiftId}
            onChange={setTargetShiftId}
            required
            options={shifts.map((s) => ({
              value: s.id,
              label: `${s.name} (${s.startTime.slice(0, 5)} - ${s.endTime.slice(0, 5)})`,
            }))}
          />
        </div>

        {/* Target Queue Position */}
        <div className="meca-modal-field">
          <label htmlFor="reschedule-position" className="meca-modal-label">
            Posición en cola de destino (opcional)
          </label>
          <input
            id="reschedule-position"
            data-testid="reschedule-position-input"
            type="number"
            min="1"
            placeholder="Dejar vacío para añadir al final (append)"
            value={targetQueuePosition}
            onChange={(e) => setTargetQueuePosition(e.target.value)}
            className="meca-planning-filter-control"
            style={{ width: '100%' }}
          />
        </div>

        {/* Reason */}
        <div className="meca-modal-field">
          <div className="meca-modal-label-row">
            <label htmlFor="reschedule-reason" className="meca-modal-label">
              Motivo de Reprogramación *
            </label>
            <span
              className={`meca-modal-char-count ${reason.length > 255 ? 'meca-modal-char-count--overflow' : ''}`}
            >
              {reason.length} / 255
            </span>
          </div>
          <textarea
            id="reschedule-reason"
            data-testid="reschedule-reason-input"
            rows={3}
            maxLength={255}
            required
            placeholder="Indique el motivo técnico u operacional de la reprogramación..."
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className="meca-modal-textarea"
          />
        </div>
      </form>
    </Modal>
  );
};
