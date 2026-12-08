import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { qualityApi } from '../../../api/qualityApi';
import type { DefectCode, QualityInspectionDetail } from '../quality.types';
import { DEFECT_CODE_LABELS } from '../utils/qualityLabels';

export interface CreateNonConformityModalProps {
  isOpen: boolean;
  onClose: () => void;
  inspection: QualityInspectionDetail;
  onCreated: () => void;
}

const DEFECT_CODES: DefectCode[] = [
  'DIMENSION_FUERA_TOLERANCIA',
  'RUGOSIDAD_INSUFICIENTE',
  'DEFORMACION_GEOMETRICA',
  'DANO_SUPERFICIAL_GOLPE',
  'ROSCA_DEFECTUOSA',
  'REBABAS_CONTAMINACION',
  'POROSIDAD_MATERIAL',
  'OTRO',
];

export const CreateNonConformityModal: React.FC<
  CreateNonConformityModalProps
> = ({ isOpen, onClose, inspection, onCreated }) => {
  const totalNonConforming = inspection.nonconformingQty ?? 0;
  const registeredNcQty = (inspection.nonConformities || []).reduce(
    (acc, nc) => acc + (nc.affectedQty || 0),
    0,
  );
  const availableQty = Math.max(0, totalNonConforming - registeredNcQty);

  const [affectedQty, setAffectedQty] = useState<string>(
    availableQty > 0 ? String(availableQty) : '1',
  );
  const [defectCode, setDefectCode] = useState<DefectCode>(
    'DIMENSION_FUERA_TOLERANCIA',
  );
  const [description, setDescription] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    const qty = parseFloat(affectedQty) || 0;
    if (qty <= 0) {
      setError('La cantidad afectada debe ser mayor a 0.');
      return;
    }
    if (!description.trim()) {
      setError('La descripción del defecto es obligatoria.');
      return;
    }

    setLoading(true);
    try {
      await qualityApi.createNonConformity(inspection.id, {
        affectedQty: qty,
        defectCode,
        description: description.trim(),
      });
      onCreated();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar la no conformidad.'),
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Registrar No Conformidad — ${inspection.hpCode}`}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={loading}>
            Cancelar
          </Button>
          <Button
            variant="danger"
            dominant
            onClick={handleSubmit}
            disabled={loading}
            data-testid="create-nc-submit-button"
          >
            {loading ? 'Registrando...' : 'Registrar No Conformidad'}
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
            data-testid="create-nc-error"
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

        {/* Balance Card */}
        <div
          style={{
            padding: 'var(--space-3) var(--space-4)',
            backgroundColor: 'var(--color-surface-muted)',
            border: '1px solid var(--color-border-default)',
            borderRadius: 'var(--radius-card)',
            display: 'grid',
            gridTemplateColumns: 'repeat(3, 1fr)',
            gap: 'var(--space-2)',
            fontSize: 'var(--font-size-label)',
          }}
        >
          <div>
            <span
              style={{ color: 'var(--color-text-secondary)', display: 'block' }}
            >
              No conforme total:
            </span>
            <strong
              style={{
                fontFamily: 'var(--font-mono)',
                fontSize: 'var(--font-size-body)',
              }}
            >
              {totalNonConforming}
            </strong>
          </div>
          <div>
            <span
              style={{ color: 'var(--color-text-secondary)', display: 'block' }}
            >
              NC registradas:
            </span>
            <strong
              style={{
                fontFamily: 'var(--font-mono)',
                fontSize: 'var(--font-size-body)',
              }}
            >
              {registeredNcQty}
            </strong>
          </div>
          <div>
            <span
              style={{ color: 'var(--color-text-secondary)', display: 'block' }}
            >
              Disponible por registrar:
            </span>
            <strong
              style={{
                fontFamily: 'var(--font-mono)',
                fontSize: 'var(--font-size-body)',
                color:
                  availableQty > 0
                    ? 'var(--color-warning)'
                    : 'var(--color-text-secondary)',
              }}
            >
              {availableQty}
            </strong>
          </div>
        </div>

        {/* Inputs */}
        <div>
          <label
            htmlFor="ncAffectedQty"
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-1)',
            }}
          >
            Cantidad afectada *
          </label>
          <input
            id="ncAffectedQty"
            data-testid="input-nc-affected-qty"
            type="number"
            step="0.001"
            min="0.001"
            required
            className="meca-quality-input"
            style={{ width: '100%' }}
            value={affectedQty}
            onChange={(e) => setAffectedQty(e.target.value)}
          />
        </div>

        <div>
          <label
            htmlFor="ncDefectCode"
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-1)',
            }}
          >
            Código de defecto *
          </label>
          <MecaSelect
            id="ncDefectCode"
            testId="select-nc-defect-code"
            value={defectCode}
            onChange={(val) => setDefectCode(val as DefectCode)}
            options={DEFECT_CODES.map((code) => ({
              value: code,
              label: DEFECT_CODE_LABELS[code],
            }))}
          />
        </div>

        <div>
          <label
            htmlFor="ncDescription"
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-1)',
            }}
          >
            Descripción detallada del defecto *
          </label>
          <textarea
            id="ncDescription"
            data-testid="input-nc-description"
            rows={3}
            required
            className="meca-quality-textarea"
            style={{ width: '100%' }}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Describa la desviación observada, dimensiones exactas o condición anómala..."
          />
        </div>
      </form>
    </Modal>
  );
};
