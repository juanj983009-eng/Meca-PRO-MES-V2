import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { SigWorkspacePage } from '../pages/SigWorkspacePage';
import { sigApi } from '../../../api/sigApi';
import { organizationApi } from '../../../api/organization';
import { warehouseApi } from '../../../api/warehouseApi';
import * as useAuthModule from '../../../context/useAuth';
import type { AuthContextType } from '../../../context/authContextDef';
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
  User,
} from '../../../api/types';

// ============================================================================
// Fixtures
// ============================================================================

const mockPlants: Plant[] = [
  {
    id: 'plant-1',
    code: 'P01',
    name: 'Planta Principal',
    companyId: 'comp-1',
    status: 'ACTIVA',
  },
];

const mockAreas: Area[] = [
  {
    id: 'area-1',
    code: 'A01',
    name: 'Mecanizado',
    plantId: 'plant-1',
    areaType: 'MECANIZADO',
    status: 'ACTIVA',
  },
];

const mockWarehouseItems: Item[] = [
  {
    id: 'item-1',
    companyId: 'comp-1',
    code: 'EPP-001',
    name: 'Casco de Seguridad con Barbiquejo',
    itemType: 'CONSUMABLE',
    unitOfMeasure: 'UN',
    lotTracked: false,
    minStock: 10,
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  },
];

const mockStorageLocations: StorageLocation[] = [
  {
    id: 'loc-1',
    warehouseId: 'wh-1',
    code: 'LOC-A1',
    name: 'Almacén de EPP Central',
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  },
];

const mockEvents: SigEvent[] = [
  {
    id: 'ev-11111111-1111-1111-1111-111111111111',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    type: 'INCIDENT',
    severity: 'MEDIUM',
    title: 'Derrame de refrigerante en torno',
    description: 'Fuga menor por junta deteriorada',
    occurredAt: '2026-10-22T08:00:00Z',
    reportedByUserId: 'u-operario',
    reportedAt: '2026-10-22T08:15:00Z',
    status: 'REPORTED',
    investigatedByUserId: null,
    investigationNotes: null,
    closedAt: null,
  },
  {
    id: 'ev-22222222-2222-2222-2222-222222222222',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    type: 'ACCIDENT',
    severity: 'HIGH',
    title: 'Corte superficial en mano izquierda',
    description: 'Atrapamiento leve durante limpieza de rebabas',
    occurredAt: '2026-10-21T14:00:00Z',
    reportedByUserId: 'u-operario',
    reportedAt: '2026-10-21T14:30:00Z',
    status: 'UNDER_INVESTIGATION',
    investigatedByUserId: 'u-sig',
    investigationNotes: 'Inspección de guardas y guantes anticorte realizada',
    closedAt: null,
  },
  {
    id: 'ev-33333333-3333-3333-3333-333333333333',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    type: 'UNSAFE_CONDITION',
    severity: 'LOW',
    title: 'Desprendimiento de cubierta plástica',
    description: 'Cubierta cayó sin impactar al operador',
    occurredAt: '2026-10-20T10:00:00Z',
    reportedByUserId: 'u-operario',
    reportedAt: '2026-10-20T10:15:00Z',
    status: 'ACTIONS_PENDING',
    investigatedByUserId: 'u-sig',
    investigationNotes: 'Se determinó falla en tornillo de sujeción',
    closedAt: null,
  },
];

