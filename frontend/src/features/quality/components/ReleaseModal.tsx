import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { qualityApi } from '../../../api/qualityApi';
import type { QualityInspectionDetail } from '../quality.types';

export interface ReleaseModalProps {
  isOpen: boolean;
  onClose: () => void;
  inspection: QualityInspectionDetail;
  onReleased: () => void;
}

export const ReleaseModal: React.FC<ReleaseModalProps> = ({
  isOpen,
  onClose,
  inspection,
  onReleased,
}) => {
  const [notes, setNotes] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const conformingQty = inspection.conformingQty ?? 0;

  const handleRelease = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    try {
      await qualityApi.releaseInspection(inspection.id, {
        notes: notes.trim() || undefined,
      });
      onReleased();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al emitir la liberación de calidad.'),
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Liberar Unidades Conformes — ${inspection.hpCode}`}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={loading}>
            Cancelar
          </Button>
          <Button
            variant="primary"
            dominant
            onClick={handleRelease}
            disabled={loading || conformingQty <= 0}
            data-testid="release-inspection-submit-button"
          >
            {loading ? 'Liberando...' : 'Liberar conformes'}
          </Button>
        </>
      }
    >
      <form
        onSubmit={handleRelease}
        style={{
          display: 'flex',
          flexDirection: 'column',
          gap: 'var(--space-4)',
        }}
      >
        {error && (
          <div
            data-testid="release-error"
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

        <div
          style={{
            padding: 'var(--space-4)',
            backgroundColor: 'rgba(89, 199, 73, 0.12)',
            border: '1px solid rgba(89, 199, 73, 0.3)',
            borderRadius: 'var(--radius-card)',
            display: 'flex',
            flexDirection: 'column',
            gap: 'var(--space-2)',
          }}
        >
          <span
            style={{
              fontSize: 'var(--font-size-body)',
              fontWeight: 'var(--font-weight-semibold)',
              color: 'var(--color-brand-cyprus)',
            }}
          >
            Confirmación de Liberación de Calidad
          </span>
          <p
            style={{
              margin: 0,
              fontSize: 'var(--font-size-tech-val)',
              fontFamily: 'var(--font-mono)',
              fontWeight: 'var(--font-weight-bold)',
              color: 'var(--color-text-primary)',
            }}
          >
            Se liberarán {conformingQty} unidades conformes.
          </p>
          <span
            style={{
              fontSize: 'var(--font-size-label)',
              color: 'var(--color-text-secondary)',
            }}
          >
            La cantidad conforme se deriva directamente de la inspección
            completada y no es editable manualmente.
          </span>
        </div>

        <div>
          <label
            htmlFor="releaseNotes"
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-1)',
            }}
          >
            Notas de liberación (opcional)
          </label>
          <textarea
            id="releaseNotes"
            data-testid="input-release-notes"
            rows={3}
            className="meca-quality-textarea"
            style={{ width: '100%' }}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Observaciones adicionales para el certificado o entrega..."
          />
        </div>
      </form>
    </Modal>
  );
};
