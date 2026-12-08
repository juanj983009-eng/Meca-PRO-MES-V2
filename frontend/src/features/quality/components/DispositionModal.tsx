import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { qualityApi } from '../../../api/qualityApi';
import type { DispositionRequest, NonConformityDetail } from '../quality.types';
import { DEFECT_CODE_LABELS } from '../utils/qualityLabels';

export interface DispositionModalProps {
  isOpen: boolean;
  onClose: () => void;
  nonConformity: NonConformityDetail;
  hpCode: string;
  onDisposed: () => void;
}

export const DispositionModal: React.FC<DispositionModalProps> = ({
  isOpen,
  onClose,
  nonConformity,
  hpCode,
  onDisposed,
}) => {
  const [disposition, setDisposition] = useState<'REWORK' | 'SCRAP'>('REWORK');
  const [reworkDescription, setReworkDescription] = useState<string>('');
  const [estimatedMinutes, setEstimatedMinutes] = useState<string>('30');
  const [scrapReasonCode, setScrapReasonCode] = useState<string>(
    'DEFECTO_IRRECUPERABLE',
  );
  const [scrapNotes, setScrapNotes] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    let payload: DispositionRequest;
    if (disposition === 'REWORK') {
      if (!reworkDescription.trim()) {
        setError('La descripción del reproceso es obligatoria.');
        return;
      }
      payload = {
        disposition: 'REWORK',
        reworkDescription: reworkDescription.trim(),
        estimatedMinutes: estimatedMinutes
          ? parseInt(estimatedMinutes, 10)
          : null,
      };
    } else {
      if (!scrapReasonCode.trim()) {
        setError('El código de motivo de scrap es obligatorio.');
        return;
      }
      payload = {
        disposition: 'SCRAP',
        scrapReasonCode: scrapReasonCode.trim(),
        notes: scrapNotes.trim() || null,
      };
    }

    setLoading(true);
    try {
      await qualityApi.disposeNonConformity(nonConformity.id, payload);
      onDisposed();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al disponer la no conformidad.'),
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Disposición de No Conformidad — ${hpCode}`}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={loading}>
            Cancelar
          </Button>
          <Button
            variant={disposition === 'REWORK' ? 'primary' : 'danger'}
            dominant
            onClick={handleSubmit}
            disabled={loading}
            data-testid="disposition-submit-button"
          >
            {loading
              ? 'Guardando...'
              : disposition === 'REWORK'
                ? 'Confirmar Reproceso'
                : 'Confirmar Scrap'}
          </Button>
        </>
      }
    >
      <form
        onSubmit={handleSubmit}
        style={{
          display: 'flex',
          flexDirection: 'column',
          gap: 'var(--space-4)',
        }}
      >
        {error && (
          <div
            data-testid="disposition-error"
            style={{
              padding: 'var(--space-3)',
              backgroundColor: 'rgba(200, 60, 60, 0.1)',
              border: '1px solid var(--color-danger)',
              borderRadius: 'var(--radius-input)',
              color: 'var(--color-danger)',
              fontSize: 'var(--font-size-body)',
            }}
          >
            {error}
          </div>
        )}

        {/* NC Info Header */}
        <div
          style={{
            padding: 'var(--space-3) var(--space-4)',
            backgroundColor: 'var(--color-surface-muted)',
            border: '1px solid var(--color-border-default)',
            borderRadius: 'var(--radius-card)',
            fontSize: 'var(--font-size-body)',
          }}
        >
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              marginBottom: 'var(--space-1)',
            }}
          >
            <strong>Cantidad afectada: {nonConformity.affectedQty}</strong>
            <span
              style={{
                color: 'var(--color-danger)',
                fontWeight: 'var(--font-weight-semibold)',
              }}
            >
              {DEFECT_CODE_LABELS[nonConformity.defectCode] ||
                nonConformity.defectCode}
            </span>
          </div>
          <p
            style={{
              margin: 0,
              fontSize: 'var(--font-size-label)',
              color: 'var(--color-text-secondary)',
            }}
          >
            {nonConformity.description}
          </p>
        </div>

        {/* Disposition Selector Tabs */}
        <div>
          <label
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-2)',
            }}
          >
            Acción de Disposición *
          </label>
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: '1fr 1fr',
              gap: 'var(--space-2)',
            }}
          >
            <button
              type="button"
              data-testid="btn-select-rework"
              onClick={() => setDisposition('REWORK')}
              className="meca-btn"
              style={{
                minHeight: 'var(--control-height-base)',
                backgroundColor:
                  disposition === 'REWORK'
                    ? 'var(--color-brand-cyprus)'
                    : 'var(--color-surface-muted)',
                color:
                  disposition === 'REWORK'
                    ? 'var(--color-surface-white)'
                    : 'var(--color-text-primary)',
                border: `1px solid ${
                  disposition === 'REWORK'
                    ? 'var(--color-brand-cyprus)'
                    : 'var(--color-border-default)'
                }`,
                borderRadius: 'var(--radius-button)',
                fontWeight: 'var(--font-weight-semibold)',
                cursor: 'pointer',
              }}
            >
              Enviar a Reproceso
            </button>
            <button
              type="button"
              data-testid="btn-select-scrap"
              onClick={() => setDisposition('SCRAP')}
              className="meca-btn"
              style={{
                minHeight: 'var(--control-height-base)',
                backgroundColor:
                  disposition === 'SCRAP'
                    ? 'var(--color-danger)'
                    : 'var(--color-surface-muted)',
                color:
                  disposition === 'SCRAP'
                    ? 'var(--color-surface-white)'
                    : 'var(--color-text-primary)',
                border: `1px solid ${
                  disposition === 'SCRAP'
                    ? 'var(--color-danger)'
                    : 'var(--color-border-default)'
                }`,
                borderRadius: 'var(--radius-button)',
                fontWeight: 'var(--font-weight-semibold)',
                cursor: 'pointer',
              }}
            >
              Registrar Scrap
            </button>
          </div>
        </div>

        {/* Fields for REWORK */}
        {disposition === 'REWORK' && (
          <>
            <div
              data-testid="rework-planning-notice"
              style={{
                padding: 'var(--space-2) var(--space-3)',
                backgroundColor: 'rgba(29, 65, 81, 0.08)',
                border: '1px solid var(--color-brand-cyprus)',
                borderRadius: 'var(--radius-input)',
                fontSize: 'var(--font-size-label)',
                color: 'var(--color-text-primary)',
              }}
            >
              El reproceso será creado como una nueva operación. La programación
              del puesto de trabajo se realizará desde Planificación.
            </div>

            <div>
              <label
                htmlFor="reworkDescription"
                style={{
                  display: 'block',
                  fontSize: 'var(--font-size-label)',
                  fontWeight: 'var(--font-weight-semibold)',
                  marginBottom: 'var(--space-1)',
                }}
              >
                Instrucciones de Reproceso *
              </label>
              <textarea
                id="reworkDescription"
                data-testid="input-rework-description"
                rows={3}
                required
                className="meca-quality-textarea"
                style={{ width: '100%' }}
                value={reworkDescription}
                onChange={(e) => setReworkDescription(e.target.value)}
                placeholder="Describa el retrabajo técnico requerido (ej: Rectificar diámetro exterior a tolerancia)..."
              />
            </div>

            <div>
              <label
                htmlFor="estimatedMinutes"
                style={{
                  display: 'block',
                  fontSize: 'var(--font-size-label)',
                  fontWeight: 'var(--font-weight-semibold)',
                  marginBottom: 'var(--space-1)',
                }}
              >
                Tiempo estimado (minutos)
              </label>
              <input
                id="estimatedMinutes"
                data-testid="input-estimated-minutes"
                type="number"
                min="1"
                className="meca-quality-input"
                style={{ width: '100%' }}
                value={estimatedMinutes}
                onChange={(e) => setEstimatedMinutes(e.target.value)}
              />
            </div>
          </>
        )}

        {/* Fields for SCRAP */}
        {disposition === 'SCRAP' && (
          <>
            <div>
              <label
                htmlFor="scrapReasonCode"
                style={{
                  display: 'block',
                  fontSize: 'var(--font-size-label)',
                  fontWeight: 'var(--font-weight-semibold)',
                  marginBottom: 'var(--space-1)',
                }}
              >
                Motivo de Scrap *
              </label>
              <input
                id="scrapReasonCode"
                data-testid="input-scrap-reason-code"
                type="text"
                required
                className="meca-quality-input"
                style={{ width: '100%' }}
                value={scrapReasonCode}
                onChange={(e) => setScrapReasonCode(e.target.value)}
                placeholder="Ej: DEFECTO_IRRECUPERABLE, MATERIAL_FATIGADO"
              />
            </div>

            <div>
              <label
                htmlFor="scrapNotes"
                style={{
                  display: 'block',
                  fontSize: 'var(--font-size-label)',
                  fontWeight: 'var(--font-weight-semibold)',
                  marginBottom: 'var(--space-1)',
                }}
              >
                Notas de desecho (opcional)
              </label>
              <textarea
                id="scrapNotes"
                data-testid="input-scrap-notes"
                rows={3}
                className="meca-quality-textarea"
                style={{ width: '100%' }}
                value={scrapNotes}
                onChange={(e) => setScrapNotes(e.target.value)}
                placeholder="Observaciones adicionales sobre el desecho..."
              />
            </div>
          </>
        )}
      </form>
    </Modal>
  );
};
