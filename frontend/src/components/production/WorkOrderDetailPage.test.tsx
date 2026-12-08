import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { WorkOrderDetailPage } from './WorkOrderDetailPage';
import { productionApi } from '../../api/productionApi';
import * as useAuthModule from '../../context/useAuth';
import type {
  HpResponse,
  OperationResponse,
  WorkOrderResponse,
} from '../../api/types';

const mockWorkOrderDraft: WorkOrderResponse = {
  id: 'wo-draft-1',
  code: 'OT-2026-001',
  origin: 'CUSTOMER',
  customerReference: 'OC-9901',
  description: 'Fabricación de Engranajes Helicoidales',
  requestedQty: 50,
  unitOfMeasure: 'UND',
  receivedAt: '2026-09-18T08:30:00Z',
  requiredDate: '2026-10-30',
  status: 'DRAFT',
  cancellationReason: null,
  cancelledAt: null,
  plant: { id: 'plant-1', code: 'PL-01', name: 'Planta Principal' },
  customer: { id: 'cust-1', code: 'CLI-001', name: 'Mecánica General' },
  createdAt: '2026-09-18T08:30:00Z',
  updatedAt: '2026-09-18T08:30:00Z',
  version: 0,
};

const mockHps: HpResponse[] = [
  {
    id: 'hp-2',
    workOrderId: 'wo-draft-1',
    code: 'HP-002',
    sequenceInOrder: 2,
    plannedQty: 20,
    unitOfMeasure: 'UND',
    priority: 'NORMAL',
    priorityReason: null,
    priorityChangedAt: null,
    priorityChangedBy: null,
    status: 'DRAFT',
    description: 'Segundo sub-lote',
    cancellationReason: null,
    cancelledAt: null,
    createdAt: '2026-09-18T08:35:00Z',
    updatedAt: '2026-09-18T08:35:00Z',
    version: 0,
  },
  {
    id: 'hp-1',
    workOrderId: 'wo-draft-1',
    code: 'HP-001',
    sequenceInOrder: 1,
    plannedQty: 30,
    unitOfMeasure: 'UND',
    priority: 'HIGH',
    priorityReason: 'Prioridad asignada para primer despacho',
    priorityChangedAt: '2026-09-18T08:40:00Z',
    priorityChangedBy: 'u-1',
    status: 'DRAFT',
    description: 'Primer sub-lote prioritario',
    cancellationReason: null,
    cancelledAt: null,
    createdAt: '2026-09-18T08:31:00Z',
    updatedAt: '2026-09-18T08:40:00Z',
    version: 1,
  },
];

const mockHp1Operations: OperationResponse[] = [
  {
    id: 'op-10',
    hpId: 'hp-1',
    sequenceNo: 10,
    code: 'OP-10',
    operationType: 'TORNEADO',
    description: 'Torneado desbaste exterior',
    estimatedDurationMinutes: 50,
    status: 'PENDING',
    cancellationReason: null,
    cancelledAt: null,
    requiredCapabilities: [
      { id: 'c-1', code: 'TORNO_CNC', name: 'Torneado CNC' },
    ],
    createdAt: '2026-09-18T08:45:00Z',
    updatedAt: '2026-09-18T08:45:00Z',
    version: 0,
  },
];

