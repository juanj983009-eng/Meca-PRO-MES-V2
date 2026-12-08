import React from 'react';
import { ClipboardCheck, ChevronRight } from 'lucide-react';
import type { QualityInspectionHistoryItem } from '../quality.types';
import {
  formatInspectionResult,
  formatInspectionType,
} from '../utils/qualityLabels';

export interface InspectionHistoryPanelProps {
  history: QualityInspectionHistoryItem[];
  onSelectInspection: (inspectionId: string) => void;
  loading: boolean;
}

export const InspectionHistoryPanel: React.FC<InspectionHistoryPanelProps> = ({
  history,
  onSelectInspection,
  loading,
}) => {
  const formatDate = (iso?: string | null) => {
    if (!iso) return '—';
    try {
      return new Date(iso).toLocaleString('es-ES', {
        dateStyle: 'short',
        timeStyle: 'short',
      });
    } catch {
      return iso;
    }
  };

  const getResultClass = (result?: string | null) => {
    if (result === 'CONFORMING') return 'meca-quality-result-pill--conforming';
    if (result === 'PARTIALLY_CONFORMING') {
      return 'meca-quality-result-pill--partial';
    }
    return 'meca-quality-result-pill--nonconforming';
  };

  return (
    <section
      className="meca-quality-card"
      data-testid="inspection-history-panel"
      aria-labelledby="history-title"
    >
      <div className="meca-quality-card-header">
        <h3 id="history-title" className="meca-quality-card-title">
          Historial de Inspecciones ({history.length})
        </h3>
      </div>

      {loading && history.length === 0 ? (
        <p className="meca-quality-empty-text">Cargando historial...</p>
      ) : history.length === 0 ? (
        <p
          className="meca-quality-empty-text"
          data-testid="history-empty-message"
        >
          Aún no hay inspecciones registradas.
        </p>
      ) : (
        <div className="meca-quality-timeline">
          {history.map((item, index) => (
            <button
              key={item.id}
              type="button"
              data-testid={`history-item-${item.id}`}
              className="meca-quality-timeline-item"
              onClick={() => onSelectInspection(item.id)}
            >
              <span className="meca-quality-timeline-icon" aria-hidden="true">
                <ClipboardCheck size={18} strokeWidth={1.8} />
              </span>
              <div className="meca-quality-timeline-main">
                <div className="meca-quality-timeline-top">
                  <span className="meca-quality-timeline-title">
                    #{history.length - index} —{' '}
                    {formatInspectionType(item.inspectionType)}
                  </span>
                  <span
                    className={`meca-quality-result-pill ${getResultClass(item.result)}`}
                  >
                    {formatInspectionResult(item.result)}
                  </span>
                  {item.released && (
                    <span className="meca-quality-result-pill meca-quality-result-pill--released">
                      LIBERADO
                    </span>
                  )}
                </div>

                <div className="meca-quality-timeline-sub">
                  <span>
                    Inspeccionadas: <strong>{item.inspectedQty ?? 0}</strong> ·{' '}
                    Conformes: <strong>{item.conformingQty ?? 0}</strong> · No
                    conformes: <strong>{item.nonconformingQty ?? 0}</strong>
                  </span>
                  {item.inspectorUsername && (
                    <span>
                      Inspector: <strong>{item.inspectorUsername}</strong>
                    </span>
                  )}
                </div>
              </div>

              <div className="meca-quality-timeline-aside">
                <span className="meca-quality-timeline-date">
                  Completado: {formatDate(item.completedAt)}
                </span>
                <span className="meca-quality-timeline-link">
                  Ver detalle
                  <ChevronRight size={14} aria-hidden="true" />
                </span>
              </div>
            </button>
          ))}
        </div>
      )}
    </section>
  );
};
