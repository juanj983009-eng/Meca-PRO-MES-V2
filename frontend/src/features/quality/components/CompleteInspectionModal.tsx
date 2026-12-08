import React, { useState } from 'react';
import { Check, Plus, Trash2, TriangleAlert } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { qualityApi } from '../../../api/qualityApi';
import { isQuantityBalanceValid } from '../utils/qualityDecimals';
import type {
  CompleteInspectionRequest,
  MeasurementRequest,
  MeasurementType,
  QualityInspectionDetail,
} from '../quality.types';

export interface CompleteInspectionModalProps {
  isOpen: boolean;
  onClose: () => void;
  inspection: QualityInspectionDetail;
  onCompleted: () => void;
}

interface MeasurementRowState {
  measurementType: MeasurementType;
  characteristic: string;
  nominalValue: string;
  toleranceMin: string;
  toleranceMax: string;
  measuredValue: string;
  observedValue: string;
  conforming: boolean;
  notes: string;
}

export const CompleteInspectionModal: React.FC<
  CompleteInspectionModalProps
> = ({ isOpen, onClose, inspection, onCompleted }) => {
  const [inspectedQty, setInspectedQty] = useState<string>(
    inspection.inspectedQty ? String(inspection.inspectedQty) : '',
  );
  const [conformingQty, setConformingQty] = useState<string>(
    inspection.conformingQty ? String(inspection.conformingQty) : '',
  );
  const [nonconformingQty, setNonconformingQty] = useState<string>(
    inspection.nonconformingQty ? String(inspection.nonconformingQty) : '',
  );
  const [observations, setObservations] = useState<string>(
    inspection.observations || '',
  );
  const [measurements, setMeasurements] = useState<MeasurementRowState[]>([]);
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const numInspected = parseFloat(inspectedQty) || 0;
  const numConforming = parseFloat(conformingQty) || 0;
  const numNonConforming = parseFloat(nonconformingQty) || 0;
  const balanceMatches = isQuantityBalanceValid(
    inspectedQty,
    conformingQty,
    nonconformingQty,
    3,
  );

  const handleAddMeasurement = () => {
    setMeasurements((prev) => [
      ...prev,
      {
        measurementType: 'NUMERIC',
        characteristic: '',
        nominalValue: '',
        toleranceMin: '',
        toleranceMax: '',
        measuredValue: '',
        observedValue: '',
        conforming: true,
        notes: '',
      },
    ]);
  };

  const handleRemoveMeasurement = (index: number) => {
    setMeasurements((prev) => prev.filter((_, i) => i !== index));
  };

  const handleMeasurementChange = (
    index: number,
    field: keyof MeasurementRowState,
    value: unknown,
  ) => {
    setMeasurements((prev) =>
      prev.map((m, i) => (i === index ? { ...m, [field]: value } : m)),
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (numInspected <= 0) {
      setError('La cantidad inspeccionada debe ser mayor a 0.');
      return;
    }
    if (numConforming < 0 || numNonConforming < 0) {
      setError(
        'Las cantidades conforme y no conforme no pueden ser negativas.',
      );
      return;
    }
    if (!balanceMatches) {
      setError(
        `Balance incorrecto: la suma de conformes (${numConforming}) y no conformes (${numNonConforming}) debe igualar a inspeccionadas (${numInspected}).`,
      );
      return;
    }

    const measurementRequests: MeasurementRequest[] = measurements.map((m) => {
      if (m.measurementType === 'NUMERIC') {
        return {
          measurementType: 'NUMERIC',
          characteristic: m.characteristic.trim(),
          nominalValue: m.nominalValue ? parseFloat(m.nominalValue) : null,
          toleranceMin: m.toleranceMin ? parseFloat(m.toleranceMin) : null,
          toleranceMax: m.toleranceMax ? parseFloat(m.toleranceMax) : null,
          measuredValue: m.measuredValue ? parseFloat(m.measuredValue) : null,
          conforming: m.conforming,
          notes: m.notes.trim() || null,
        };
      } else {
        return {
          measurementType: 'ATTRIBUTE',
          characteristic: m.characteristic.trim(),
          observedValue: m.observedValue.trim() || null,
          conforming: m.conforming,
          notes: m.notes.trim() || null,
        };
      }
    });

    const payload: CompleteInspectionRequest = {
      inspectedQty: numInspected,
      conformingQty: numConforming,
      nonconformingQty: numNonConforming,
      observations: observations.trim() || null,
      measurements: measurementRequests,
    };

    setLoading(true);
    try {
      await qualityApi.completeInspection(inspection.id, payload);
      onCompleted();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al completar la inspección de calidad.',
        ),
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Completar Inspección — ${inspection.hpCode}`}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={loading}>
            Cancelar
          </Button>
          <Button
            variant="primary"
            dominant
            onClick={handleSubmit}
            disabled={loading}
            data-testid="complete-inspection-submit-button"
          >
            {loading ? 'Guardando...' : 'Completar Inspección'}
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
            data-testid="complete-inspection-error"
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

        {/* Quantities Row */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(3, 1fr)',
            gap: 'var(--space-3)',
          }}
        >
          <div>
            <label
              htmlFor="inspectedQty"
              style={{
                display: 'block',
                fontSize: 'var(--font-size-label)',
                fontWeight: 'var(--font-weight-semibold)',
                marginBottom: 'var(--space-1)',
              }}
            >
              Cant. Inspeccionada *
            </label>
            <input
              id="inspectedQty"
              data-testid="input-inspected-qty"
              type="number"
              step="0.001"
              min="0.001"
              required
              className="meca-quality-input"
              style={{ width: '100%' }}
              value={inspectedQty}
              onChange={(e) => setInspectedQty(e.target.value)}
            />
          </div>

          <div>
            <label
              htmlFor="conformingQty"
              style={{
                display: 'block',
                fontSize: 'var(--font-size-label)',
                fontWeight: 'var(--font-weight-semibold)',
                marginBottom: 'var(--space-1)',
              }}
            >
              Cant. Conforme *
            </label>
            <input
              id="conformingQty"
              data-testid="input-conforming-qty"
              type="number"
              step="0.001"
              min="0"
              required
              className="meca-quality-input"
              style={{ width: '100%' }}
              value={conformingQty}
              onChange={(e) => setConformingQty(e.target.value)}
            />
          </div>

          <div>
            <label
              htmlFor="nonconformingQty"
              style={{
                display: 'block',
                fontSize: 'var(--font-size-label)',
                fontWeight: 'var(--font-weight-semibold)',
                marginBottom: 'var(--space-1)',
              }}
            >
              Cant. No Conforme *
            </label>
            <input
              id="nonconformingQty"
              data-testid="input-nonconforming-qty"
              type="number"
              step="0.001"
              min="0"
              required
              className="meca-quality-input"
              style={{ width: '100%' }}
              value={nonconformingQty}
              onChange={(e) => setNonconformingQty(e.target.value)}
            />
          </div>
        </div>

        {/* Balance Helper */}
        <div
          style={{
            padding: 'var(--space-2) var(--space-3)',
            borderRadius: 'var(--radius-input)',
            backgroundColor: balanceMatches
              ? 'rgba(89, 199, 73, 0.1)'
              : 'rgba(215, 139, 33, 0.1)',
            border: `1px solid ${balanceMatches ? 'var(--color-brand-mantis)' : 'var(--color-warning)'}`,
            fontSize: 'var(--font-size-label)',
            color: 'var(--color-text-primary)',
            display: 'flex',
            alignItems: 'center',
            gap: 'var(--space-2)',
          }}
        >
          {balanceMatches ? (
            <Check
              size={16}
              style={{ color: 'var(--color-brand-mantis)', flexShrink: 0 }}
              aria-hidden="true"
            />
          ) : (
            <TriangleAlert
              size={16}
              style={{ color: 'var(--color-warning)', flexShrink: 0 }}
              aria-hidden="true"
            />
          )}
          <span>
            <strong>Balance de cantidades:</strong> {numConforming} (conforme) +{' '}
            {numNonConforming} (no conforme) ={' '}
            {Number((numConforming + numNonConforming).toFixed(3))} /{' '}
            {numInspected} (inspeccionada) —{' '}
            {balanceMatches ? 'Balance correcto' : 'La suma debe coincidir'}
          </span>
        </div>

        {/* Observations */}
        <div>
          <label
            htmlFor="observations"
            style={{
              display: 'block',
              fontSize: 'var(--font-size-label)',
              fontWeight: 'var(--font-weight-semibold)',
              marginBottom: 'var(--space-1)',
            }}
          >
            Observaciones técnicas
          </label>
          <textarea
            id="observations"
            data-testid="input-observations"
            rows={2}
            className="meca-quality-textarea"
            style={{ width: '100%' }}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
            placeholder="Detalles sobre la inspección realizada..."
          />
        </div>

        {/* Measurements Section */}
        <div>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              marginBottom: 'var(--space-2)',
            }}
          >
            <span
              style={{
                fontSize: 'var(--font-size-body)',
                fontWeight: 'var(--font-weight-semibold)',
              }}
            >
              Mediciones registradas ({measurements.length})
            </span>
            <Button
              type="button"
              variant="secondary"
              size="sm"
              icon={<Plus size={16} aria-hidden="true" />}
              onClick={handleAddMeasurement}
              data-testid="add-measurement-button"
            >
              Agregar medición
            </Button>
          </div>

          {measurements.length === 0 ? (
            <p
              style={{
                fontSize: 'var(--font-size-label)',
                color: 'var(--color-text-secondary)',
                margin: 0,
              }}
            >
              No se han agregado mediciones específicas. Puede completar la
              inspección sólo con las cantidades.
            </p>
          ) : (
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                gap: 'var(--space-2)',
                maxHeight: '260px',
                overflowY: 'auto',
              }}
            >
              {measurements.map((m, idx) => (
                <div
                  key={idx}
                  style={{
                    padding: 'var(--space-3)',
                    border: '1px solid var(--color-border-default)',
                    borderRadius: 'var(--radius-card)',
                    backgroundColor: 'var(--color-surface-muted)',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 'var(--space-2)',
                  }}
                >
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                    }}
                  >
                    <div style={{ display: 'flex', gap: 'var(--space-2)' }}>
                      <div style={{ minWidth: '130px' }}>
                        <MecaSelect
                          size="sm"
                          ariaLabel={`Tipo de medición ${idx + 1}`}
                          value={m.measurementType}
                          onChange={(val) =>
                            handleMeasurementChange(
                              idx,
                              'measurementType',
                              val as MeasurementType,
                            )
                          }
                          options={[
                            { value: 'NUMERIC', label: 'Numérica' },
                            { value: 'ATTRIBUTE', label: 'Atributo' },
                          ]}
                        />
                      </div>
                      <input
                        type="text"
                        placeholder="Característica (ej: Diámetro ext)"
                        aria-label={`Característica ${idx + 1}`}
                        required
                        className="meca-quality-input"
                        value={m.characteristic}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'characteristic',
                            e.target.value,
                          )
                        }
                      />
                    </div>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      icon={<Trash2 size={16} aria-hidden="true" />}
                      onClick={() => handleRemoveMeasurement(idx)}
                      aria-label={`Eliminar medición ${idx + 1}`}
                    />
                  </div>

                  {m.measurementType === 'NUMERIC' ? (
                    <div
                      style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(4, 1fr)',
                        gap: 'var(--space-2)',
                      }}
                    >
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Nominal"
                        aria-label={`Valor nominal ${idx + 1}`}
                        className="meca-quality-input"
                        value={m.nominalValue}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'nominalValue',
                            e.target.value,
                          )
                        }
                      />
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Tol. Mín"
                        aria-label={`Tolerancia mínima ${idx + 1}`}
                        className="meca-quality-input"
                        value={m.toleranceMin}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'toleranceMin',
                            e.target.value,
                          )
                        }
                      />
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Tol. Máx"
                        aria-label={`Tolerancia máxima ${idx + 1}`}
                        className="meca-quality-input"
                        value={m.toleranceMax}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'toleranceMax',
                            e.target.value,
                          )
                        }
                      />
                      <input
                        type="number"
                        step="0.001"
                        placeholder="Medido *"
                        aria-label={`Valor medido ${idx + 1}`}
                        required
                        className="meca-quality-input"
                        value={m.measuredValue}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'measuredValue',
                            e.target.value,
                          )
                        }
                      />
                    </div>
                  ) : (
                    <div>
                      <input
                        type="text"
                        placeholder="Valor observado (ej: Visual OK, Sin rebaba)"
                        aria-label={`Valor observado ${idx + 1}`}
                        className="meca-quality-input"
                        style={{ width: '100%' }}
                        value={m.observedValue}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'observedValue',
                            e.target.value,
                          )
                        }
                      />
                    </div>
                  )}

                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                    }}
                  >
                    <label
                      style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: 'var(--space-2)',
                        fontSize: 'var(--font-size-label)',
                        cursor: 'pointer',
                      }}
                    >
                      <input
                        type="checkbox"
                        checked={m.conforming}
                        onChange={(e) =>
                          handleMeasurementChange(
                            idx,
                            'conforming',
                            e.target.checked,
                          )
                        }
                      />
                      Medición conforme
                    </label>
                    <input
                      type="text"
                      placeholder="Notas adicionales (opcional)"
                      aria-label={`Notas de medición ${idx + 1}`}
                      className="meca-quality-input"
                      style={{ width: '60%' }}
                      value={m.notes}
                      onChange={(e) =>
                        handleMeasurementChange(idx, 'notes', e.target.value)
                      }
                    />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </form>
    </Modal>
  );
};
