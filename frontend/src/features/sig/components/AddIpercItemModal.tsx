import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  AddRiskAssessmentItemRequest,
  SigRiskLevel,
} from '../../../api/types';
import { getRiskLevelBadgeClass, RISK_LEVEL_LABELS } from '../sig.types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface AddIpercItemModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  assessmentId: string;
}

function calculatePreviewLevel(score: number): SigRiskLevel {
  if (score <= 4) return 'LOW';
  if (score <= 9) return 'MEDIUM';
  if (score <= 16) return 'HIGH';
  return 'CRITICAL';
}

export const AddIpercItemModal: React.FC<AddIpercItemModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  assessmentId,
}) => {
  const [processName, setProcessName] = useState<string>('');
  const [activityName, setActivityName] = useState<string>('');
  const [routine, setRoutine] = useState<boolean>(true);
  const [hazardDescription, setHazardDescription] = useState<string>('');
  const [riskDescription, setRiskDescription] = useState<string>('');
  const [existingControls, setExistingControls] = useState<string>('');
  const [probability, setProbability] = useState<number>(2);
  const [severity, setSeverity] = useState<number>(3);
  const [proposedControls, setProposedControls] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const scorePreview = probability * severity;
  const levelPreview = calculatePreviewLevel(scorePreview);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (
      !processName.trim() ||
      !activityName.trim() ||
      !hazardDescription.trim() ||
      !riskDescription.trim() ||
      !existingControls.trim()
    ) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    if (!assessmentId) {
      setError('Identificador de matriz IPERC no válido.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: AddRiskAssessmentItemRequest = {
        processName: processName.trim(),
        activity: activityName.trim(),
        routine,
        hazard: hazardDescription.trim(),
        risk: riskDescription.trim(),
        existingControls: existingControls.trim(),
        proposedControls: proposedControls.trim() || 'Controles estándar',
        probability,
        severity,
      };

      await sigApi.addItem(assessmentId, payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al agregar ítem a la matriz IPERC'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Agregar Peligro / Riesgo a Matriz IPERC"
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
            form="add-iperc-item-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-add-iperc-item"
          >
            {submitting ? 'Agregando...' : 'Agregar Peligro'}
          </Button>
        </div>
      }
    >
      <form
        id="add-iperc-item-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="add-iperc-item-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="item-process">
              Proceso *
            </label>
            <input
              id="item-process"
              type="text"
              className="meca-sig-input"
              value={processName}
              onChange={(e) => setProcessName(e.target.value)}
              placeholder="Ej: Mecanizado CNC"
              required
              data-testid="input-iperc-process"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="item-activity">
              Actividad / Tarea *
            </label>
            <input
              id="item-activity"
              type="text"
              className="meca-sig-input"
              value={activityName}
              onChange={(e) => setActivityName(e.target.value)}
              placeholder="Ej: Cambio de herramienta de corte"
              required
              data-testid="input-iperc-activity"
            />
          </div>
        </div>

        <div className="meca-sig-field">
          <label
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              cursor: 'pointer',
            }}
          >
            <input
              type="checkbox"
              checked={routine}
              onChange={(e) => setRoutine(e.target.checked)}
              data-testid="checkbox-iperc-routine"
            />
            <span className="meca-sig-label" style={{ margin: 0 }}>
              ¿Es una actividad rutinaria?
            </span>
          </label>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="item-hazard">
            Descripción del Peligro *
          </label>
          <textarea
            id="item-hazard"
            className="meca-sig-textarea"
            rows={2}
            value={hazardDescription}
            onChange={(e) => setHazardDescription(e.target.value)}
            placeholder="Fuente, situación o acto con potencial de causar daño (ej: Piezas giratorias expuestas)..."
            required
            data-testid="input-iperc-hazard"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="item-risk">
            Riesgo Asociado y Consecuencia *
          </label>
          <textarea
            id="item-risk"
            className="meca-sig-textarea"
            rows={2}
            value={riskDescription}
            onChange={(e) => setRiskDescription(e.target.value)}
            placeholder="Ej: Atrapamiento o corte de extremidades..."
            required
            data-testid="input-iperc-risk"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="item-controls">
            Controles Existentes *
          </label>
          <textarea
            id="item-controls"
            className="meca-sig-textarea"
            rows={2}
            value={existingControls}
            onChange={(e) => setExistingControls(e.target.value)}
            placeholder="Guardas de seguridad, enclavamientos, guantes de nitrilo, PETS de operación..."
            required
            data-testid="input-iperc-controls"
          />
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="item-prob">
              Probabilidad (1: Remota .. 5: Muy Frecuente) *
            </label>
            <MecaSelect
              id="item-prob"
              value={String(probability)}
              onChange={(val) => setProbability(Number(val))}
              required
              testId="select-iperc-prob"
              options={[
                { value: '1', label: '1 - Prácticamente imposible' },
                { value: '2', label: '2 - Baja / Remota' },
                { value: '3', label: '3 - Media / Ocasional' },
                { value: '4', label: '4 - Alta / Frecuente' },
                { value: '5', label: '5 - Muy alta / Permanente' },
              ]}
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="item-sev">
              Severidad (1: Leve .. 5: Catastrófica) *
            </label>
            <MecaSelect
              id="item-sev"
              value={String(severity)}
              onChange={(val) => setSeverity(Number(val))}
              required
              testId="select-iperc-sev"
              options={[
                { value: '1', label: '1 - Lesión sin descanso médico' },
                { value: '2', label: '2 - Lesión leve / descanso breve' },
                { value: '3', label: '3 - Lesión moderada reversible' },
                { value: '4', label: '4 - Lesión grave irreversible' },
                { value: '5', label: '5 - Fatalidad / Daño catastrófico' },
              ]}
            />
          </div>
        </div>

        {/* Dynamic Risk Level Preview */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '0.625rem 0.875rem',
            backgroundColor: 'var(--color-surface-muted)',
            borderRadius: 'var(--radius-input)',
            border: '1px solid var(--color-border-default)',
          }}
          data-testid="iperc-preview-box"
        >
          <span
            style={{
              fontSize: '0.875rem',
              fontWeight: 'var(--font-weight-medium)',
            }}
          >
            Evaluación preliminar (P × S = {scorePreview}):
          </span>
          <span
            className={`meca-sig-iperc-score-badge ${getRiskLevelBadgeClass(levelPreview)}`}
            data-testid="iperc-score-preview"
          >
            Score {scorePreview} — {RISK_LEVEL_LABELS[levelPreview]}
          </span>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="item-proposed">
            Medidas de Control Propuestas (Jerarquía de Controles)
          </label>
          <textarea
            id="item-proposed"
            className="meca-sig-textarea"
            rows={2}
            value={proposedControls}
            onChange={(e) => setProposedControls(e.target.value)}
            placeholder="Eliminación, sustitución, control de ingeniería, señalización o EPP adicional..."
            data-testid="input-iperc-proposed"
          />
        </div>
      </form>
    </Modal>
  );
};
