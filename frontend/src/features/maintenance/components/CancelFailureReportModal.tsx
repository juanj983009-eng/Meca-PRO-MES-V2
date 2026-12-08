import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type { FailureReport } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CancelFailureReportModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (updated: FailureReport) => void;
  report: FailureReport | null;
}

export const CancelFailureReportModal: React.FC<
  CancelFailureReportModalProps
> = ({ isOpen, onClose, onSuccess, report }) => {
  const [cancellationReason, setCancellationReason] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!report) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = cancellationReason.trim();
    if (trimmed.length < 5) {
      setError(
        'El motivo de cancelación es obligatorio y debe tener al menos 5 caracteres.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const updated = await maintenanceApi.cancelReport(report.id, {
        cancellationReason: trimmed,
      });
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo cancelar el reporte de falla.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Cancelar Reporte — ${report.code}`}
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
            Volver
          </Button>
          <Button
            type="submit"
            form="cancel-report-form"
            variant="danger"
            disabled={submitting}
            data-testid="submit-cancel-report"
          >
            {submitting ? 'Cancelando...' : 'Confirmar Cancelación'}
          </Button>
        </div>
      }
    >
      <form
        id="cancel-report-form"
        className="meca-mnt-form"
        onSubmit={handleSubmit}
      >
        {error && (
          <div className="meca-mnt-error-box" role="alert">
            {error}
          </div>
        )}
        <div className="meca-mnt-field">
          <label htmlFor="mnt-cancel-reason" className="meca-mnt-label">
            Motivo de cancelación * (mín. 5 caracteres)
          </label>
          <textarea
            id="mnt-cancel-reason"
            className="meca-mnt-textarea"
            minLength={5}
            maxLength={500}
            value={cancellationReason}
            onChange={(e) => setCancellationReason(e.target.value)}
            placeholder="Ej. Reporte duplicado o falsa alarma verificada en planta..."
            data-testid="cancel-report-reason-input"
            required
          />
        </div>
      </form>
    </Modal>
  );
};
