import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type {
  InterventionResult,
  MaintenanceIntervention,
} from '../../../api/types';
import { INTERVENTION_RESULT_LABELS } from '../maintenance.types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface FinishInterventionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (updated: MaintenanceIntervention) => void;
  intervention: MaintenanceIntervention | null;
  reportCode?: string;
}

const FINISH_RESULTS: InterventionResult[] = [
  'SUCCESSFUL',
  'INCOMPLETE',
  'UNRESOLVED',
];

export const FinishInterventionModal: React.FC<
  FinishInterventionModalProps
> = ({ isOpen, onClose, onSuccess, intervention, reportCode }) => {
  const [result, setResult] = useState<InterventionResult>('SUCCESSFUL');
  const [diagnosis, setDiagnosis] = useState<string>(
    intervention?.diagnosis || '',
  );
  const [actionsPerformed, setActionsPerformed] = useState<string>(
    intervention?.actionsPerformed || '',
  );
  const [observations, setObservations] = useState<string>(
    intervention?.observations || '',
  );
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!intervention) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const updated = await maintenanceApi.finishIntervention(intervention.id, {
        result,
        diagnosis: diagnosis.trim() || undefined,
        actionsPerformed: actionsPerformed.trim() || undefined,
        observations: observations.trim() || undefined,
      });
      onSuccess(updated);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo finalizar la intervención.'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Finalizar Intervención${reportCode ? ` — ${reportCode}` : ''}`}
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
            form="finish-intervention-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-finish-intervention"
          >
            {submitting ? 'Guardando...' : 'Finalizar Intervención'}
          </Button>
        </div>
      }
    >
      <form
        id="finish-intervention-form"
        className="meca-mnt-form"
        onSubmit={handleSubmit}
        data-testid="finish-intervention-form"
      >
        {error && (
          <div className="meca-mnt-error-box" role="alert">
            {error}
          </div>
        )}

        <div className="meca-mnt-field">
          <label htmlFor="mnt-finish-result" className="meca-mnt-label">
            Resultado de la intervención *
          </label>
          <MecaSelect
            id="mnt-finish-result"
            value={result}
            onChange={(val) => setResult(val as InterventionResult)}
            testId="finish-intervention-result-select"
            options={FINISH_RESULTS.map((r) => ({
              value: r,
              label: INTERVENTION_RESULT_LABELS[r],
            }))}
          />
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-finish-diagnosis" className="meca-mnt-label">
            Diagnóstico técnico
          </label>
          <textarea
            id="mnt-finish-diagnosis"
            className="meca-mnt-textarea"
            maxLength={1000}
            value={diagnosis}
            onChange={(e) => setDiagnosis(e.target.value)}
            placeholder="Causa raíz identificada..."
            data-testid="finish-intervention-diagnosis-input"
          />
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-finish-actions" className="meca-mnt-label">
            Acciones realizadas
          </label>
          <textarea
            id="mnt-finish-actions"
            className="meca-mnt-textarea"
            maxLength={1000}
            value={actionsPerformed}
            onChange={(e) => setActionsPerformed(e.target.value)}
            placeholder="Reparaciones, ajustes, reemplazo de componentes..."
            data-testid="finish-intervention-actions-input"
          />
        </div>

        <div className="meca-mnt-field">
          <label htmlFor="mnt-finish-obs" className="meca-mnt-label">
            Observaciones
          </label>
          <textarea
            id="mnt-finish-obs"
            className="meca-mnt-textarea"
            maxLength={500}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
            placeholder="Notas adicionales o recomendaciones..."
            data-testid="finish-intervention-observations-input"
          />
        </div>
      </form>
    </Modal>
  );
};