const mockActions: SigCorrectiveAction[] = [
  {
    id: 'act-11111111-1111-1111-1111-111111111111',
    eventId: 'ev-22222222-2222-2222-2222-222222222222',
    description: 'Instalar parada de emergencia adicional',
    responsibleWorkerId: 'worker-10',
    dueDate: '2026-10-31',
    status: 'PENDING',
    assignedByUserId: 'u-sig',
    completedAt: null,
    verifiedByUserId: null,
    verifiedAt: null,
    verificationNotes: null,
    cancelledByUserId: null,
    cancelledAt: null,
    cancellationReason: null,
  },
  {
    id: 'act-22222222-2222-2222-2222-222222222222',
    eventId: 'ev-22222222-2222-2222-2222-222222222222',
    description: 'Capacitación en uso de guantes anticorte',
    responsibleWorkerId: 'worker-11',
    dueDate: '2026-10-25',
    status: 'IN_PROGRESS',
    assignedByUserId: 'u-sig',
    completedAt: null,
    verifiedByUserId: null,
    verifiedAt: null,
    verificationNotes: null,
    cancelledByUserId: null,
    cancelledAt: null,
    cancellationReason: null,
  },
  {
    id: 'act-33333333-3333-3333-3333-333333333333',
    eventId: 'ev-22222222-2222-2222-2222-222222222222',
    description: 'Revisión de sensores de presencia',
    responsibleWorkerId: 'worker-12',
    dueDate: '2026-10-20',
    status: 'COMPLETED',
    assignedByUserId: 'u-sig',
    completedAt: '2026-10-20T11:00:00Z',
    verifiedByUserId: null,
    verifiedAt: null,
    verificationNotes: null,
    cancelledByUserId: null,
    cancelledAt: null,
    cancellationReason: null,
  },
];

const mockAssessments: SigRiskAssessment[] = [
  {
    id: 'iperc-11111111-1111-1111-1111-111111111111',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    code: 'IPERC-P01-MEC-2026',
    name: 'Matriz IPERC Mecanizado y Prensas',
    revisionNumber: 1,
    status: 'DRAFT',
    createdByUserId: 'u-sig',
    approvedByUserId: null,
    effectiveFrom: null,
    activatedAt: null,
  },
];

const mockAssessmentItems: SigRiskAssessmentItem[] = [
  {
    id: 'item-101',
    assessmentId: 'iperc-11111111-1111-1111-1111-111111111111',
    sequenceNo: 1,
    processName: 'Torneado de ejes',
    activity: 'Desbaste con herramientas de carburo',
    routine: true,
    hazard: 'Virutas calientes proyectadas',
    risk: 'Lesión ocular o quemaduras',
    existingControls: 'Lentes y mampara',
    proposedControls: 'Guarda protectora integral con bloqueo',
    probability: 3,
    severity: 4,
    riskScore: 12,
    riskLevel: 'HIGH',
    responsibleUserId: 'u-sig',
  },
];

const mockPpeDefinitions: SigPpeDefinition[] = [
  {
    id: 'def-1',
    companyId: 'comp-1',
    itemId: 'item-1',
    replacementDays: 180,
    requiresReturn: true,
    active: true,
  },
];

const mockPpeAssignments: SigPpeAssignment[] = [
  {
    id: 'asgn-11111111-1111-1111-1111-111111111111',
    companyId: 'comp-1',
    workerId: 'worker-10',
    itemId: 'item-1',
    quantity: 1,
    deliveredAt: '2026-10-01T08:00:00Z',
    expiresAt: '2027-04-01',
    deliveredByUserId: 'u-sig',
    warehouseMovementId: 'mov-1',
    notes: 'Dotación regular',
    persistedStatus: 'DELIVERED',
    effectiveStatus: 'ACTIVE',
  },
];

const mockWasteTypes: SigWasteType[] = [
  {
    id: 'wt-1',
    companyId: 'comp-1',
    code: 'RES-ACEITE',
    name: 'Aceite dieléctrico residual',
    hazardous: true,
    unitOfMeasure: 'LITROS',
    active: true,
  },
];

const mockWasteRecords: SigWasteRecord[] = [
  {
    id: 'wr-11111111-1111-1111-1111-111111111111',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    wasteTypeId: 'wt-1',
    quantity: 45.0,
    status: 'GENERATED',
    recordedByUserId: 'u-sig',
    recordedAt: '2026-10-22T07:30:00Z',
    disposedByUserId: null,
    disposedAt: null,
    cancelledByUserId: null,
    cancelledAt: null,
    cancellationReason: null,
    notes: 'Cambio de fluido en torno CNC',
  },
];

// ============================================================================
// Auth Mock Generator
// ============================================================================

