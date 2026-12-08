import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type { FailureReport, MachineRelease } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ReleaseMachineModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (release: MachineRelease) => void;
  report: FailureReport | null;
}

export const ReleaseMachineModal: React.FC<ReleaseMachineModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  report,
}) => {
  const [verificationNotes, setVerificationNotes] = useState<string>('');
  const [observations, setObservations] = useState<string>('');
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!report) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = verificationNotes.trim();
    if (trimmed.length < 10) {
      setError(
        'Las notas de verificación son obligatorias y deben tener al menos 10 caracteres.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      const release = await maintenanceApi.releaseMachine(report.id, {
        verificationNotes: trimmed,
        observations: observations.trim() || undefined,
      });
      onSuccess(release);
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'No se pudo liberar la máquina.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Liberar Máquina — ${report.code}`}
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
            form="release-machine-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-release-machine"
          >
            {submitting ? 'Liberando...' : 'Autorizar Liberación'}
          </Button>
        </div>
      }
    >
      <form
        id="release-machine-form"
        className="meca-mnt-form"
        onSubmit={handleSubmit}
        data-testid="release-machine-form"
      >
        {error && (
          <div className="meca-mnt-error-box" role="alert">
            {error}
          </div>
        )}

        <div className="meca-mnt-safety-notice">
          <strong>Protocolo de Seguridad Industrial (MNT-INV-006):</strong> Al
          autorizar la liberación, si la máquina tiene una ejecución productiva
          en pausa regresará a estado <strong>DETENIDA</strong> para que el
          operario confirme la reanudación; si estaba ociosa volverá a{' '}
          <strong>OPERATIVA</strong>.
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-release-notes" className="meca-mnt-label">
            Notas de verificación de seguridad * (mín. 10 caracteres)
          </label>
          <textarea
            id="mnt-release-notes"
            className="meca-mnt-textarea"
            minLength={10}
            maxLength={1000}
            value={verificationNotes}
            onChange={(e) => setVerificationNotes(e.target.value)}
            placeholder="Pruebas en vacío conformes, guardas instaladas, bloqueo LOTO retirado..."
            data-testid="release-machine-notes-input"
            required
          />
          <span className="meca-mnt-hint">
            {verificationNotes.trim().length}/1000 caracteres
          </span>
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-release-obs" className="meca-mnt-label">
            Observaciones adicionales
          </label>
          <textarea
            id="mnt-release-obs"
            className="meca-mnt-textarea"
            maxLength={500}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
            placeholder="Recomendaciones de seguimiento en planta..."
            data-testid="release-machine-observations-input"
          />
        </div>
      </form>
    </Modal>
  );
};
