import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigRiskAssessment } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ActivateIpercModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  assessment: SigRiskAssessment | null;
}

export const ActivateIpercModal: React.FC<ActivateIpercModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  assessment,
}) => {
  const [effectiveFrom, setEffectiveFrom] = useState<string>(
    new Date().toISOString().slice(0, 10),
  );
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!assessment) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!effectiveFrom) {
      setError('La fecha de vigencia es obligatoria.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      await sigApi.activateRiskAssessment(assessment.id, { effectiveFrom });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al activar la matriz IPERC. Asegúrese de que tenga al menos un ítem registrado.',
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
      title={`Aprobar y Activar IPERC: Rev ${assessment.revisionNumber}`}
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
            form="activate-sig-iperc-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-activate-iperc"
          >
            {submitting ? 'Activando...' : 'Activar Matriz'}
          </Button>
        </div>
      }
    >
      <form
        id="activate-sig-iperc-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="activate-iperc-error"
          >
            {error}
          </div>
        )}

        <p
          style={{
            margin: 0,
            fontSize: 'var(--font-size-body)',
            color: 'var(--color-text-primary)',
          }}
        >
          Al activar la matriz{' '}
          <strong>
            {assessment.name} (Rev {assessment.revisionNumber})
          </strong>
          , pasará a estado <em>VIGENTE / ACTIVA</em>. Si ya existía otra matriz
          activa para esta área, quedará automáticamente en estado{' '}
          <em>SUPERSEDED (Superada)</em>.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="iperc-effective-from">
            Fecha de Inicio de Vigencia *
          </label>
          <MecaDatePicker
            id="iperc-effective-from"
            value={effectiveFrom}
            onChange={setEffectiveFrom}
            required
            testId="input-iperc-effective-from"
          />
        </div>
      </form>
    </Modal>
  );
};