function createMockAuth(
  overrides: Partial<AuthContextType> = {},
): AuthContextType {
  const defaultUser: User = {
    id: 'u-sig-master',
    username: 'sig.manager',
    workerName: 'Coordinador SIG',
    roles: ['SIG'],
    permissions: [
      'SIG_VER',
      'SIG_EVENTO_REGISTRAR',
      'SIG_EVENTO_GESTIONAR',
      'SIG_CERRAR',
      'SIG_IPERC_GESTIONAR',
      'SIG_EPP_GESTIONAR',
      'SIG_RESIDUO_GESTIONAR',
    ],
    scopes: [
      {
        id: 'scope-1',
        scopeType: 'COMPANY',
        companyId: 'comp-1',
        plantId: null,
        areaId: null,
      },
    ],
  };

  const user = overrides.user !== undefined ? overrides.user : defaultUser;
  const roles = overrides.roles ?? (user ? user.roles : ['SIG']);
  const permissions = overrides.permissions ?? (user ? user.permissions : []);
  const scopes = overrides.scopes ?? (user ? user.scopes : []);
  const activeScope =
    overrides.activeScope !== undefined
      ? overrides.activeScope
      : scopes[0] || null;

  return {
    user,
    loading: false,
    authenticated: true,
    roles,
    permissions,
    scopes,
    activeScope,
    error: null,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(),
    setActiveScope: vi.fn(),
    hasRole: (roleCode: string) => roles.includes(roleCode),
    hasPermission: (perm: string) => permissions.includes(perm),
    hasAnyPermission: (perms: string[]) =>
      perms.some((p) => permissions.includes(p)),
    hasAllPermissions: (perms: string[]) =>
      perms.every((p) => permissions.includes(p)),
    ...overrides,
  };
}

// ============================================================================
// Tests Suite
// ============================================================================

