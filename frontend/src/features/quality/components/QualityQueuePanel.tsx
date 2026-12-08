import React, { useState } from 'react';
import { RefreshCw, TriangleAlert } from 'lucide-react';
import type { QualityQueueItem } from '../quality.types';
import { QualityStateBadge } from './QualityStateBadge';
import { EmptyState } from '../../../components/common/EmptyState';
import { ErrorState } from '../../../components/common/ErrorState';
import { LoadingState } from '../../../components/common/LoadingState';

export interface QualityQueuePanelProps {
  queue: QualityQueueItem[];
  selectedHpId: string | null;
  onSelectHp: (hpId: string) => void;
  loading: boolean;
  error: string | null;
  onRefresh: () => void;
}

export const QualityQueuePanel: React.FC<QualityQueuePanelProps> = ({
  queue,
  selectedHpId,
  onSelectHp,
  loading,
  error,
  onRefresh,
}) => {
  const [searchTerm, setSearchTerm] = useState<string>('');

  const filteredQueue = queue.filter((item) => {
    const term = searchTerm.trim().toLowerCase();
    if (!term) return true;
    return (
      item.hpCode.toLowerCase().includes(term) ||
      (item.workOrderCode && item.workOrderCode.toLowerCase().includes(term))
    );
  });

  return (
    <aside
      className="meca-quality-queue-panel"
      data-testid="quality-queue-panel"
      aria-label="Cola de Calidad"
    >
      <div className="meca-quality-queue-header">
        <div className="meca-quality-queue-title-wrap">
          <h2 className="meca-quality-queue-title">Cola de Calidad</h2>
          <span
            className="meca-quality-queue-count"
            data-testid="quality-queue-count"
          >
            {filteredQueue.length}
          </span>
        </div>
        <button
          type="button"
          className="meca-quality-refresh-btn"
          onClick={onRefresh}
          disabled={loading}
          aria-label="Actualizar calidad"
          title="Actualizar cola de calidad"
          data-testid="btn-refresh-queue"
        >
          <RefreshCw size={15} strokeWidth={2} aria-hidden="true" />
        </button>
      </div>

      <div className="meca-quality-queue-search-wrap">
        <input
          type="search"
          placeholder="Buscar por HP u Orden..."
          aria-label="Buscar en cola de calidad"
          className="meca-quality-queue-search"
          data-testid="input-queue-search"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />
        {searchTerm.trim() !== '' && (
          <span className="meca-quality-queue-filter-meta">
            Mostrando {filteredQueue.length} de {queue.length} HP
          </span>
        )}
      </div>

      {loading && queue.length === 0 && (
        <LoadingState message="Cargando cola de calidad..." />
      )}

      {error && !loading && <ErrorState message={error} onRetry={onRefresh} />}

      {!loading && !error && filteredQueue.length === 0 && (
        <EmptyState
          message={
            searchTerm
              ? 'No se encontraron HPs que coincidan con la búsqueda.'
              : 'No hay HP pendientes de calidad.'
          }
        />
      )}

      {!loading && !error && filteredQueue.length > 0 && (
        <div className="meca-quality-queue-list" role="list">
          {filteredQueue.map((item) => {
            const isSelected = item.hpId === selectedHpId;
            return (
              <button
                key={item.hpId}
                type="button"
                role="listitem"
                aria-current={isSelected ? 'true' : undefined}
                data-testid={`queue-item-${item.hpId}`}
                className={`meca-quality-queue-item ${
                  isSelected ? 'meca-quality-queue-item--selected' : ''
                }`}
                onClick={() => onSelectHp(item.hpId)}
              >
                <div className="meca-quality-queue-item-top">
                  <span className="meca-quality-queue-item-hp">
                    {item.hpCode}
                  </span>
                  <span className="meca-quality-queue-item-qty">
                    {item.plannedQty}{' '}
                    {item.plannedQty === 1 ? 'unidad' : 'unidades'}
                  </span>
                </div>

                <div className="meca-quality-queue-item-wo">
                  {item.workOrderCode || '—'}
                </div>

                <div className="meca-quality-queue-item-status">
                  <QualityStateBadge state={item.qualityState} />
                  {item.pendingInspectionType === 'REWORK_REINSPECTION' && (
                    <span className="meca-quality-rework-chip">
                      <TriangleAlert size={12} aria-hidden="true" />
                      Reinspección de reproceso
                    </span>
                  )}
                </div>
              </button>
            );
          })}
        </div>
      )}
    </aside>
  );
};