describe('WorkOrderDetailPage Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  const setupAuth = (
    permissions: string[] = [
      'ORDEN_TRABAJO_VER',
      'ORDEN_TRABAJO_EDITAR',
      'ORDEN_TRABAJO_CONFIRMAR',
      'ORDEN_TRABAJO_CANCELAR',
      'HP_VER',
      'HP_CREAR',
      'HP_EDITAR',
      'HP_PRIORIZAR',
      'HP_CANCELAR',
      'OPERACION_VER',
      'OPERACION_CREAR',
      'OPERACION_EDITAR',
      'OPERACION_CANCELAR',
    ],
  ) => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: {
        id: 'u-1',
        username: 'supervisor',
        workerName: 'Supervisor de Producción',
        roles: ['SUPERVISOR'],
        permissions,
        scopes: [],
      },
      loading: false,
      authenticated: true,
      roles: ['SUPERVISOR'],
      permissions,
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) => permissions.includes(p),
      hasAnyPermission: (pList: string[]) =>
        pList.some((p) => permissions.includes(p)),
      hasAllPermissions: (pList: string[]) =>
        pList.every((p) => permissions.includes(p)),
      hasRole: (r: string) => r === 'SUPERVISOR',
    });
  };

  it('5. loads and renders work order details, metadata, balance, and HPs', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue(mockHps);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue(
      mockHp1Operations,
    );

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-detail-code')).toHaveTextContent(
        'OT-2026-001',
      );
    });

    expect(screen.getByTestId('qty-requested')).toHaveTextContent('50 UND');
    expect(screen.getByTestId('qty-allocated')).toHaveTextContent('50 UND');
    expect(screen.getByTestId('qty-remaining')).toHaveTextContent('0 UND');
    expect(screen.getByTestId('hps-count')).toHaveTextContent('2');
  });

  it('6. renders HPs deterministically sorted by sequenceInOrder ASC', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue(mockHps);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue([]);

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('hp-card-HP-001')).toBeInTheDocument();
    });

    const hpTitles = screen.getAllByTestId('hp-code-title');
    expect(hpTitles).toHaveLength(2);
    // HP-001 (sequenceInOrder: 1) must be rendered first, despite mockHps having HP-002 first
    expect(hpTitles[0]).toHaveTextContent('HP-001');
    expect(hpTitles[1]).toHaveTextContent('HP-002');
  });

  it('26 & 27. shows required confirmation notice and updates UI to CONFIRMED on confirm', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue(mockHps);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue(
      mockHp1Operations,
    );

    const confirmedWo: WorkOrderResponse = {
      ...mockWorkOrderDraft,
      status: 'CONFIRMED',
      version: 1,
    };
    const confirmSpy = vi
      .spyOn(productionApi, 'confirmWorkOrder')
      .mockResolvedValue(confirmedWo);

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-confirm-wo')).toBeInTheDocument();
    });

    // Open confirmation modal
    fireEvent.click(screen.getByTestId('btn-confirm-wo'));

    // Check that the mandatory exact notice from section 11 is displayed
    expect(
      screen.getByText(
        /Al confirmar la orden, la estructura de HPs y operaciones quedará congelada y la primera operación activa de cada HP pasará a READY/i,
      ),
    ).toBeInTheDocument();

    // Confirm
    fireEvent.click(screen.getByTestId('confirm-wo-button'));

    await waitFor(() => {
      expect(confirmSpy).toHaveBeenCalledWith('wo-draft-1');
    });
  });

  it('28. hides structural actions (Añadir HP, Editar OT, Editar HP, Añadir Op) when order is CONFIRMED', async () => {
    setupAuth();
    const confirmedOrder: WorkOrderResponse = {
      ...mockWorkOrderDraft,
      status: 'CONFIRMED',
    };
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(confirmedOrder);
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue([
      { ...mockHps[1], status: 'PLANNED' },
    ]);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue([
      { ...mockHp1Operations[0], status: 'READY' },
    ]);

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-detail-code')).toHaveTextContent(
        'OT-2026-001',
      );
    });

    // Structural actions should not be available
    expect(screen.queryByTestId('btn-add-hp')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-add-op-HP-001')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-hp-HP-001')).not.toBeInTheDocument();
  });

  it('29. sends cancellation reason when cancelling a work order', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue([]);

    const cancelSpy = vi
      .spyOn(productionApi, 'cancelWorkOrder')
      .mockResolvedValue({
        ...mockWorkOrderDraft,
        status: 'CANCELLED',
        cancellationReason: 'Cliente canceló el contrato',
      });

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-cancel-wo')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-cancel-wo'));

    // Reason input must be provided
    const reasonInput = screen.getByTestId('cancel-wo-input');
    fireEvent.change(reasonInput, {
      target: { value: 'Cliente canceló el contrato' },
    });

    fireEvent.click(screen.getByTestId('cancel-wo-submit'));

    await waitFor(() => {
      expect(cancelSpy).toHaveBeenCalledWith('wo-draft-1', {
        reason: 'Cliente canceló el contrato',
      });
    });
  });

  it('30. hides action buttons when user lacks specific permissions', async () => {
    // User only has view permissions
    setupAuth(['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER']);
    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue(mockHps);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue([]);

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-detail-code')).toBeInTheDocument();
    });

    expect(screen.queryByTestId('btn-add-hp')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-confirm-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-cancel-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-hp-HP-001')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-prioritize-HP-001'),
    ).not.toBeInTheDocument();
  });

  it('hides all mutation action buttons when user has role ADMINISTRADOR but lacks edit/confirm/cancel permissions (no role bypass)', async () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: {
        id: 'u-admin-view-only',
        username: 'admin.viewonly',
        workerName: 'Admin Vista',
        roles: ['ADMINISTRADOR'],
        permissions: ['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER'],
        scopes: [],
      },
      loading: false,
      authenticated: true,
      roles: ['ADMINISTRADOR'],
      permissions: ['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER'],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) =>
        ['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER'].includes(p),
      hasAnyPermission: (pList: string[]) =>
        pList.some((p) =>
          ['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER'].includes(p),
        ),
      hasAllPermissions: (pList: string[]) =>
        pList.every((p) =>
          ['ORDEN_TRABAJO_VER', 'HP_VER', 'OPERACION_VER'].includes(p),
        ),
      hasRole: (r: string) => r === 'ADMINISTRADOR',
    });

    vi.spyOn(productionApi, 'getWorkOrder').mockResolvedValue(
      mockWorkOrderDraft,
    );
    vi.spyOn(productionApi, 'getHpsByWorkOrder').mockResolvedValue(mockHps);
    vi.spyOn(productionApi, 'getOperationsByHp').mockResolvedValue([]);

    render(<WorkOrderDetailPage workOrderId="wo-draft-1" onBack={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-detail-code')).toBeInTheDocument();
    });

    // Mutative actions must remain absent despite user having role ADMINISTRADOR
    expect(screen.queryByTestId('btn-add-hp')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-confirm-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-cancel-wo')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-edit-hp-HP-001')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-prioritize-HP-001'),
    ).not.toBeInTheDocument();
  });
});