describe('SigWorkspacePage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    window.history.pushState({}, '', '/sig');

    // Default API mocks
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
    vi.spyOn(organizationApi, 'getPlantAreas').mockResolvedValue(mockAreas);
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue(mockWarehouseItems);
    vi.spyOn(warehouseApi, 'getLocations').mockResolvedValue(
      mockStorageLocations,
    );

    vi.spyOn(sigApi, 'getEvents').mockResolvedValue(mockEvents);
    vi.spyOn(sigApi, 'getActions').mockResolvedValue(mockActions);
    vi.spyOn(sigApi, 'getActionsByEvent').mockImplementation((eventId) =>
      Promise.resolve(mockActions.filter((a) => a.eventId === eventId)),
    );
    vi.spyOn(sigApi, 'getRiskAssessments').mockResolvedValue(mockAssessments);
    vi.spyOn(sigApi, 'getItems').mockResolvedValue(mockAssessmentItems);
    vi.spyOn(sigApi, 'getPpeDefinitions').mockResolvedValue(mockPpeDefinitions);
    vi.spyOn(sigApi, 'getPpeAssignments').mockResolvedValue(mockPpeAssignments);
    vi.spyOn(sigApi, 'getWasteTypes').mockResolvedValue(mockWasteTypes);
    vi.spyOn(sigApi, 'getWasteRecords').mockResolvedValue(mockWasteRecords);
  });

  // --------------------------------------------------------------------------
  // 1. Navigation & Workspace Layout
  // --------------------------------------------------------------------------
  it('renders workspace header with industrial title, active scope and counters', async () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

    render(<SigWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('sig-header-title')).toBeInTheDocument();
      expect(screen.getByTestId('sig-header-title')).toHaveTextContent(
        /SISTEMA INTEGRADO DE GESTIÓN/i,
      );
    });

    // Check tabs rendered
    expect(screen.getByTestId('sig-tab-events')).toBeInTheDocument();
    expect(screen.getByTestId('sig-tab-actions')).toBeInTheDocument();
    expect(screen.getByTestId('sig-tab-iperc')).toBeInTheDocument();
    expect(screen.getByTestId('sig-tab-ppe')).toBeInTheDocument();
    expect(screen.getByTestId('sig-tab-waste')).toBeInTheDocument();

    // Events tab default view
    expect(screen.getByTestId('events-tab')).toBeInTheDocument();
  });

  it('switches between functional tabs smoothly', async () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

    render(<SigWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('events-tab')).toBeInTheDocument();
    });

    // Switch to Actions tab
    fireEvent.click(screen.getByTestId('sig-tab-actions'));
    expect(screen.getByTestId('actions-tab')).toBeInTheDocument();

    // Switch to IPERC tab
    fireEvent.click(screen.getByTestId('sig-tab-iperc'));
    expect(screen.getByTestId('iperc-tab')).toBeInTheDocument();

    // Switch to PPE tab
    fireEvent.click(screen.getByTestId('sig-tab-ppe'));
    expect(screen.getByTestId('ppe-tab')).toBeInTheDocument();

    // Switch to Waste tab
    fireEvent.click(screen.getByTestId('sig-tab-waste'));
    expect(screen.getByTestId('waste-tab')).toBeInTheDocument();
  });

  // --------------------------------------------------------------------------
  // 2. Strict RBAC Enforcement & Zero ADMIN Bypass
  // --------------------------------------------------------------------------
  describe('RBAC & Permission Boundaries', () => {
    it('read-only user (only SIG_VER) can view records but cannot see any creation or mutation buttons', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
        createMockAuth({
          user: {
            id: 'u-ro',
            username: 'almacen.user',
            workerName: 'Usuario Almacén',
            roles: ['ALMACEN'],
            permissions: ['SIG_VER'],
            scopes: [],
          },
          roles: ['ALMACEN'],
          permissions: ['SIG_VER'],
        }),
      );

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      // No "Registrar Evento" button in header
      expect(screen.queryByTestId('btn-open-create-event')).toBeNull();

      // No event transition buttons (Investigar, Requerir Acciones, Cerrar, Desestimar)
      expect(screen.queryByTestId(/btn-start-investigation/i)).toBeNull();
      expect(screen.queryByTestId(/btn-require-actions/i)).toBeNull();
      expect(screen.queryByTestId(/btn-close-event/i)).toBeNull();
      expect(screen.queryByTestId(/btn-dismiss-event/i)).toBeNull();

      // Check IPERC tab: no create matrix or activate buttons
      fireEvent.click(screen.getByTestId('sig-tab-iperc'));
      expect(screen.queryByTestId('btn-open-create-iperc')).toBeNull();
      expect(screen.queryByTestId(/btn-activate-iperc/i)).toBeNull();

      // Check PPE tab: no deliver PPE button
      fireEvent.click(screen.getByTestId('sig-tab-ppe'));
      expect(screen.queryByTestId('btn-open-deliver-ppe')).toBeNull();

      // Check Waste tab: no record waste button
      fireEvent.click(screen.getByTestId('sig-tab-waste'));
      expect(screen.queryByTestId('btn-open-record-waste')).toBeNull();
    });

    it('ADMINISTRADOR role without SIG_CERRAR or SIG_EVENTO_GESTIONAR has zero ADMIN bypass', async () => {
      // In Task 6.1 contract, ADMINISTRADOR has only [SIG_VER, SIG_EVENTO_REGISTRAR]
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
        createMockAuth({
          user: {
            id: 'u-admin',
            username: 'admin',
            workerName: 'Administrador General',
            roles: ['ADMINISTRADOR'],
            permissions: ['SIG_VER', 'SIG_EVENTO_REGISTRAR'],
            scopes: [],
          },
          roles: ['ADMINISTRADOR'],
          permissions: ['SIG_VER', 'SIG_EVENTO_REGISTRAR'],
        }),
      );

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      // Can register event
      expect(screen.getByTestId('btn-open-create-event')).toBeInTheDocument();

      // BUT CANNOT close, dismiss, or manage events despite being ADMINISTRADOR!
      expect(screen.queryByTestId(/btn-start-investigation/i)).toBeNull();
      expect(screen.queryByTestId(/btn-require-actions/i)).toBeNull();
      expect(screen.queryByTestId(/btn-close-event/i)).toBeNull();
      expect(screen.queryByTestId(/btn-dismiss-event/i)).toBeNull();

      // Check IPERC tab: CANNOT create or activate matrix
      fireEvent.click(screen.getByTestId('sig-tab-iperc'));
      expect(screen.queryByTestId('btn-open-create-iperc')).toBeNull();

      // Check PPE tab: CANNOT deliver PPE
      fireEvent.click(screen.getByTestId('sig-tab-ppe'));
      expect(screen.queryByTestId('btn-open-deliver-ppe')).toBeNull();

      // Check Waste tab: CANNOT record or dispose waste
      fireEvent.click(screen.getByTestId('sig-tab-waste'));
      expect(screen.queryByTestId('btn-open-record-waste')).toBeNull();
    });

    it('SUPERVISOR has management permissions for events, PPE, waste, but CANNOT close events or activate IPERC', async () => {
      // SUPERVISOR: SIG_VER, SIG_EVENTO_REGISTRAR, SIG_EVENTO_GESTIONAR, SIG_EPP_GESTIONAR, SIG_RESIDUO_GESTIONAR
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
        createMockAuth({
          user: {
            id: 'u-sup',
            username: 'supervisor',
            workerName: 'Supervisor de Planta',
            roles: ['SUPERVISOR'],
            permissions: [
              'SIG_VER',
              'SIG_EVENTO_REGISTRAR',
              'SIG_EVENTO_GESTIONAR',
              'SIG_EPP_GESTIONAR',
              'SIG_RESIDUO_GESTIONAR',
            ],
            scopes: [],
          },
          roles: ['SUPERVISOR'],
          permissions: [
            'SIG_VER',
            'SIG_EVENTO_REGISTRAR',
            'SIG_EVENTO_GESTIONAR',
            'SIG_EPP_GESTIONAR',
            'SIG_RESIDUO_GESTIONAR',
          ],
        }),
      );

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      // CAN start investigation on REPORTED event
      expect(
        screen.getByTestId(
          'btn-start-investigation-ev-11111111-1111-1111-1111-111111111111',
        ),
      ).toBeInTheDocument();

      // CAN require actions on UNDER_INVESTIGATION event
      expect(
        screen.getByTestId(
          'btn-require-actions-ev-22222222-2222-2222-2222-222222222222',
        ),
      ).toBeInTheDocument();

      // CANNOT close or dismiss events (requires SIG_CERRAR)
      expect(
        screen.queryByTestId(
          'btn-close-event-ev-33333333-3333-3333-3333-333333333333',
        ),
      ).toBeNull();
      expect(
        screen.queryByTestId(
          'btn-dismiss-event-ev-11111111-1111-1111-1111-111111111111',
        ),
      ).toBeNull();

      // Check Actions tab: CAN start and complete actions
      fireEvent.click(screen.getByTestId('sig-tab-actions'));
      expect(
        screen.getByTestId(
          'btn-start-action-act-11111111-1111-1111-1111-111111111111',
        ),
      ).toBeInTheDocument();
      expect(
        screen.getByTestId(
          'btn-complete-action-act-22222222-2222-2222-2222-222222222222',
        ),
      ).toBeInTheDocument();

      // CANNOT verify or cancel action (requires SIG_CERRAR)
      expect(
        screen.queryByTestId(
          'btn-verify-action-act-33333333-3333-3333-3333-333333333333',
        ),
      ).toBeNull();
      expect(
        screen.queryByTestId(
          'btn-cancel-action-act-11111111-1111-1111-1111-111111111111',
        ),
      ).toBeNull();

      // Check PPE tab: CAN deliver PPE
      fireEvent.click(screen.getByTestId('sig-tab-ppe'));
      expect(screen.getByTestId('btn-open-deliver-ppe')).toBeInTheDocument();

      // Check Waste tab: CAN record waste
      fireEvent.click(screen.getByTestId('sig-tab-waste'));
      expect(screen.getByTestId('btn-open-record-waste')).toBeInTheDocument();
    });
  });

  // --------------------------------------------------------------------------
  // 3. Operational Flows (Events & Actions)
  // --------------------------------------------------------------------------
  describe('Events & Actions Lifecycle Operations', () => {
    it('creates an event successfully through modal', async () => {
      const createSpy = vi
        .spyOn(sigApi, 'createEvent')
        .mockResolvedValue(mockEvents[0]);
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      // Open Create Modal
      fireEvent.click(screen.getByTestId('btn-open-create-event'));

      // Check modal inputs rendered
      await waitFor(() => {
        expect(screen.getByTestId('select-event-plant')).toBeInTheDocument();
        expect(screen.getByTestId('input-event-title')).toBeInTheDocument();
      });

      // Fill form
      fireEvent.change(screen.getByTestId('select-event-plant'), {
        target: { value: 'plant-1' },
      });
      fireEvent.change(screen.getByTestId('select-event-area'), {
        target: { value: 'area-1' },
      });
      fireEvent.change(screen.getByTestId('input-event-title'), {
        target: { value: 'Fuga de aceite hidráulico en prensa 500T' },
      });
      fireEvent.change(screen.getByTestId('input-event-description'), {
        target: { value: 'Manguera rota durante ciclo automático' },
      });

      // Submit
      fireEvent.click(screen.getByTestId('submit-create-event'));

      await waitFor(() => {
        expect(createSpy).toHaveBeenCalled();
      });
    });

    it('starts investigation on a reported event', async () => {
      const investigateSpy = vi
        .spyOn(sigApi, 'startInvestigation')
        .mockResolvedValue({
          ...mockEvents[0],
          status: 'UNDER_INVESTIGATION',
        });
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      const btn = screen.getByTestId(
        'btn-start-investigation-ev-11111111-1111-1111-1111-111111111111',
      );
      fireEvent.click(btn);

      await waitFor(() => {
        expect(investigateSpy).toHaveBeenCalledWith(
          'ev-11111111-1111-1111-1111-111111111111',
        );
      });
    });

    it('opens require-actions modal and transitions event', async () => {
      const requireSpy = vi.spyOn(sigApi, 'requireActions').mockResolvedValue({
        ...mockEvents[1],
        status: 'ACTIONS_PENDING',
      });
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      const btn = screen.getByTestId(
        'btn-require-actions-ev-22222222-2222-2222-2222-222222222222',
      );
      fireEvent.click(btn);

      // Modal opens
      expect(screen.getByTestId('submit-require-actions')).toBeInTheDocument();
      fireEvent.click(screen.getByTestId('submit-require-actions'));

      await waitFor(() => {
        expect(requireSpy).toHaveBeenCalledWith(
          'ev-22222222-2222-2222-2222-222222222222',
        );
      });
    });

    it('closes an event when user has SIG_CERRAR', async () => {
      const closeSpy = vi.spyOn(sigApi, 'closeEvent').mockResolvedValue({
        ...mockEvents[2],
        status: 'CLOSED',
      });
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      const btn = screen.getByTestId(
        'btn-close-event-ev-33333333-3333-3333-3333-333333333333',
      );
      fireEvent.click(btn);

      expect(screen.getByTestId('submit-close-event')).toBeInTheDocument();
      fireEvent.click(screen.getByTestId('submit-close-event'));

      await waitFor(() => {
        expect(closeSpy).toHaveBeenCalledWith(
          'ev-33333333-3333-3333-3333-333333333333',
        );
      });
    });

    it('dismisses an event with reason when user has SIG_CERRAR', async () => {
      const dismissSpy = vi.spyOn(sigApi, 'dismissEvent').mockResolvedValue({
        ...mockEvents[0],
        status: 'DISMISSED',
      });
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      const btn = screen.getByTestId(
        'btn-dismiss-event-ev-11111111-1111-1111-1111-111111111111',
      );
      fireEvent.click(btn);

      expect(screen.getByTestId('input-dismiss-reason')).toBeInTheDocument();
      fireEvent.change(screen.getByTestId('input-dismiss-reason'), {
        target: { value: 'Falso reporte verificado por supervisor' },
      });

      fireEvent.click(screen.getByTestId('submit-dismiss-event'));

      await waitFor(() => {
        expect(dismissSpy).toHaveBeenCalledWith(
          'ev-11111111-1111-1111-1111-111111111111',
          {
            reason: 'Falso reporte verificado por supervisor',
          },
        );
      });
    });
  });

  // --------------------------------------------------------------------------
  // 4. IPERC, PPE & Waste Operations
  // --------------------------------------------------------------------------
  describe('IPERC, PPE & Waste Functional Views', () => {
    it('renders IPERC assessments and item table with calculated risk badges', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      fireEvent.click(screen.getByTestId('sig-tab-iperc'));

      await waitFor(() => {
        expect(
          screen.getByTestId('iperc-assessments-table'),
        ).toBeInTheDocument();
        expect(screen.getByText('IPERC-P01-MEC-2026')).toBeInTheDocument();
      });

      // Item rendered with calculated score
      expect(screen.getByText('Torneado de ejes')).toBeInTheDocument();
      expect(
        screen.getByText('Virutas calientes proyectadas'),
      ).toBeInTheDocument();
      expect(screen.getByText('Alto')).toBeInTheDocument();
    });

    it('renders PPE custody records and replacement action', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      fireEvent.click(screen.getByTestId('sig-tab-ppe'));

      await waitFor(() => {
        expect(screen.getByTestId('ppe-assignments-table')).toBeInTheDocument();
        expect(screen.getByText('worker-10')).toBeInTheDocument();
      });

      expect(
        screen.getByTestId(
          'btn-replace-ppe-asgn-11111111-1111-1111-1111-111111111111',
        ),
      ).toBeInTheDocument();
    });

    it('renders Waste records and allows disposal for authorized user', async () => {
      const disposeSpy = vi.spyOn(sigApi, 'disposeWaste').mockResolvedValue({
        ...mockWasteRecords[0],
        status: 'DISPOSED',
      });
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      fireEvent.click(screen.getByTestId('sig-tab-waste'));

      await waitFor(() => {
        expect(screen.getByTestId('waste-records-table')).toBeInTheDocument();
        expect(screen.getByText('45')).toBeInTheDocument();
        expect(screen.getByText(/LITROS/i)).toBeInTheDocument();
      });

      const disposeBtn = screen.getByTestId(
        'btn-dispose-waste-wr-11111111-1111-1111-1111-111111111111',
      );
      fireEvent.click(disposeBtn);

      expect(screen.getByTestId('submit-dispose-waste')).toBeInTheDocument();
      fireEvent.click(screen.getByTestId('submit-dispose-waste'));

      await waitFor(() => {
        expect(disposeSpy).toHaveBeenCalledWith(
          'wr-11111111-1111-1111-1111-111111111111',
        );
      });
    });

    it('displays concise identifiers with full UUID title tooltip and no fabricated prefixes', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());
      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      // Check Event ID presentation: concise slice without EV- prefix
      const eventCodeCell = screen.getAllByTestId('cell-event-code')[0];
      expect(eventCodeCell.textContent).toMatch(/ev-11111/);
      expect(eventCodeCell.textContent).not.toMatch(/^EV-/);
      expect(eventCodeCell).toHaveAttribute(
        'title',
        'ev-11111111-1111-1111-1111-111111111111',
      );
    });

    it('renders Meca-PRO MVP 4-band risk scoring policy without statutory compliance claims', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());
      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('events-tab')).toBeInTheDocument();
      });

      fireEvent.click(screen.getByTestId('sig-tab-iperc'));

      await waitFor(() => {
        expect(screen.getByTestId('iperc-tab')).toBeInTheDocument();
      });

      // Must state MVP risk evaluation policy and NOT claim Ley 29783 compliance
      expect(
        screen.getByText(/Política de evaluación de riesgos Meca-PRO MVP/i),
      ).toBeInTheDocument();
      expect(screen.queryByText(/conforme a Ley 29783/i)).toBeNull();
    });

    it('valida campos obligatorios, recarga áreas al cambiar planta y cierra con Cancelar o Escape sin registrar', async () => {
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());
      const createSpy = vi.spyOn(sigApi, 'createEvent');
      const areasSpy = vi.spyOn(organizationApi, 'getPlantAreas');

      render(<SigWorkspacePage />);

      await waitFor(() => {
        expect(screen.getByTestId('btn-open-create-event')).toBeInTheDocument();
      });

      fireEvent.click(screen.getByTestId('btn-open-create-event'));
      const dialog = await screen.findByRole('dialog');
      expect(screen.getByTestId('input-event-title')).toHaveFocus();

      // Enviar vacío muestra error de validación y no llama al API
      fireEvent.click(screen.getByTestId('submit-create-event'));
      expect(await screen.findByTestId('create-event-error')).toHaveTextContent(
        'Complete todos los campos obligatorios (*).',
      );
      expect(createSpy).not.toHaveBeenCalled();

      // Cambiar planta dispara recarga de áreas dependientes
      fireEvent.change(screen.getByTestId('select-event-plant'), {
        target: { value: 'plant-1' },
      });
      await waitFor(() => {
        expect(areasSpy).toHaveBeenCalledWith('plant-1');
      });

      // Cancelar cierra sin registrar
      fireEvent.click(screen.getByTestId('cancel-create-event'));
      await waitFor(() => {
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
      });
      expect(createSpy).not.toHaveBeenCalled();

      // Reabrir limpia error previo y permite cerrar con Escape
      fireEvent.click(screen.getByTestId('btn-open-create-event'));
      expect(await screen.findByRole('dialog')).toBeInTheDocument();
      expect(
        screen.queryByTestId('create-event-error'),
      ).not.toBeInTheDocument();

      fireEvent.keyDown(window, { key: 'Escape' });
      await waitFor(() => {
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
      });
      expect(dialog).not.toBeInTheDocument();
      expect(createSpy).not.toHaveBeenCalled();
    });

    it('muestra etiquetas en español para CLOSED y LOW en EventDetailModal, respeta acciones por estado/permiso y navega a Ver acciones', async () => {
      const closedLowEvent = {
        ...mockEvents[0],
        id: 'ev-closed-low',
        status: 'CLOSED' as const,
        severity: 'LOW' as const,
        title: 'Orden y limpieza en pasillo',
        description: 'Se detectó caja obstruyendo paso peatonal.',
        immediateAction: 'Se retiró la caja.',
        closedAt: '2026-10-11T12:00:00Z',
      };
      vi.spyOn(sigApi, 'getEvents').mockResolvedValue([
        mockEvents[0],
        closedLowEvent,
      ]);
      vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());

      render(<SigWorkspacePage />);

      // Evento CLOSED + LOW
      const viewClosedBtn = await screen.findByTestId(
        'btn-view-event-ev-closed-low',
      );
      fireEvent.click(viewClosedBtn);

      const modal = await screen.findByTestId('event-detail-modal');
      expect(modal).toHaveTextContent('Detalle de evento');
      expect(modal).toHaveTextContent('Orden y limpieza en pasillo');
      expect(screen.getByTestId('event-detail-status-badge')).toHaveTextContent(
        'Cerrado',
      );
      expect(
        screen.getByTestId('event-detail-severity-badge'),
      ).toHaveTextContent('Baja (Leve)');
      expect(
        screen.queryByTestId('detail-start-investigation-btn'),
      ).not.toBeInTheDocument();

      // Ver acciones cierra el modal y cambia a la pestaña Acciones
      fireEvent.click(screen.getByTestId('event-detail-view-actions'));
      await waitFor(() => {
        expect(
          screen.queryByTestId('event-detail-modal'),
        ).not.toBeInTheDocument();
        expect(screen.getByTestId('actions-tab')).toBeInTheDocument();
      });

      // Volver a Eventos y abrir evento REPORTED (muestra Iniciar investigación y Desestimar)
      fireEvent.click(screen.getByTestId('sig-tab-events'));
      fireEvent.click(
        await screen.findByTestId(`btn-view-event-${mockEvents[0].id}`),
      );
      expect(
        await screen.findByTestId('detail-start-investigation-btn'),
      ).toBeInTheDocument();
      expect(
        screen.getByTestId('detail-dismiss-event-btn'),
      ).toBeInTheDocument();

      fireEvent.click(screen.getByTestId('event-detail-close-btn'));
      await waitFor(() => {
        expect(
          screen.queryByTestId('event-detail-modal'),
        ).not.toBeInTheDocument();
      });
    });
  });
});
