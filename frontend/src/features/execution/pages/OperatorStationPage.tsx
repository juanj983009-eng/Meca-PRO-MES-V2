import React, { useCallback, useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { useAuth } from '../../../context/useAuth';
import { useDeviceCredential } from '../context/useDeviceCredential';
import { executionApi } from '../../../api/executionApi';
import { downtimeApi } from '../../../api/downtimeApi';
import { ApiError } from '../../../api/types';
import {
  loadStationData,
  mapExecutionError,
  toActiveExecutionViewModel,
} from '../services/executionService';
import type {
  DeviceContextResponse,
  ExecutionQueueItemResponse,
  EnrichedActiveExecution,
  DowntimeEvent,
  DowntimeReason,
  ActiveDowntimeStatus,
} from '../execution.types';
import { OperatorStationHeader } from '../components/OperatorStationHeader';
import { ActiveExecutionCard } from '../components/ActiveExecutionCard';
import { ExecutionQueuePanel } from '../components/ExecutionQueuePanel';
import { StartExecutionModal } from '../components/StartExecutionModal';
import { CompleteExecutionModal } from '../components/CompleteExecutionModal';
import { StartDowntimeModal } from '../components/StartDowntimeModal';
import { ReportFailureModal } from '../../maintenance/components/ReportFailureModal';
import {
  UnconfiguredTerminalState,
  OperatorAccessDeniedState,
} from '../components/OperatorStationState';
import { ErrorState } from '../../../components/common/ErrorState';

export const OperatorStationPage: React.FC = () => {
  const { hasPermission } = useAuth();
  const { deviceToken, isConfigured } = useDeviceCredential();

  const canViewExecution = hasPermission('EJECUCION_VER');
  const canStartExecution = hasPermission('EJECUCION_INICIAR');
  const canFinalizeExecution = hasPermission('EJECUCION_FINALIZAR');

  const canViewDowntime = hasPermission('PARADA_VER');
  const canStartDowntime = hasPermission('PARADA_INICIAR');
  const canEndDowntime = hasPermission('PARADA_FINALIZAR');
  const canReportFailure = hasPermission('MANTENIMIENTO_REPORTAR');

  const [loading, setLoading] = useState<boolean>(true);
  const [refreshing, setRefreshing] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [deviceContext, setDeviceContext] =
    useState<DeviceContextResponse | null>(null);
  const [activeExecution, setActiveExecution] =
    useState<EnrichedActiveExecution | null>(null);
  const [executionQueue, setExecutionQueue] = useState<
    ExecutionQueueItemResponse[]
  >([]);

  // Downtime State & Tri-State Recovery
  const [activeDowntimeStatus, setActiveDowntimeStatus] =
    useState<ActiveDowntimeStatus>('NONE');
  const [activeDowntime, setActiveDowntime] = useState<DowntimeEvent | null>(
    null,
  );
  const [activeDowntimeError, setActiveDowntimeError] = useState<string | null>(
    null,
  );
  const [downtimeHistory, setDowntimeHistory] = useState<DowntimeEvent[]>([]);
  const [downtimeHistoryError, setDowntimeHistoryError] = useState<
    string | null
  >(null);
  const [downtimeReasons, setDowntimeReasons] = useState<DowntimeReason[]>([]);
  const [loadingReasons, setLoadingReasons] = useState<boolean>(false);
  const [reasonsError, setReasonsError] = useState<string | null>(null);

  // Start Modal State
  const [startModalItem, setStartModalItem] =
    useState<ExecutionQueueItemResponse | null>(null);
  const [isSubmittingStart, setIsSubmittingStart] = useState<boolean>(false);
  const [startError, setStartError] = useState<string | null>(null);

  // Complete Modal State
  const [isCompleteModalOpen, setIsCompleteModalOpen] =
    useState<boolean>(false);
  const [isSubmittingComplete, setIsSubmittingComplete] =
    useState<boolean>(false);
  const [completeError, setCompleteError] = useState<string | null>(null);

  // Start Downtime Modal State
  const [isStartDowntimeModalOpen, setIsStartDowntimeModalOpen] =
    useState<boolean>(false);
  const [isSubmittingStartDowntime, setIsSubmittingStartDowntime] =
    useState<boolean>(false);
  const [startDowntimeError, setStartDowntimeError] = useState<string | null>(
    null,
  );

  // End Downtime State
  const [isSubmittingEndDowntime, setIsSubmittingEndDowntime] =
    useState<boolean>(false);

  // Report Failure Modal State
  const [isReportFailureModalOpen, setIsReportFailureModalOpen] =
    useState<boolean>(false);

  // Initial Load Effect
  useEffect(() => {
    let isMounted = true;

    const run = async () => {
      if (!deviceToken || !canViewExecution) {
        if (isMounted) setLoading(false);
        return;
      }

      if (isMounted) {
        setLoading(true);
        setError(null);
      }

      try {
        const [data, reasons] = await Promise.all([
          loadStationData(deviceToken, { canViewDowntime }),
          canViewDowntime
            ? downtimeApi.getDowntimeReasons().catch(() => null)
            : Promise.resolve(null),
        ]);
        if (!isMounted) return;
        setDeviceContext(data.deviceContext);
        setActiveExecution(data.activeExecution);
        setExecutionQueue(data.executionQueue);
        setActiveDowntimeStatus(data.activeDowntimeStatus);
        setActiveDowntime(data.activeDowntime);
        setActiveDowntimeError(data.activeDowntimeError);
        setDowntimeHistory(data.downtimeHistory);
        setDowntimeHistoryError(data.downtimeHistoryError);
        if (reasons !== null) {
          setDowntimeReasons(reasons);
          setReasonsError(null);
        } else if (canViewDowntime) {
          setReasonsError('No se pudieron cargar los motivos de parada.');
        }
      } catch (err: unknown) {
        if (!isMounted) return;
        setError(mapExecutionError(err));
      } finally {
        if (isMounted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    };

    void run();
    return () => {
      isMounted = false;
    };
  }, [deviceToken, canViewExecution, canViewDowntime]);

  // Load / Refresh Data Callback for user interactions
  const fetchData = useCallback(
    async (isSilentRefresh: boolean = false) => {
      if (!deviceToken || !canViewExecution) {
        setLoading(false);
        return;
      }

      if (!isSilentRefresh) {
        setLoading(true);
      } else {
        setRefreshing(true);
      }
      setError(null);

      try {
        const [data, reasons] = await Promise.all([
          loadStationData(deviceToken, { canViewDowntime }),
          canViewDowntime && downtimeReasons.length === 0
            ? downtimeApi.getDowntimeReasons().catch(() => null)
            : Promise.resolve(
                downtimeReasons.length > 0 ? downtimeReasons : null,
              ),
        ]);
        setDeviceContext(data.deviceContext);
        setActiveExecution(data.activeExecution);
        setExecutionQueue(data.executionQueue);
        setActiveDowntimeStatus(data.activeDowntimeStatus);
        setActiveDowntime(data.activeDowntime);
        setActiveDowntimeError(data.activeDowntimeError);
        setDowntimeHistory(data.downtimeHistory);
        setDowntimeHistoryError(data.downtimeHistoryError);
        if (reasons !== null) {
          setDowntimeReasons(reasons);
          setReasonsError(null);
        } else if (canViewDowntime && downtimeReasons.length === 0) {
          setReasonsError('No se pudieron cargar los motivos de parada.');
        }
      } catch (err: unknown) {
        setError(mapExecutionError(err));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [deviceToken, canViewExecution, canViewDowntime, downtimeReasons],
  );

  // Fetch Downtime Reasons (catalog)
  const fetchReasons = useCallback(async () => {
    if (!canViewDowntime || downtimeReasons.length > 0) return;
    setLoadingReasons(true);
    setReasonsError(null);
    try {
      const reasons = await downtimeApi.getDowntimeReasons();
      setDowntimeReasons(reasons);
    } catch {
      setReasonsError('No se pudieron cargar los motivos de parada.');
    } finally {
      setLoadingReasons(false);
    }
  }, [canViewDowntime, downtimeReasons.length]);

  // Handle Feedback Timeout
  useEffect(() => {
    if (feedback) {
      const timer = setTimeout(() => setFeedback(null), 4000);
      return () => clearTimeout(timer);
    }
  }, [feedback]);

  // Local Permission Gate
  if (!canViewExecution) {
    return <OperatorAccessDeniedState />;
  }

  // Device Token / Terminal Configuration Gate
  if (!isConfigured || !deviceToken) {
    return <UnconfiguredTerminalState />;
  }

  // Loading State
  if (loading) {
    return (
      <div
        data-testid="station-loading"
        className="meca-operator-page meca-op-loading-page"
        role="status"
        aria-live="polite"
        aria-busy="true"
      >
        <div className="meca-op-loading-banner">
          <span className="meca-op-loading-icon" aria-hidden="true">
            <Loader2 size={18} className="meca-op-loading-spinner" />
          </span>
          <div className="meca-op-loading-copy">
            <p className="meca-op-loading-title">
              Cargando puesto de trabajo del operario...
            </p>
            <p className="meca-op-loading-sub">
              Consultando contexto de terminal, ejecución en curso y cola
              autorizada.
            </p>
          </div>
        </div>

        <div className="meca-op-loading-header-skel" aria-hidden="true">
          <div className="meca-op-skel-bar meca-op-skel-bar--lg" />
          <div className="meca-op-skel-bar meca-op-skel-bar--md" />
          <div className="meca-op-skel-bar meca-op-skel-bar--sm" />
        </div>

        <div className="meca-op-loading-grid" aria-hidden="true">
          <div className="meca-op-loading-card">
            <div className="meca-op-skel-bar meca-op-skel-bar--lg" />
            <div className="meca-op-skel-box" />
            <div className="meca-op-skel-bar meca-op-skel-bar--md" />
            <div className="meca-op-skel-bar meca-op-skel-bar--sm" />
          </div>
          <div className="meca-op-loading-card">
            <div className="meca-op-skel-bar meca-op-skel-bar--lg" />
            <div className="meca-op-skel-box" />
            <div className="meca-op-skel-box" />
          </div>
        </div>
      </div>
    );
  }

  // Error State
  if (error && !deviceContext) {
    return (
      <div className="meca-operator-page meca-op-loading-page">
        <ErrorState
          title="Error al cargar el puesto de trabajo"
          message={error}
          onRetry={() => fetchData()}
        />
      </div>
    );
  }

  // Terminal unconfigured on backend
  if (deviceContext && !deviceContext.configured) {
    return (
      <UnconfiguredTerminalState message={deviceContext.message ?? undefined} />
    );
  }

  // --- Handlers: Start Flow ---
  const handleOpenStartModal = (item: ExecutionQueueItemResponse) => {
    setStartModalItem(item);
    setStartError(null);
  };

  const handleCloseStartModal = () => {
    if (!isSubmittingStart) {
      setStartModalItem(null);
      setStartError(null);
    }
  };

  const handleConfirmStart = async () => {
    if (!startModalItem || !deviceToken || isSubmittingStart) return;

    setIsSubmittingStart(true);
    setStartError(null);

    try {
      const response = await executionApi.startExecution(
        startModalItem.scheduleId,
        deviceToken,
      );
      const activeVm = toActiveExecutionViewModel(response, {
        operationType: startModalItem.operationType,
        unitOfMeasure: startModalItem.unitOfMeasure,
      });
      setActiveExecution(activeVm);
      setActiveDowntimeStatus('NONE');
      setActiveDowntime(null);
      setActiveDowntimeError(null);
      setDowntimeHistory([]);
      setDowntimeHistoryError(null);
      setStartModalItem(null);
      setFeedback('Operación iniciada correctamente.');
      await fetchData(true);
    } catch (err: unknown) {
      setStartError(mapExecutionError(err));
    } finally {
      setIsSubmittingStart(false);
    }
  };

  // --- Handlers: Complete Flow ---
  const handleOpenCompleteModal = () => {
    setIsCompleteModalOpen(true);
    setCompleteError(null);
  };

  const handleCloseCompleteModal = () => {
    if (!isSubmittingComplete) {
      setIsCompleteModalOpen(false);
      setCompleteError(null);
    }
  };

  const handleConfirmComplete = async (processedQty: number) => {
    if (!activeExecution || !deviceToken || isSubmittingComplete) return;

    setIsSubmittingComplete(true);
    setCompleteError(null);

    try {
      await executionApi.completeExecution(
        activeExecution.id,
        processedQty,
        deviceToken,
      );
      setIsCompleteModalOpen(false);
      setActiveExecution(null);
      setActiveDowntimeStatus('NONE');
      setActiveDowntime(null);
      setActiveDowntimeError(null);
      setDowntimeHistory([]);
      setDowntimeHistoryError(null);
      setFeedback('Operación finalizada correctamente.');
      await fetchData(true);
    } catch (err: unknown) {
      setCompleteError(mapExecutionError(err));
    } finally {
      setIsSubmittingComplete(false);
    }
  };

  // --- Handlers: Downtime Start Flow ---
  const handleOpenStartDowntimeModal = () => {
    setIsStartDowntimeModalOpen(true);
    setStartDowntimeError(null);
    void fetchReasons();
  };

  const handleCloseStartDowntimeModal = () => {
    if (!isSubmittingStartDowntime) {
      setIsStartDowntimeModalOpen(false);
      setStartDowntimeError(null);
    }
  };

  const handleConfirmStartDowntime = async (
    reasonId: string,
    note?: string,
  ) => {
    if (!activeExecution || !deviceToken || isSubmittingStartDowntime) return;

    setIsSubmittingStartDowntime(true);
    setStartDowntimeError(null);

    try {
      const event = await downtimeApi.startDowntime(
        activeExecution.id,
        { reasonId, note },
        deviceToken,
      );
      setActiveDowntimeStatus('ACTIVE');
      setActiveDowntime(event);
      setActiveDowntimeError(null);
      setIsStartDowntimeModalOpen(false);
      setFeedback('Parada de producción iniciada.');
      await fetchData(true);
    } catch (err: unknown) {
      setStartDowntimeError(mapExecutionError(err));
      if (err instanceof ApiError && err.status === 409) {
        // Recover state on conflict
        await fetchData(true);
      }
    } finally {
      setIsSubmittingStartDowntime(false);
    }
  };

  // --- Handlers: Downtime End Flow ---
  const handleEndDowntime = async () => {
    if (!activeDowntime || !deviceToken || isSubmittingEndDowntime) return;

    setIsSubmittingEndDowntime(true);

    try {
      await downtimeApi.endDowntime(activeDowntime.id, deviceToken);
      setActiveDowntimeStatus('NONE');
      setActiveDowntime(null);
      setActiveDowntimeError(null);
      setFeedback('Producción reanudada.');
      await fetchData(true);
    } catch (err: unknown) {
      setError(mapExecutionError(err));
      if (err instanceof ApiError && err.status === 409) {
        // Recover state on conflict
        await fetchData(true);
      }
    } finally {
      setIsSubmittingEndDowntime(false);
    }
  };

  return (
    <div data-testid="operator-station-page" className="meca-operator-page">
      {/* Physical Context Header */}
      {deviceContext && (
        <OperatorStationHeader
          context={deviceContext}
          onRefresh={() => fetchData(true)}
          refreshing={refreshing}
          canReportFailure={canReportFailure}
          onOpenReportFailure={() => setIsReportFailureModalOpen(true)}
        />
      )}

      {/* Temporary Feedback Banner */}
      {feedback && (
        <div
          data-testid="station-feedback-banner"
          role="status"
          className="meca-station-feedback"
        >
          ✓ {feedback}
        </div>
      )}

      {/* Global Error Alert (for background refresh failures) */}
      {error && (
        <div
          data-testid="station-error-banner"
          role="alert"
          className="meca-station-error"
        >
          {error}
        </div>
      )}

      {/* Active Execution (Dominant Card First) */}
      {activeExecution && (
        <ActiveExecutionCard
          execution={activeExecution}
          canFinalizeExecution={canFinalizeExecution}
          canStartDowntime={canStartDowntime}
          canEndDowntime={canEndDowntime}
          canViewDowntime={canViewDowntime}
          activeDowntimeStatus={activeDowntimeStatus}
          activeDowntime={activeDowntime}
          activeDowntimeError={activeDowntimeError}
          downtimeHistory={downtimeHistory}
          downtimeHistoryError={downtimeHistoryError}
          onOpenComplete={handleOpenCompleteModal}
          onOpenStartDowntime={handleOpenStartDowntimeModal}
          onEndDowntime={handleEndDowntime}
          isSubmittingEndDowntime={isSubmittingEndDowntime}
          disabled={
            isSubmittingComplete || isSubmittingEndDowntime || refreshing
          }
        />
      )}

      {/* Execution Queue Panel */}
      <ExecutionQueuePanel
        items={executionQueue}
        canStart={canStartExecution}
        hasActiveExecution={Boolean(activeExecution)}
        onStart={handleOpenStartModal}
        disabled={isSubmittingStart || refreshing}
      />

      {/* Execution Modals */}
      <StartExecutionModal
        isOpen={Boolean(startModalItem)}
        item={startModalItem}
        onClose={handleCloseStartModal}
        onConfirm={handleConfirmStart}
        isSubmitting={isSubmittingStart}
        errorMessage={startError}
      />

      <CompleteExecutionModal
        isOpen={isCompleteModalOpen}
        execution={activeExecution}
        onClose={handleCloseCompleteModal}
        onConfirm={handleConfirmComplete}
        isSubmitting={isSubmittingComplete}
        errorMessage={completeError}
      />

      {/* Downtime Modal */}
      <StartDowntimeModal
        isOpen={isStartDowntimeModalOpen}
        reasons={downtimeReasons}
        loadingReasons={loadingReasons}
        reasonsError={reasonsError}
        onClose={handleCloseStartDowntimeModal}
        onConfirm={handleConfirmStartDowntime}
        isSubmitting={isSubmittingStartDowntime}
        errorMessage={startDowntimeError}
      />

      {/* Maintenance Failure Report Modal */}
      <ReportFailureModal
        isOpen={isReportFailureModalOpen}
        onClose={() => setIsReportFailureModalOpen(false)}
        onSuccess={(created) => {
          setFeedback(`Falla ${created.code} reportada a Mantenimiento.`);
          void fetchData(true);
        }}
        lockedMachine={
          deviceContext?.currentMachine
            ? {
                id: deviceContext.currentMachine.id,
                code: deviceContext.currentMachine.code,
                name: deviceContext.currentMachine.name,
              }
            : null
        }
        plantId={deviceContext?.plant?.id || null}
        workstationLabel={
          deviceContext?.workstation
            ? `${deviceContext.workstation.code} — ${deviceContext.workstation.name}`
            : null
        }
        operationExecutionId={activeExecution?.executionId || null}
        downtimeEventId={activeDowntime?.id || null}
      />
    </div>
  );
};
