import React, { useState } from 'react';
import type {
  HpQualitySummary,
  QualityInspectionDetail,
} from '../quality.types';
import { formatInspectionType } from '../utils/qualityLabels';
import { Button } from '../../../components/common/Button';
import { CompleteInspectionModal } from './CompleteInspectionModal';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { qualityApi } from '../../../api/qualityApi';

export interface ActiveInspectionPanelProps {
  hpId: string;
  summary: HpQualitySummary;
  activeInspection: QualityInspectionDetail | null;
  canInspect: boolean;
  onInspectionStarted: () => void;
  onInspectionCompleted: () => void;
}

export const ActiveInspectionPanel: React.FC<ActiveInspectionPanelProps> = ({
  hpId,
  summary,
  activeInspection,
  canInspect,
  onInspectionStarted,
  onInspectionCompleted,
}) => {
  const [completeModalOpen, setCompleteModalOpen] = useState<boolean>(false);
  const [starting, setStarting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const canStartInspection =
    canInspect &&
    !activeInspection &&
    (summary.qualityState === 'WAITING_INSPECTION' ||
      summary.qualityState === 'WAITING_REINSPECTION' ||
      summary.pendingInspectionQty > 0);

  const handleStartInspection = async () => {
    setError(null);
    setStarting(true);
    try {
      await qualityApi.startInspection({ hpId });
      onInspectionStarted();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al iniciar la inspección de calidad.',
        ),
      );
    } finally {
      setStarting(false);
    }
  };

  const formatDate = (iso?: string | null) => {
    if (!iso) return '—';
    try {
      return new Date(iso).toLocaleString('es-ES', {
        dateStyle: 'short',
        timeStyle: 'medium',
      });
    } catch {
      return iso;
    }
  };

  return (
    <section
      className="meca-quality-card"
      data-testid="active-inspection-panel"
      aria-labelledby="active-inspection-title"
    >
      <div className="meca-quality-card-header">
        <h3 id="active-inspection-title" className="meca-quality-card-title">
          {activeInspection
            ? 'Inspección Activa en Curso'
            : 'Estado de Inspección'}
        </h3>
        {activeInspection && (
          <span className="meca-quality-status-pill meca-quality-status-pill--active">
            EN CURSO
          </span>
        )}
      </div>

      {error && (
        <div
          className="meca-quality-error-banner"
          data-testid="active-inspection-error"
        >
          {error}
        </div>
      )}

      {activeInspection ? (
        <div className="meca-quality-active-box">
          <div className="meca-quality-meta-grid">
            <div className="meca-quality-meta-item">
              <span className="meca-quality-meta-label">
                Tipo de Inspección:
              </span>
              <strong className="meca-quality-meta-value">
                {formatInspectionType(activeInspection.inspectionType)}
              </strong>
            </div>

            <div className="meca-quality-meta-item">
              <span className="meca-quality-meta-label">Inspector:</span>
              <span className="meca-quality-meta-value">
                {activeInspection.inspectorUsername || '—'}
              </span>
            </div>

            <div className="meca-quality-meta-item">
              <span className="meca-quality-meta-label">Iniciada:</span>
              <span className="meca-quality-meta-value">
                {formatDate(activeInspection.startedAt)}
              </span>
            </div>

            <div className="meca-quality-meta-item">
              <span className="meca-quality-meta-label">Ejecución Previa:</span>
              <span
                className="meca-quality-meta-value meca-quality-meta-mono"
                style={{ fontSize: '0.8125rem' }}
              >
                {activeInspection.lastExecutionId.substring(0, 8)}...
              </span>
            </div>
          </div>

          {canInspect && (
            <div className="meca-quality-active-actions">
              <Button
                variant="primary"
                dominant
                data-testid="btn-open-complete-modal"
                onClick={() => setCompleteModalOpen(true)}
              >
                Completar inspección
              </Button>
            </div>
          )}

          {completeModalOpen && (
            <CompleteInspectionModal
              isOpen={completeModalOpen}
              onClose={() => setCompleteModalOpen(false)}
              inspection={activeInspection}
              onCompleted={onInspectionCompleted}
            />
          )}
        </div>
      ) : (
        <div className="meca-quality-empty-inline">
          <p className="meca-quality-empty-inline-text">
            {canStartInspection
              ? 'La HP se encuentra lista para iniciar la inspección de calidad.'
              : 'No hay inspección activa para esta HP.'}
          </p>

          {canStartInspection && (
            <Button
              variant="primary"
              dominant
              data-testid="btn-start-inspection"
              disabled={starting}
              onClick={handleStartInspection}
            >
              {starting ? 'Iniciando...' : 'Iniciar inspección'}
            </Button>
          )}
        </div>
      )}
    </section>
  );
};
