import React, { useCallback, useEffect, useState } from 'react';
import { Lock } from 'lucide-react';
import { useAuth } from '../../../context/useAuth';
import { qualityApi } from '../../../api/qualityApi';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import type {
  HpQualitySummary,
  QualityInspectionDetail,
  QualityInspectionHistoryItem,
  QualityQueueItem,
} from '../quality.types';
import { QualityQueuePanel } from '../components/QualityQueuePanel';
import { HpQualitySummaryCard } from '../components/HpQualitySummaryCard';
import { ActiveInspectionPanel } from '../components/ActiveInspectionPanel';
import { NonConformitiesPanel } from '../components/NonConformitiesPanel';
import { InspectionHistoryPanel } from '../components/InspectionHistoryPanel';
import { InspectionDetailModal } from '../components/InspectionDetailModal';
import { LoadingState } from '../../../components/common/LoadingState';
import { ErrorState } from '../../../components/common/ErrorState';

export const QualityWorkspacePage: React.FC = () => {
  const { user, activeScope, hasPermission } = useAuth();

  // Permission flags
  const canInspect = hasPermission('CALIDAD_INSPECCIONAR');
  const canRelease = hasPermission('CALIDAD_LIBERAR');
  const canCreateNc = hasPermission('NC_CREAR');
  const canDisposeNc = hasPermission('NC_DISPONER');

  // Check if user has only AREA scope
  const isAreaOnlyUser =
    user?.scopes &&
    user.scopes.length > 0 &&
    user.scopes.every((s) => s.scopeType === 'AREA');

  // State
  const [queue, setQueue] = useState<QualityQueueItem[]>([]);
  const [selectedHpId, setSelectedHpId] = useState<string | null>(null);
  const [summary, setSummary] = useState<HpQualitySummary | null>(null);
  const [activeInspection, setActiveInspection] =
    useState<QualityInspectionDetail | null>(null);
  const [latestCompletedInspection, setLatestCompletedInspection] =
    useState<QualityInspectionDetail | null>(null);
  const [history, setHistory] = useState<QualityInspectionHistoryItem[]>([]);

  // Loading & Errors
  const [queueLoading, setQueueLoading] = useState<boolean>(true);
  const [queueError, setQueueError] = useState<string | null>(null);
  const [detailLoading, setDetailLoading] = useState<boolean>(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  // History Detail Modal
  const [detailModalInspection, setDetailModalInspection] =
    useState<QualityInspectionDetail | null>(null);

  // Plant Id resolution from activeScope
  const plantId =
    activeScope?.scopeType === 'PLANT'
      ? activeScope.plantId || undefined
      : undefined;

  // 1. Fetch Queue
  const fetchQueue = useCallback(async () => {
    setQueueLoading(true);
    setQueueError(null);
    try {
      const data = await qualityApi.getQueue(plantId);
      setQueue(data);
      if (data.length > 0) {
        setSelectedHpId((prev) => {
          const exists = data.some((item) => item.hpId === prev);
          return exists ? prev : data[0].hpId;
        });
      } else {
        setSelectedHpId(null);
      }
    } catch (err: unknown) {
      setQueueError(
        formatApiErrorMessage(
          err,
          'Error al cargar la cola de inspecciones de calidad.',
        ),
      );
    } finally {
      setQueueLoading(false);
    }
  }, [plantId]);

  useEffect(() => {
    if (!isAreaOnlyUser) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      void fetchQueue();
    }
  }, [fetchQueue, isAreaOnlyUser]);

  // 2. Fetch HP Details (Summary, Active Inspection, History, Latest Completed)
  const fetchHpDetails = useCallback(async (hpId: string) => {
    setDetailLoading(true);
    setDetailError(null);
    try {
      const [sum, active, hist] = await Promise.all([
        qualityApi.getSummary(hpId),
        qualityApi.getActiveInspection(hpId),
        qualityApi.getHistory(hpId),
      ]);

      setSummary(sum);
      setActiveInspection(active);
      setHistory(hist);

      // If there is an active inspection, it may have NCs or measurements
      if (active) {
        setLatestCompletedInspection(null);
      } else if (hist.length > 0) {
        // Fetch full details of latest completed inspection for NCs & Release
        try {
          const latestDetail = await qualityApi.getInspection(hist[0].id);
          setLatestCompletedInspection(latestDetail);
        } catch {
          setLatestCompletedInspection(null);
        }
      } else {
        setLatestCompletedInspection(null);
      }
    } catch (err: unknown) {
      setDetailError(
        formatApiErrorMessage(
          err,
          'Error al cargar los detalles de calidad de la HP.',
        ),
      );
    } finally {
      setDetailLoading(false);
    }
  }, []);

  useEffect(() => {
    if (selectedHpId && !isAreaOnlyUser) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      void fetchHpDetails(selectedHpId);
    } else {
      setSummary(null);
      setActiveInspection(null);
      setHistory([]);
      setLatestCompletedInspection(null);
    }
  }, [selectedHpId, fetchHpDetails, isAreaOnlyUser]);

  // Refresh current selection and queue
  const handleRefreshAll = useCallback(() => {
    void fetchQueue();
    if (selectedHpId) {
      void fetchHpDetails(selectedHpId);
    }
  }, [fetchQueue, fetchHpDetails, selectedHpId]);

  // View historical inspection in modal
  const handleViewHistoricalInspection = async (inspectionId: string) => {
    try {
      const detail = await qualityApi.getInspection(inspectionId);
      setDetailModalInspection(detail);
    } catch (err: unknown) {
      setDetailError(
        formatApiErrorMessage(
          err,
          'Error al cargar el detalle de la inspección histórica.',
        ),
      );
    }
  };

  if (isAreaOnlyUser) {
    return (
      <div
        className="meca-quality-area-denied"
        data-testid="quality-area-denied"
      >
        <h2>Acceso Restringido en Scope de Área</h2>
        <p>
          La gestión de calidad opera a nivel de planta o compañía. Su usuario
          posee únicamente alcance de área local.
        </p>
      </div>
    );
  }

  return (
    <div className="meca-quality-workspace" data-testid="quality-workspace">
      {/* Header */}
      <header className="meca-quality-header">
        <div className="meca-quality-header-copy">
          <p className="meca-quality-eyebrow">
            <span className="meca-quality-eyebrow-dot" aria-hidden="true" />
            CONTROL DE CALIDAD
          </p>
          <h1 className="meca-quality-title">Calidad</h1>
          <p className="meca-quality-subtitle">
            Gestión de inspecciones, no conformidades y liberación de producto
          </p>
        </div>

        {/* Read-Only Banner if user lacks mutation permissions */}
        {!canInspect && !canRelease && !canCreateNc && !canDisposeNc && (
          <span
            className="meca-quality-readonly-pill"
            data-testid="quality-readonly-indicator"
          >
            <Lock size={13} strokeWidth={2.2} aria-hidden="true" />
            <span>Modo solo lectura</span>
          </span>
        )}
      </header>

      {/* Master-Detail Layout */}
      <div className="meca-quality-layout">
        {/* Left: Queue Panel */}
        <QualityQueuePanel
          queue={queue}
          selectedHpId={selectedHpId}
          onSelectHp={setSelectedHpId}
          loading={queueLoading}
          error={queueError}
          onRefresh={fetchQueue}
        />

        {/* Right: Selected HP Detail */}
        <main
          className="meca-quality-detail-column"
          aria-label="Detalle de HP seleccionada"
        >
          {detailLoading && !summary && (
            <LoadingState message="Cargando detalles de calidad..." />
          )}

          {detailError && (
            <ErrorState message={detailError} onRetry={handleRefreshAll} />
          )}

          {!selectedHpId && !queueLoading && (
            <div className="meca-quality-card meca-quality-card--empty-placeholder">
              <p style={{ margin: 0 }}>
                Seleccione una HP de la cola izquierda para gestionar su
                calidad.
              </p>
            </div>
          )}

          {selectedHpId && summary && (
            <>
              {/* 1. HP Quality Summary Card */}
              <HpQualitySummaryCard summary={summary} />

              {/* 2. Active Inspection & Inspection History Side-by-Side on Desktop */}
              <div className="meca-quality-detail-pair">
                <ActiveInspectionPanel
                  hpId={selectedHpId}
                  summary={summary}
                  activeInspection={activeInspection}
                  canInspect={canInspect}
                  onInspectionStarted={handleRefreshAll}
                  onInspectionCompleted={handleRefreshAll}
                />

                <InspectionHistoryPanel
                  history={history}
                  onSelectInspection={handleViewHistoricalInspection}
                  loading={detailLoading}
                />
              </div>

              {/* 3. NonConformities & Release Actions Full-Width Below */}
              {latestCompletedInspection && (
                <NonConformitiesPanel
                  inspection={latestCompletedInspection}
                  hpCode={summary.hpCode}
                  canCreateNc={canCreateNc}
                  canDisposeNc={canDisposeNc}
                  canRelease={canRelease}
                  onRefresh={handleRefreshAll}
                />
              )}
            </>
          )}
        </main>
      </div>

      {/* Historical Inspection Detail Modal */}
      {detailModalInspection && (
        <InspectionDetailModal
          isOpen={Boolean(detailModalInspection)}
          onClose={() => setDetailModalInspection(null)}
          inspection={detailModalInspection}
        />
      )}
    </div>
  );
};
