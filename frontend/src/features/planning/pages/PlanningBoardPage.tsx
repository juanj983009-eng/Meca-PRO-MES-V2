import React, { useCallback, useEffect, useState } from 'react';
import type {
  Plant,
  PlanningQueueItemDto,
  ReadyOperationDto,
  ShiftDto,
  Workstation,
} from '../../../api/types';
import { useAuth } from '../../../context/useAuth';
import { organizationApi } from '../../../api/organization';
import { planningApi } from '../../../api/planningApi';
import { formatApiErrorMessage } from '../../../utils/errorUtils';
import { PlanningHeader } from '../components/PlanningHeader';
import { ReadyBacklogPanel } from '../components/ReadyBacklogPanel';
import { WorkstationQueuePanel } from '../components/WorkstationQueuePanel';
import { ScheduleModal } from '../components/ScheduleModal';
import { RescheduleModal } from '../components/RescheduleModal';
import { CancelScheduleModal } from '../components/CancelScheduleModal';
import { HistoryModal } from '../components/HistoryModal';
import { getTomorrowDateString } from '../planning.types';

export const PlanningBoardPage: React.FC = () => {
  const { activeScope, hasPermission } = useAuth();

  // Permissions
  const canCreate = hasPermission('PROGRAMACION_CREAR');
  const canReschedule = hasPermission('PROGRAMACION_REPROGRAMAR');
  const canCancel = hasPermission('PROGRAMACION_CANCELAR');
  const canPrioritize = hasPermission('COLA_PRIORIZAR');

  // Plants & Organization
  const [plants, setPlants] = useState<Plant[]>([]);
  const [selectedPlantId, setSelectedPlantId] = useState<string>('');
  const [workstations, setWorkstations] = useState<
    (Workstation & { areaName?: string })[]
  >([]);
  const [selectedWorkstationId, setSelectedWorkstationId] =
    useState<string>('');

  // Date & Shifts
  const [selectedDate, setSelectedDate] = useState<string>(
    getTomorrowDateString(),
  );
  const [shifts, setShifts] = useState<ShiftDto[]>([]);
  const [selectedShiftId, setSelectedShiftId] = useState<string>('');

  // Backlog & Queue
  const [readyOperations, setReadyOperations] = useState<ReadyOperationDto[]>(
    [],
  );
  const [queue, setQueue] = useState<PlanningQueueItemDto[]>([]);

  // Loading & Errors
  const [headerLoading, setHeaderLoading] = useState<boolean>(true);
  const [backlogLoading, setBacklogLoading] = useState<boolean>(false);
  const [backlogError, setBacklogError] = useState<string | null>(null);
  const [queueLoading, setQueueLoading] = useState<boolean>(false);
  const [queueError, setQueueError] = useState<string | null>(null);
  const [reordering, setReordering] = useState<boolean>(false);

  // Success Feedback
  const [feedbackMessage, setFeedbackMessage] = useState<string | null>(null);

  // Modal States
  const [scheduleModalOpen, setScheduleModalOpen] = useState<boolean>(false);
  const [selectedOpForSchedule, setSelectedOpForSchedule] =
    useState<ReadyOperationDto | null>(null);

  const [rescheduleModalOpen, setRescheduleModalOpen] =
    useState<boolean>(false);
  const [selectedItemForReschedule, setSelectedItemForReschedule] =
    useState<PlanningQueueItemDto | null>(null);

  const [cancelModalOpen, setCancelModalOpen] = useState<boolean>(false);
  const [selectedItemForCancel, setSelectedItemForCancel] =
    useState<PlanningQueueItemDto | null>(null);

  const [historyModalOpen, setHistoryModalOpen] = useState<boolean>(false);
  const [historyOpId, setHistoryOpId] = useState<string | null>(null);
  const [historyOpCode, setHistoryOpCode] = useState<string>('');

  // 1. Initial Load: Plants
  useEffect(() => {
    let isMounted = true;
    const loadPlants = async () => {
      try {
        const plantList = await organizationApi.getPlants();
        if (!isMounted) return;
        setPlants(plantList);

        // Pre-select plant: if activeScope is PLANT, use that plantId
        if (activeScope?.scopeType === 'PLANT' && activeScope.plantId) {
          setSelectedPlantId(activeScope.plantId);
        } else if (plantList.length > 0) {
          setSelectedPlantId((prev) => prev || plantList[0].id);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setBacklogError(
            formatApiErrorMessage(
              err,
              'Error al cargar plantas para la planificación.',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setHeaderLoading(false);
        }
      }
    };

    void loadPlants();
    return () => {
      isMounted = false;
    };
  }, [activeScope]);

  // 2. When Plant Changes: Load Shifts & Workstations (via Areas)
  useEffect(() => {
    if (!selectedPlantId) {
      return;
    }

    let isMounted = true;

    const loadPlantResources = async () => {
      try {
        const [shiftList, areas] = await Promise.all([
          planningApi.getActiveShifts(selectedPlantId),
          organizationApi.getPlantAreas(selectedPlantId),
        ]);

        if (!isMounted) return;
        setShifts(shiftList);
        if (shiftList.length > 0) {
          setSelectedShiftId((prev) => {
            const exists = shiftList.some((s) => s.id === prev);
            return exists ? prev : shiftList[0].id;
          });
        } else {
          setSelectedShiftId('');
        }

        const workstationResults = await Promise.all(
          areas.map(async (area) => {
            try {
              const wsList = await organizationApi.getAreaWorkstations(area.id);
              return wsList.map((ws) => ({
                ...ws,
                areaName: area.name,
              }));
            } catch {
              return [];
            }
          }),
        );

        if (!isMounted) return;
        const consolidated = workstationResults
          .flat()
          .sort((a, b) => a.code.localeCompare(b.code));

        setWorkstations(consolidated);
        if (consolidated.length > 0) {
          setSelectedWorkstationId((prev) => {
            const exists = consolidated.some((w) => w.id === prev);
            return exists ? prev : consolidated[0].id;
          });
        } else {
          setSelectedWorkstationId('');
        }
      } catch (err: unknown) {
        if (isMounted) {
          setQueueError(
            formatApiErrorMessage(
              err,
              'Error al cargar recursos de la planta.',
            ),
          );
        }
      }
    };

    void loadPlantResources();
    return () => {
      isMounted = false;
    };
  }, [selectedPlantId]);

  // 3. Load Backlog READY operations
  const fetchBacklog = useCallback(async () => {
    if (!selectedPlantId) return;
    setBacklogLoading(true);
    setBacklogError(null);
    try {
      const data = await planningApi.getReadyOperations(selectedPlantId);
      setReadyOperations(data);
    } catch (err: unknown) {
      setBacklogError(
        formatApiErrorMessage(
          err,
          'No se pudieron cargar las operaciones listas para programar.',
        ),
      );
    } finally {
      setBacklogLoading(false);
    }
  }, [selectedPlantId]);

  // 4. Load Active Queue
  const fetchQueue = useCallback(async () => {
    if (!selectedWorkstationId || !selectedDate || !selectedShiftId) {
      setQueue([]);
      return;
    }
    setQueueLoading(true);
    setQueueError(null);
    try {
      const data = await planningApi.getAdministrativeQueue(
        selectedWorkstationId,
        selectedDate,
        selectedShiftId,
      );
      setQueue(data);
    } catch (err: unknown) {
      setQueueError(
        formatApiErrorMessage(
          err,
          'No se pudo cargar la cola activa de la estación.',
        ),
      );
    } finally {
      setQueueLoading(false);
    }
  }, [selectedWorkstationId, selectedDate, selectedShiftId]);

  // Initial Backlog load on plant change
  useEffect(() => {
    if (!selectedPlantId) return;
    let isMounted = true;
    const loadBacklog = async () => {
      try {
        const data = await planningApi.getReadyOperations(selectedPlantId);
        if (isMounted) {
          setReadyOperations(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setBacklogError(
            formatApiErrorMessage(
              err,
              'No se pudieron cargar las operaciones listas para programar.',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setBacklogLoading(false);
        }
      }
    };
    void loadBacklog();
    return () => {
      isMounted = false;
    };
  }, [selectedPlantId]);

  // Initial Queue load on workstation, date, or shift change
  useEffect(() => {
    if (!selectedWorkstationId || !selectedDate || !selectedShiftId) {
      return;
    }
    let isMounted = true;
    const loadQueue = async () => {
      try {
        const data = await planningApi.getAdministrativeQueue(
          selectedWorkstationId,
          selectedDate,
          selectedShiftId,
        );
        if (isMounted) {
          setQueue(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setQueueError(
            formatApiErrorMessage(
              err,
              'No se pudo cargar la cola activa de la estación.',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setQueueLoading(false);
        }
      }
    };
    void loadQueue();
    return () => {
      isMounted = false;
    };
  }, [selectedWorkstationId, selectedDate, selectedShiftId]);

  // Refresh All
  const handleRefreshAll = () => {
    void fetchBacklog();
    void fetchQueue();
  };

  // Reorder Handler: Non-optimistic, sends full permutation array
  const handleReorder = async (newQueue: PlanningQueueItemDto[]) => {
    if (!selectedWorkstationId || !selectedDate || !selectedShiftId) return;

    setReordering(true);
    setQueueError(null);

    const orderedScheduleIds = newQueue.map((item) => item.scheduleId);

    try {
      await planningApi.reorderQueue(selectedWorkstationId, {
        scheduledDate: selectedDate,
        shiftId: selectedShiftId,
        orderedScheduleIds,
      });
      // Refresh official queue from backend
      await fetchQueue();
      setFeedbackMessage('Cola reordenada correctamente.');
    } catch (err: unknown) {
      setQueueError(
        formatApiErrorMessage(
          err,
          'No se pudo guardar el nuevo orden de la cola.',
        ),
      );
      // Reload queue to guarantee consistent state
      void fetchQueue();
    } finally {
      setReordering(false);
    }
  };

  const handleMoveUp = (index: number) => {
    if (index <= 0 || reordering) return;
    const nextQueue = [...queue];
    const temp = nextQueue[index - 1];
    nextQueue[index - 1] = nextQueue[index];
    nextQueue[index] = temp;
    void handleReorder(nextQueue);
  };

  const handleMoveDown = (index: number) => {
    if (index >= queue.length - 1 || reordering) return;
    const nextQueue = [...queue];
    const temp = nextQueue[index + 1];
    nextQueue[index + 1] = nextQueue[index];
    nextQueue[index] = temp;
    void handleReorder(nextQueue);
  };

  // Modals Actions
  const handleOpenSchedule = (op: ReadyOperationDto) => {
    setSelectedOpForSchedule(op);
    setScheduleModalOpen(true);
  };

  const handleOpenReschedule = (item: PlanningQueueItemDto) => {
    setSelectedItemForReschedule(item);
    setRescheduleModalOpen(true);
  };

  const handleOpenCancel = (item: PlanningQueueItemDto) => {
    setSelectedItemForCancel(item);
    setCancelModalOpen(true);
  };

  const handleOpenHistory = (operationId: string, operationCode: string) => {
    setHistoryOpId(operationId);
    setHistoryOpCode(operationCode);
    setHistoryModalOpen(true);
  };

  const handleMutationSuccess = (message: string) => {
    setFeedbackMessage(message);
    void fetchBacklog();
    void fetchQueue();
  };

  // Auto-dismiss feedback message after 5 seconds
  useEffect(() => {
    if (feedbackMessage) {
      const timer = setTimeout(() => {
        setFeedbackMessage(null);
      }, 5000);
      return () => clearTimeout(timer);
    }
  }, [feedbackMessage]);

  return (
    <div data-testid="planning-board-page" className="meca-planning-page">
      {/* Header */}
      <PlanningHeader
        plants={plants}
        selectedPlantId={selectedPlantId}
        onPlantChange={(pid) => setSelectedPlantId(pid)}
        selectedDate={selectedDate}
        onDateChange={(d) => setSelectedDate(d)}
        shifts={shifts}
        selectedShiftId={selectedShiftId}
        onShiftChange={(sid) => setSelectedShiftId(sid)}
        onRefresh={handleRefreshAll}
        loading={headerLoading}
      />

      {/* Success Notification Banner */}
      {feedbackMessage && (
        <div
          role="status"
          data-testid="planning-feedback-banner"
          className="meca-planning-feedback"
        >
          <span>✓ {feedbackMessage}</span>
          <button
            type="button"
            onClick={() => setFeedbackMessage(null)}
            className="meca-planning-feedback-close"
            aria-label="Cerrar notificación"
          >
            ✕
          </button>
        </div>
      )}

      {/* Dual Panel Board Layout: 45% / 55% */}
      <div data-testid="planning-board-panels" className="meca-planning-grid">
        {/* Left: Backlog READY */}
        <ReadyBacklogPanel
          operations={readyOperations}
          loading={backlogLoading}
          error={backlogError}
          canCreate={canCreate}
          onSchedule={handleOpenSchedule}
          onViewHistory={handleOpenHistory}
          onRetry={fetchBacklog}
        />

        {/* Right: Workstation Queue */}
        <WorkstationQueuePanel
          workstations={workstations}
          selectedWorkstationId={selectedWorkstationId}
          onWorkstationChange={(wsId) => setSelectedWorkstationId(wsId)}
          selectedDate={selectedDate}
          selectedShiftLabel={
            shifts.find((s) => s.id === selectedShiftId)?.name
          }
          queue={queue}
          loading={queueLoading}
          error={queueError}
          reordering={reordering}
          canPrioritize={canPrioritize}
          canReschedule={canReschedule}
          canCancel={canCancel}
          onMoveUp={handleMoveUp}
          onMoveDown={handleMoveDown}
          onReschedule={handleOpenReschedule}
          onCancelSchedule={handleOpenCancel}
          onViewHistory={handleOpenHistory}
          onRetry={fetchQueue}
        />
      </div>

      {/* Schedule Modal */}
      {scheduleModalOpen && (
        <ScheduleModal
          isOpen={scheduleModalOpen}
          onClose={() => {
            setScheduleModalOpen(false);
            setSelectedOpForSchedule(null);
          }}
          operation={selectedOpForSchedule}
          workstations={workstations}
          shifts={shifts}
          defaultDate={selectedDate}
          defaultWorkstationId={selectedWorkstationId}
          defaultShiftId={selectedShiftId}
          onSuccess={handleMutationSuccess}
        />
      )}

      {/* Reschedule Modal */}
      {rescheduleModalOpen && (
        <RescheduleModal
          isOpen={rescheduleModalOpen}
          onClose={() => {
            setRescheduleModalOpen(false);
            setSelectedItemForReschedule(null);
          }}
          item={selectedItemForReschedule}
          workstations={workstations}
          shifts={shifts}
          onSuccess={handleMutationSuccess}
        />
      )}

      {/* Cancel Schedule Modal */}
      {cancelModalOpen && (
        <CancelScheduleModal
          isOpen={cancelModalOpen}
          onClose={() => {
            setCancelModalOpen(false);
            setSelectedItemForCancel(null);
          }}
          item={selectedItemForCancel}
          onSuccess={handleMutationSuccess}
        />
      )}

      {/* History Modal */}
      {historyModalOpen && (
        <HistoryModal
          isOpen={historyModalOpen}
          onClose={() => {
            setHistoryModalOpen(false);
            setHistoryOpId(null);
            setHistoryOpCode('');
          }}
          operationId={historyOpId}
          operationCode={historyOpCode}
        />
      )}
    </div>
  );
};
