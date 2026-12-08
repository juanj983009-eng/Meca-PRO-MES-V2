import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../../context/useAuth';
import { formatScopeLabel } from '../../../utils/scope';
import { organizationApi } from '../../../api/organization';
import { warehouseApi } from '../../../api/warehouseApi';
import { sigApi } from '../../../api/sigApi';
import type {
  Area,
  Item,
  Plant,
  SigCorrectiveAction,
  SigEvent,
  SigPpeAssignment,
  SigPpeDefinition,
  SigRiskAssessment,
  SigRiskAssessmentItem,
  SigWasteRecord,
  SigWasteType,
  StorageLocation,
} from '../../../api/types';
import type { SigTab } from '../sig.types';

// Components
import { SigHeader } from '../components/SigHeader';
import { EventsTab } from '../components/EventsTab';
import { ActionsTab } from '../components/ActionsTab';
import { IpercTab } from '../components/IpercTab';
import { PpeTab, type PpeDetailSelection } from '../components/PpeTab';
import { PpeDetailModal } from '../components/PpeDetailModal';
import { WasteTab } from '../components/WasteTab';

// Modals
import { CreateEventModal } from '../components/CreateEventModal';
import { EventDetailModal } from '../components/EventDetailModal';
import { DismissEventModal } from '../components/DismissEventModal';
import { CloseEventModal } from '../components/CloseEventModal';
import { RequireActionsModal } from '../components/RequireActionsModal';
import { CreateActionModal } from '../components/CreateActionModal';
import { CompleteActionModal } from '../components/CompleteActionModal';
import { VerifyActionModal } from '../components/VerifyActionModal';
import { CancelActionModal } from '../components/CancelActionModal';
import { CreateRiskAssessmentModal } from '../components/CreateRiskAssessmentModal';
import { AddIpercItemModal } from '../components/AddIpercItemModal';
import { ActivateIpercModal } from '../components/ActivateIpercModal';
import { CreatePpeDefinitionModal } from '../components/CreatePpeDefinitionModal';
import { DeliverPpeModal } from '../components/DeliverPpeModal';
import { ReplacePpeModal } from '../components/ReplacePpeModal';
import { CreateWasteTypeModal } from '../components/CreateWasteTypeModal';
import { RecordWasteModal } from '../components/RecordWasteModal';
import { DisposeWasteModal } from '../components/DisposeWasteModal';
import { CancelWasteModal } from '../components/CancelWasteModal';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export const SigWorkspacePage: React.FC = () => {
  const { user, activeScope, hasPermission } = useAuth();

  // Strict Permissions Checking (only by permission, never role name)
  const canView =
    hasPermission('SIG_VER') || hasPermission('SIG_EVENTO_REGISTRAR');
  const canRegisterEvent = hasPermission('SIG_EVENTO_REGISTRAR');
  const canManageEvents = hasPermission('SIG_EVENTO_GESTIONAR');
  const canClose = hasPermission('SIG_CERRAR');
  const canManageIperc = hasPermission('SIG_IPERC_GESTIONAR');
  const canManagePpe = hasPermission('SIG_EPP_GESTIONAR');
  const canManageWaste = hasPermission('SIG_RESIDUO_GESTIONAR');

  // Navigation tab state
  const [activeTab, setActiveTab] = useState<SigTab>('events');

  // Master Data
  const [plants, setPlants] = useState<Plant[]>([]);
  const [areas, setAreas] = useState<Area[]>([]);
  const [warehouseItems, setWarehouseItems] = useState<Item[]>([]);
  const [locations, setLocations] = useState<StorageLocation[]>([]);

  const companyId =
    activeScope?.companyId ||
    user?.scopes?.find((s) => Boolean(s.companyId))?.companyId ||
    plants[0]?.companyId ||
    '';

  // Domain State
  const [events, setEvents] = useState<SigEvent[]>([]);
  const [actions, setActions] = useState<SigCorrectiveAction[]>([]);
  const [assessments, setAssessments] = useState<SigRiskAssessment[]>([]);
  const [selectedAssessment, setSelectedAssessment] =
    useState<SigRiskAssessment | null>(null);
  const [assessmentItems, setAssessmentItems] = useState<
    SigRiskAssessmentItem[]
  >([]);
  const [ppeDefinitions, setPpeDefinitions] = useState<SigPpeDefinition[]>([]);
  const [ppeAssignments, setPpeAssignments] = useState<SigPpeAssignment[]>([]);
  const [wasteTypes, setWasteTypes] = useState<SigWasteType[]>([]);
  const [wasteRecords, setWasteRecords] = useState<SigWasteRecord[]>([]);

  // Loading & Global Errors
  const [loading, setLoading] = useState<boolean>(true);
  const [itemsLoading, setItemsLoading] = useState<boolean>(false);
  const [globalError, setGlobalError] = useState<string | null>(null);

  // Modal State Tracking
  const [isCreateEventOpen, setIsCreateEventOpen] = useState(false);
  const [isDetailEventOpen, setIsDetailEventOpen] = useState(false);
  const [selectedEvent, setSelectedEvent] = useState<SigEvent | null>(null);
  const [isDismissEventOpen, setIsDismissEventOpen] = useState(false);
  const [isCloseEventOpen, setIsCloseEventOpen] = useState(false);
  const [isRequireActionsOpen, setIsRequireActionsOpen] = useState(false);

  const [isCreateActionOpen, setIsCreateActionOpen] = useState(false);
  const [preselectedEventIdForAction, setPreselectedEventIdForAction] =
    useState<string | null>(null);
  const [isCompleteActionOpen, setIsCompleteActionOpen] = useState(false);
  const [selectedAction, setSelectedAction] =
    useState<SigCorrectiveAction | null>(null);
  const [isVerifyActionOpen, setIsVerifyActionOpen] = useState(false);
  const [isCancelActionOpen, setIsCancelActionOpen] = useState(false);

  const [isCreateIpercOpen, setIsCreateIpercOpen] = useState(false);
  const [isAddIpercItemOpen, setIsAddIpercItemOpen] = useState(false);
  const [ipercTargetId, setIpercTargetId] = useState<string>('');
  const [isActivateIpercOpen, setIsActivateIpercOpen] = useState(false);

  const [isCreatePpeDefOpen, setIsCreatePpeDefOpen] = useState(false);
  const [isDeliverPpeOpen, setIsDeliverPpeOpen] = useState(false);
  const [isReplacePpeOpen, setIsReplacePpeOpen] = useState(false);
  const [selectedPpeAssignment, setSelectedPpeAssignment] =
    useState<SigPpeAssignment | null>(null);
  const [ppeDetailSelection, setPpeDetailSelection] =
    useState<PpeDetailSelection | null>(null);

  const [isCreateWasteTypeOpen, setIsCreateWasteTypeOpen] = useState(false);
  const [isRecordWasteOpen, setIsRecordWasteOpen] = useState(false);
  const [isDisposeWasteOpen, setIsDisposeWasteOpen] = useState(false);
  const [selectedWasteRecord, setSelectedWasteRecord] =
    useState<SigWasteRecord | null>(null);
  const [isCancelWasteOpen, setIsCancelWasteOpen] = useState(false);

  // Sync tab with URL
  useEffect(() => {
    const syncTabFromUrl = () => {
      const path = window.location.pathname;
      if (path === '/sig/actions' || path.startsWith('/sig/actions')) {
        setActiveTab('actions');
      } else if (path === '/sig/iperc' || path.startsWith('/sig/iperc')) {
        setActiveTab('iperc');
      } else if (path === '/sig/ppe' || path.startsWith('/sig/ppe')) {
        setActiveTab('ppe');
      } else if (path === '/sig/waste' || path.startsWith('/sig/waste')) {
        setActiveTab('waste');
      } else if (path === '/sig' || path.startsWith('/sig')) {
        setActiveTab('events');
      }
    };

    syncTabFromUrl();
    window.addEventListener('popstate', syncTabFromUrl);
    return () => window.removeEventListener('popstate', syncTabFromUrl);
  }, []);

  const handleSelectTab = (tab: SigTab) => {
    setActiveTab(tab);
    let path = '/sig';
    if (tab === 'actions') path = '/sig/actions';
    else if (tab === 'iperc') path = '/sig/iperc';
    else if (tab === 'ppe') path = '/sig/ppe';
    else if (tab === 'waste') path = '/sig/waste';

    if (typeof window !== 'undefined' && window.history) {
      window.history.pushState({}, '', path);
    }
  };

  // Plant and Area loading
  const loadPlantAreas = useCallback(async (pId: string) => {
    try {
      const plantAreas = await organizationApi.getPlantAreas(pId);
      setAreas(plantAreas);
    } catch {
      setAreas([]);
    }
  }, []);

  // Load items for a selected IPERC matrix
  const loadAssessmentItems = useCallback(async (assId: string) => {
    setItemsLoading(true);
    try {
      const items = await sigApi.getItems(assId);
      setAssessmentItems(items);
    } catch {
      setAssessmentItems([]);
    } finally {
      setItemsLoading(false);
    }
  }, []);

  // Main data loader
  const loadAllData = useCallback(async () => {
    setLoading(true);
    setGlobalError(null);

    try {
      const eventsPromise = sigApi.getEvents().catch(() => []);
      const actionsPromise = eventsPromise.then((events) =>
        Promise.all(
          events.map((event) =>
            sigApi.getActionsByEvent(event.id).catch(() => []),
          ),
        ),
      );
      // 1. Load Organizational and Warehouse support data
      const [allPlants, whItems, whLocs] = await Promise.all([
        organizationApi.getPlants().catch(() => []),
        warehouseApi.getItems().catch(() => []),
        warehouseApi.getLocations().catch(() => []),
      ]);
      setPlants(allPlants);
      setWarehouseItems(whItems);
      setLocations(whLocs);

      if (allPlants.length > 0) void loadPlantAreas(allPlants[0].id);

      const effectiveCompanyId =
        activeScope?.companyId ||
        user?.scopes?.find((s) => Boolean(s.companyId))?.companyId ||
        allPlants[0]?.companyId ||
        '';

      // 2. Load SIG Domain Data
      const [
        eventsData,
        assessmentsData,
        ppeDefsData,
        ppeAssignsData,
        wasteTypesData,
        wasteRecordsData,
      ] = await Promise.all([
        eventsPromise,
        sigApi
          .getRiskAssessments(
            effectiveCompanyId ? { companyId: effectiveCompanyId } : undefined,
          )
          .catch(() => []),
        sigApi
          .getPpeDefinitions(effectiveCompanyId || undefined)
          .catch(() => []),
        sigApi
          .getPpeAssignments(effectiveCompanyId || undefined)
          .catch(() => []),
        sigApi.getWasteTypes(effectiveCompanyId || undefined).catch(() => []),
        sigApi
          .getWasteRecords(
            effectiveCompanyId ? { companyId: effectiveCompanyId } : undefined,
          )
          .catch(() => []),
      ]);

      const actionsData: SigCorrectiveAction[] = (await actionsPromise).flat();

      setEvents(eventsData);
      setActions(actionsData);
      setAssessments(assessmentsData);
      setPpeDefinitions(ppeDefsData);
      setPpeAssignments(ppeAssignsData);
      setWasteTypes(wasteTypesData);
      setWasteRecords(wasteRecordsData);

      // Auto-select first IPERC assessment if available
      if (assessmentsData.length > 0) {
        setSelectedAssessment(assessmentsData[0]);
        await loadAssessmentItems(assessmentsData[0].id);
      }
    } catch (err: unknown) {
      setGlobalError(
        formatApiErrorMessage(err, 'Error al sincronizar datos del módulo SIG'),
      );
    } finally {
      setLoading(false);
    }
  }, [loadPlantAreas, loadAssessmentItems, user, activeScope]);

  useEffect(() => {
    let isMounted = true;
    const loadInitial = async () => {
      try {
        const eventsPromise = sigApi.getEvents().catch(() => []);
        const actionsPromise = eventsPromise.then((events) =>
          Promise.all(
            events.map((event) =>
              sigApi.getActionsByEvent(event.id).catch(() => []),
            ),
          ),
        );
        const [allPlants, whItems, whLocs] = await Promise.all([
          organizationApi.getPlants().catch(() => []),
          warehouseApi.getItems().catch(() => []),
          warehouseApi.getLocations().catch(() => []),
        ]);

        const effectiveCompanyId =
          activeScope?.companyId ||
          user?.scopes?.find((s) => Boolean(s.companyId))?.companyId ||
          allPlants[0]?.companyId ||
          '';

        const [
          eventsData,
          assessmentsData,
          ppeDefsData,
          ppeAssignsData,
          wasteTypesData,
          wasteRecordsData,
        ] = await Promise.all([
          eventsPromise,
          sigApi
            .getRiskAssessments(
              effectiveCompanyId
                ? { companyId: effectiveCompanyId }
                : undefined,
            )
            .catch(() => []),
          sigApi
            .getPpeDefinitions(effectiveCompanyId || undefined)
            .catch(() => []),
          sigApi
            .getPpeAssignments(effectiveCompanyId || undefined)
            .catch(() => []),
          sigApi.getWasteTypes(effectiveCompanyId || undefined).catch(() => []),
          sigApi
            .getWasteRecords(
              effectiveCompanyId
                ? { companyId: effectiveCompanyId }
                : undefined,
            )
            .catch(() => []),
        ]);

        const actionsData: SigCorrectiveAction[] = (
          await actionsPromise
        ).flat();

        if (!isMounted) return;

        setPlants(allPlants);
        setWarehouseItems(whItems);
        setLocations(whLocs);
        setEvents(eventsData);
        setActions(actionsData);
        setAssessments(assessmentsData);
        setPpeDefinitions(ppeDefsData);
        setPpeAssignments(ppeAssignsData);
        setWasteTypes(wasteTypesData);
        setWasteRecords(wasteRecordsData);

        if (allPlants.length > 0) {
          const plantAreas = await organizationApi
            .getPlantAreas(allPlants[0].id)
            .catch(() => []);
          if (isMounted) setAreas(plantAreas);
        }

        if (assessmentsData.length > 0) {
          setSelectedAssessment(assessmentsData[0]);
          const items = await sigApi
            .getItems(assessmentsData[0].id)
            .catch(() => []);
          if (isMounted) setAssessmentItems(items);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setGlobalError(
            formatApiErrorMessage(
              err,
              'Error al sincronizar datos del módulo SIG',
            ),
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };

    loadInitial();

    return () => {
      isMounted = false;
    };
  }, [user, activeScope]);

  const handleSelectAssessment = (ass: SigRiskAssessment) => {
    setSelectedAssessment(ass);
    loadAssessmentItems(ass.id);
  };

  // State Transition Handlers
  const handleStartInvestigation = async (eventId: string) => {
    try {
      await sigApi.startInvestigation(eventId);
      await loadAllData();
      if (selectedEvent?.id === eventId) {
        const updated = await sigApi.getEvent(eventId);
        setSelectedEvent(updated);
      }
    } catch (err: unknown) {
      setGlobalError(
        formatApiErrorMessage(err, 'Error al iniciar investigación'),
      );
    }
  };

  const handleStartAction = async (actionId: string) => {
    try {
      await sigApi.startAction(actionId);
      await loadAllData();
    } catch (err: unknown) {
      setGlobalError(formatApiErrorMessage(err, 'Error al iniciar acción'));
    }
  };

  const handleReturnPpe = async (assignmentId: string) => {
    try {
      await sigApi.returnPpe(assignmentId);
      await loadAllData();
    } catch (err: unknown) {
      setGlobalError(
        formatApiErrorMessage(err, 'Error al registrar devolución de EPP'),
      );
    }
  };

  const handleArchiveIperc = async (assId: string) => {
    try {
      await sigApi.archiveRiskAssessment(assId);
      await loadAllData();
    } catch (err: unknown) {
      setGlobalError(
        formatApiErrorMessage(err, 'Error al archivar matriz IPERC'),
      );
    }
  };

  const handleCreateRevision = async (assId: string) => {
    try {
      const rev = await sigApi.createRevision(assId);
      await loadAllData();
      setSelectedAssessment(rev);
      loadAssessmentItems(rev.id);
    } catch (err: unknown) {
      setGlobalError(
        formatApiErrorMessage(err, 'Error al crear revisión IPERC'),
      );
    }
  };

  if (!canView) {
    return (
      <div className="meca-sig-empty-state" data-testid="sig-access-denied">
        <h2 style={{ color: 'var(--color-danger)' }}>
          Acceso Denegado al Módulo SIG
        </h2>
        <p>
          No cuenta con los permisos requeridos (SIG_VER o
          SIG_EVENTO_REGISTRAR).
        </p>
      </div>
    );
  }

  // Counters
  const openEventsCount = events.filter(
    (e) =>
      e.status === 'REPORTED' ||
      e.status === 'UNDER_INVESTIGATION' ||
      e.status === 'ACTIONS_PENDING',
  ).length;
  const pendingActionsCount = actions.filter(
    (a) => a.status === 'PENDING' || a.status === 'IN_PROGRESS',
  ).length;
  const activeIpercCount = assessments.filter(
    (a) => a.status === 'ACTIVE',
  ).length;

  return (
    <div className="meca-sig-workspace" data-testid="sig-workspace">
      {/* Scope and Action Header */}
      <SigHeader
        activeTab={activeTab}
        onSelectTab={handleSelectTab}
        onRefresh={loadAllData}
        refreshing={loading}
        scopeLabel={activeScope ? formatScopeLabel(activeScope) : undefined}
        openEventsCount={openEventsCount}
        pendingActionsCount={pendingActionsCount}
        activeIpercCount={activeIpercCount}
        canRegisterEvent={canRegisterEvent}
        canManageIperc={canManageIperc}
        canManagePpe={canManagePpe}
        canManageWaste={canManageWaste}
        onOpenCreateEvent={() => setIsCreateEventOpen(true)}
        onOpenCreateIperc={() => setIsCreateIpercOpen(true)}
        onOpenDeliverPpe={() => setIsDeliverPpeOpen(true)}
        onOpenCreatePpeDef={() => setIsCreatePpeDefOpen(true)}
        onOpenRecordWaste={() => setIsRecordWasteOpen(true)}
        onOpenCreateWasteType={() => setIsCreateWasteTypeOpen(true)}
      />

      {globalError && (
        <div className="meca-sig-error-banner" data-testid="sig-global-error">
          {globalError}
        </div>
      )}

      {/* Main Tab Content */}
      {activeTab === 'events' && (
        <EventsTab
          events={events}
          loading={loading}
          canManageEvents={canManageEvents}
          canClose={canClose}
          onSelectEvent={(ev) => {
            setSelectedEvent(ev);
            setIsDetailEventOpen(true);
          }}
          onStartInvestigation={handleStartInvestigation}
          onOpenRequireActions={(ev) => {
            setSelectedEvent(ev);
            setIsRequireActionsOpen(true);
          }}
          onOpenCloseEvent={(ev) => {
            setSelectedEvent(ev);
            setIsCloseEventOpen(true);
          }}
          onOpenDismissEvent={(ev) => {
            setSelectedEvent(ev);
            setIsDismissEventOpen(true);
          }}
          onOpenCreateActionForEvent={(eventId) => {
            setPreselectedEventIdForAction(eventId);
            setIsCreateActionOpen(true);
          }}
        />
      )}

      {activeTab === 'actions' && (
        <ActionsTab
          actions={actions}
          loading={loading}
          canManageEvents={canManageEvents}
          canClose={canClose}
          onStartAction={handleStartAction}
          onOpenCompleteAction={(act) => {
            setSelectedAction(act);
            setIsCompleteActionOpen(true);
          }}
          onOpenVerifyAction={(act) => {
            setSelectedAction(act);
            setIsVerifyActionOpen(true);
          }}
          onOpenCancelAction={(act) => {
            setSelectedAction(act);
            setIsCancelActionOpen(true);
          }}
          onOpenCreateAction={() => {
            setPreselectedEventIdForAction(null);
            setIsCreateActionOpen(true);
          }}
        />
      )}

      {activeTab === 'iperc' && (
        <IpercTab
          assessments={assessments}
          selectedAssessment={selectedAssessment}
          items={assessmentItems}
          loadingAssessments={loading}
          loadingItems={itemsLoading}
          canManageIperc={canManageIperc}
          canClose={canClose}
          onSelectAssessment={handleSelectAssessment}
          onOpenCreateAssessment={() => setIsCreateIpercOpen(true)}
          onOpenAddItem={(assId) => {
            setIpercTargetId(assId);
            setIsAddIpercItemOpen(true);
          }}
          onCreateRevision={handleCreateRevision}
          onOpenActivate={(ass) => {
            setSelectedAssessment(ass);
            setIsActivateIpercOpen(true);
          }}
          onArchive={handleArchiveIperc}
        />
      )}

      {activeTab === 'ppe' && (
        <PpeTab
          definitions={ppeDefinitions}
          assignments={ppeAssignments}
          loading={loading}
          canManagePpe={canManagePpe}
          onOpenDeliverPpe={() => setIsDeliverPpeOpen(true)}
          onOpenCreateDefinition={() => setIsCreatePpeDefOpen(true)}
          onReturnPpe={handleReturnPpe}
          onOpenReplacePpe={(ass) => {
            setSelectedPpeAssignment(ass);
            setIsReplacePpeOpen(true);
          }}
          onOpenPpeDetail={(selection) => setPpeDetailSelection(selection)}
          warehouseItems={warehouseItems}
        />
      )}

      {activeTab === 'waste' && (
        <WasteTab
          wasteTypes={wasteTypes}
          wasteRecords={wasteRecords}
          loading={loading}
          canManageWaste={canManageWaste}
          onOpenRecordWaste={() => setIsRecordWasteOpen(true)}
          onOpenCreateWasteType={() => setIsCreateWasteTypeOpen(true)}
          onOpenDisposeWaste={(rec) => {
            setSelectedWasteRecord(rec);
            setIsDisposeWasteOpen(true);
          }}
          onOpenCancelWaste={(rec) => {
            setSelectedWasteRecord(rec);
            setIsCancelWasteOpen(true);
          }}
        />
      )}

      {/* Modals Portal Container */}
      <CreateEventModal
        isOpen={isCreateEventOpen}
        onClose={() => setIsCreateEventOpen(false)}
        onSuccess={loadAllData}
        plants={plants}
        areas={areas}
        onPlantChange={loadPlantAreas}
      />

      <EventDetailModal
        isOpen={isDetailEventOpen}
        onClose={() => setIsDetailEventOpen(false)}
        event={selectedEvent}
        canManageEvents={canManageEvents}
        canClose={canClose}
        onStartInvestigation={handleStartInvestigation}
        onOpenRequireActions={(ev) => {
          setSelectedEvent(ev);
          setIsRequireActionsOpen(true);
        }}
        onOpenCloseEvent={(ev) => {
          setSelectedEvent(ev);
          setIsCloseEventOpen(true);
        }}
        onOpenDismissEvent={(ev) => {
          setSelectedEvent(ev);
          setIsDismissEventOpen(true);
        }}
        onViewActions={() => {
          handleSelectTab('actions');
        }}
      />

      <DismissEventModal
        isOpen={isDismissEventOpen}
        onClose={() => setIsDismissEventOpen(false)}
        onSuccess={loadAllData}
        event={selectedEvent}
      />

      <RequireActionsModal
        isOpen={isRequireActionsOpen}
        onClose={() => setIsRequireActionsOpen(false)}
        onSuccess={loadAllData}
        event={selectedEvent}
      />

      <CloseEventModal
        isOpen={isCloseEventOpen}
        onClose={() => setIsCloseEventOpen(false)}
        onSuccess={loadAllData}
        event={selectedEvent}
      />

      <CreateActionModal
        isOpen={isCreateActionOpen}
        onClose={() => setIsCreateActionOpen(false)}
        onSuccess={loadAllData}
        events={events}
        preselectedEventId={preselectedEventIdForAction}
      />

      <CompleteActionModal
        isOpen={isCompleteActionOpen}
        onClose={() => setIsCompleteActionOpen(false)}
        onSuccess={loadAllData}
        action={selectedAction}
      />

      <VerifyActionModal
        isOpen={isVerifyActionOpen}
        onClose={() => setIsVerifyActionOpen(false)}
        onSuccess={loadAllData}
        action={selectedAction}
      />

      <CancelActionModal
        isOpen={isCancelActionOpen}
        onClose={() => setIsCancelActionOpen(false)}
        onSuccess={loadAllData}
        action={selectedAction}
      />

      <CreateRiskAssessmentModal
        isOpen={isCreateIpercOpen}
        onClose={() => setIsCreateIpercOpen(false)}
        onSuccess={loadAllData}
        plants={plants}
        areas={areas}
        companyId={companyId}
        onPlantChange={loadPlantAreas}
      />

      <AddIpercItemModal
        isOpen={isAddIpercItemOpen}
        onClose={() => setIsAddIpercItemOpen(false)}
        onSuccess={() => {
          if (ipercTargetId) {
            loadAssessmentItems(ipercTargetId);
            loadAllData();
          }
        }}
        assessmentId={ipercTargetId}
      />

      <ActivateIpercModal
        isOpen={isActivateIpercOpen}
        onClose={() => setIsActivateIpercOpen(false)}
        onSuccess={loadAllData}
        assessment={selectedAssessment}
      />

      <CreatePpeDefinitionModal
        isOpen={isCreatePpeDefOpen}
        onClose={() => setIsCreatePpeDefOpen(false)}
        onSuccess={loadAllData}
        warehouseItems={warehouseItems}
        companyId={companyId}
      />

      <DeliverPpeModal
        isOpen={isDeliverPpeOpen}
        onClose={() => setIsDeliverPpeOpen(false)}
        onSuccess={loadAllData}
        definitions={ppeDefinitions}
        locations={locations}
        companyId={companyId}
        warehouseItems={warehouseItems}
      />

      <ReplacePpeModal
        isOpen={isReplacePpeOpen}
        onClose={() => setIsReplacePpeOpen(false)}
        onSuccess={loadAllData}
        assignment={selectedPpeAssignment}
        locations={locations}
      />

      <PpeDetailModal
        key={
          ppeDetailSelection
            ? `${ppeDetailSelection.definition?.id || 'none'}:${ppeDetailSelection.assignment?.id || 'catalog'}`
            : 'closed'
        }
        isOpen={Boolean(ppeDetailSelection)}
        onClose={() => setPpeDetailSelection(null)}
        definition={ppeDetailSelection?.definition ?? null}
        item={ppeDetailSelection?.item ?? null}
        assignment={ppeDetailSelection?.assignment ?? null}
        canManagePpe={canManagePpe}
        onUpdated={(updated) => {
          setPpeDefinitions((prev) =>
            prev.map((d) => (d.id === updated.id ? updated : d)),
          );
          setPpeDetailSelection((prev) =>
            prev ? { ...prev, definition: updated } : prev,
          );
        }}
      />

      <CreateWasteTypeModal
        isOpen={isCreateWasteTypeOpen}
        onClose={() => setIsCreateWasteTypeOpen(false)}
        onSuccess={loadAllData}
        companyId={companyId}
      />

      <RecordWasteModal
        isOpen={isRecordWasteOpen}
        onClose={() => setIsRecordWasteOpen(false)}
        onSuccess={loadAllData}
        wasteTypes={wasteTypes}
        plants={plants}
        areas={areas}
        onPlantChange={loadPlantAreas}
        companyId={companyId}
      />

      <DisposeWasteModal
        isOpen={isDisposeWasteOpen}
        onClose={() => setIsDisposeWasteOpen(false)}
        onSuccess={loadAllData}
        record={selectedWasteRecord}
        wasteTypes={wasteTypes}
      />

      <CancelWasteModal
        isOpen={isCancelWasteOpen}
        onClose={() => setIsCancelWasteOpen(false)}
        onSuccess={loadAllData}
        record={selectedWasteRecord}
      />
    </div>
  );
};
