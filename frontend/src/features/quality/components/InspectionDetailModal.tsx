import React from 'react';
import { CheckCircle2, ClipboardCheck } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import type { QualityInspectionDetail } from '../quality.types';
import {
  formatDefectCode,
  formatDisposition,
  formatInspectionResult,
  formatInspectionType,
} from '../utils/qualityLabels';

export interface InspectionDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  inspection: QualityInspectionDetail | null;
}

export const InspectionDetailModal: React.FC<InspectionDetailModalProps> = ({
  isOpen,
  onClose,
  inspection,
}) => {
  if (!inspection) return null;

  const isCompleted = inspection.status === 'COMPLETED';
  const measurements = inspection.measurements || [];
  const nonConformities = inspection.nonConformities || [];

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

  const getResultPillClass = () => {
    if (!isCompleted) return 'meca-detail-pill--in-progress';
    if (inspection.result === 'CONFORMING')
      return 'meca-detail-pill--conforming';
    if (inspection.result === 'PARTIALLY_CONFORMING') {
      return 'meca-detail-pill--partial';
    }
    if (inspection.result === 'NON_CONFORMING') {
      return 'meca-detail-pill--nonconforming';
    }
    return 'meca-detail-pill--neutral';
  };

  const inspectedDisplay = inspection.inspectedQty ?? (isCompleted ? 0 : '—');
  const conformingDisplay = inspection.conformingQty ?? (isCompleted ? 0 : '—');
  const nonconformingDisplay =
    inspection.nonconformingQty ?? (isCompleted ? 0 : '—');

  const conformingNum = inspection.conformingQty ?? 0;
  const nonconformingNum = inspection.nonconformingQty ?? 0;

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Detalle de Inspección — ${inspection.hpCode}`}
      icon={<ClipboardCheck size={17} strokeWidth={1.9} />}
      footer={
        <Button
          variant="secondary"
          className="meca-detail-modal-close-btn"
          onClick={onClose}
        >
          Cerrar
        </Button>
      }
    >
      <div className="meca-inspection-detail-modal">
        {/* Integrated Overview: Metadata + Quantities */}
        <div className="meca-detail-overview">
          <div className="meca-detail-meta-strip">
            <div className="meca-detail-meta-item">
              <span className="meca-detail-meta-label">Tipo de Inspección</span>
              <span className="meca-detail-meta-val">
                {formatInspectionType(inspection.inspectionType)}
              </span>
            </div>

            <div className="meca-detail-meta-item">
              <span className="meca-detail-meta-label">
                {isCompleted ? 'Resultado' : 'Estado'}
              </span>
              <span className={`meca-detail-pill ${getResultPillClass()}`}>
                {isCompleted
                  ? formatInspectionResult(inspection.result)
                  : 'En curso'}
              </span>
            </div>

            <div className="meca-detail-meta-item">
              <span className="meca-detail-meta-label">Inspector</span>
              <span className="meca-detail-meta-val">
                {inspection.inspectorUsername || '—'}
              </span>
            </div>

            <div className="meca-detail-meta-item">
              <span className="meca-detail-meta-label">
                {isCompleted ? 'Fecha Completada' : 'Fecha Inicio'}
              </span>
              <span className="meca-detail-meta-val">
                {isCompleted
                  ? formatDate(inspection.completedAt)
                  : formatDate(inspection.startedAt)}
              </span>
            </div>
          </div>

          <div className="meca-detail-qty-grid">
            <div className="meca-detail-qty-card meca-detail-qty-card--primary">
              <span className="meca-detail-qty-label">Inspeccionado</span>
              <span className="meca-detail-qty-val">{inspectedDisplay}</span>
            </div>

            <div
              className={`meca-detail-qty-card ${
                isCompleted && conformingNum > 0
                  ? 'meca-detail-qty-card--conforming'
                  : ''
              }`}
            >
              <span className="meca-detail-qty-label">Conforme</span>
              <span
                className={`meca-detail-qty-val ${
                  isCompleted && conformingNum > 0
                    ? 'meca-detail-qty-val--conforming'
                    : 'meca-detail-qty-val--neutral'
                }`}
              >
                {conformingDisplay}
              </span>
            </div>

            <div
              className={`meca-detail-qty-card ${
                isCompleted && nonconformingNum > 0
                  ? 'meca-detail-qty-card--nonconforming'
                  : ''
              }`}
            >
              <span className="meca-detail-qty-label">No Conforme</span>
              <span
                className={`meca-detail-qty-val ${
                  isCompleted && nonconformingNum > 0
                    ? 'meca-detail-qty-val--nonconforming'
                    : 'meca-detail-qty-val--neutral'
                }`}
              >
                {nonconformingDisplay}
              </span>
            </div>
          </div>
        </div>

        {/* Observations */}
        {inspection.observations && (
          <div className="meca-detail-obs">
            <span className="meca-detail-obs-label">
              Observaciones del Inspector
            </span>
            <p className="meca-detail-obs-text">{inspection.observations}</p>
          </div>
        )}

        {/* Measurements */}
        <div className="meca-detail-section">
          <div className="meca-detail-section-head">
            <h4 className="meca-detail-section-title">
              <ClipboardCheck size={15} aria-hidden="true" />
              <span>Mediciones ({measurements.length})</span>
            </h4>
          </div>

          {measurements.length === 0 ? (
            <p className="meca-detail-empty">
              No se registraron mediciones individuales.
            </p>
          ) : (
            <div className="meca-quality-table-wrap">
              <table className="meca-quality-table meca-detail-meas-table">
                <thead>
                  <tr>
                    <th scope="col">Característica</th>
                    <th scope="col">Tipo</th>
                    <th scope="col">Nominal</th>
                    <th scope="col">Tolerancias</th>
                    <th scope="col">Valor</th>
                    <th scope="col">Estado</th>
                    <th scope="col">Notas</th>
                  </tr>
                </thead>
                <tbody>
                  {measurements.map((m) => (
                    <tr key={m.id}>
                      <td className="meca-detail-meas-char">
                        {m.characteristic}
                      </td>
                      <td>
                        {m.measurementType === 'NUMERIC'
                          ? 'Numérica'
                          : 'Atributo'}
                      </td>
                      <td className="meca-detail-meas-num">
                        {m.nominalValue != null ? m.nominalValue : '—'}
                      </td>
                      <td className="meca-detail-meas-num">
                        {m.toleranceMin != null || m.toleranceMax != null
                          ? `[${m.toleranceMin ?? '—'}, ${m.toleranceMax ?? '—'}]`
                          : '—'}
                      </td>
                      <td className="meca-detail-meas-val">
                        {m.measurementType === 'NUMERIC'
                          ? (m.measuredValue ?? '—')
                          : (m.observedValue ?? '—')}
                      </td>
                      <td>
                        <span
                          className={`meca-detail-pill ${
                            m.conforming
                              ? 'meca-detail-pill--conforming'
                              : 'meca-detail-pill--nonconforming'
                          }`}
                        >
                          {m.conforming ? 'Conforme' : 'No Conforme'}
                        </span>
                      </td>
                      <td>{m.notes || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* Release Info */}
        {inspection.release && (
          <div className="meca-detail-release">
            <h4 className="meca-detail-release-title">
              <CheckCircle2 size={15} aria-hidden="true" />
              <span>Liberación Emitida</span>
            </h4>
            <div className="meca-detail-release-grid">
              <div>
                <strong>Cantidad Liberada:</strong>{' '}
                {inspection.release.releasedQty}
              </div>
              <div>
                <strong>Liberado por:</strong>{' '}
                {inspection.release.releasedByUsername}
              </div>
              <div>
                <strong>Fecha:</strong>{' '}
                {formatDate(inspection.release.releasedAt)}
              </div>
              {inspection.release.notes && (
                <div className="meca-detail-release-notes">
                  <strong>Notas:</strong> {inspection.release.notes}
                </div>
              )}
            </div>
          </div>
        )}

        {/* NonConformities */}
        {nonConformities.length > 0 && (
          <div className="meca-detail-section">
            <div className="meca-detail-section-head">
              <h4 className="meca-detail-section-title">No Conformidades</h4>
              <span className="meca-detail-count-badge meca-detail-count-badge--alert">
                {nonConformities.length}
              </span>
            </div>

            <div className="meca-detail-nc-list">
              {nonConformities.map((nc) => (
                <div key={nc.id} className="meca-detail-nc-row">
                  <div className="meca-detail-nc-top">
                    <span className="meca-detail-nc-title">
                      {nc.affectedQty} unds — {formatDefectCode(nc.defectCode)}
                    </span>
                    <span
                      className={`meca-quality-disposition-pill ${
                        nc.disposition === 'REWORK'
                          ? 'meca-quality-disposition-pill--rework'
                          : nc.disposition === 'SCRAP'
                            ? 'meca-quality-disposition-pill--scrap'
                            : 'meca-quality-disposition-pill--pending'
                      }`}
                    >
                      <span
                        className="meca-quality-disposition-dot"
                        aria-hidden="true"
                      />
                      {formatDisposition(nc.disposition)}
                    </span>
                  </div>
                  <p className="meca-detail-nc-desc">{nc.description}</p>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
};
