import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { WorkOrderListPage } from './WorkOrderListPage';
import { productionApi } from '../../api/productionApi';
import { organizationApi } from '../../api/organization';
import * as useAuthModule from '../../context/useAuth';
import type { Plant, WorkOrderResponse } from '../../api/types';

const mockPlants: Plant[] = [
  {
    id: 'plant-1',
    companyId: 'comp-1',
    code: 'PL-01',
    name: 'Planta Principal',
    status: 'ACTIVA',
  },
  {
    id: 'plant-2',
    companyId: 'comp-1',
    code: 'PL-02',
    name: 'Planta Mecanizado',
    status: 'ACTIVA',
  },
];

const mockWorkOrders: WorkOrderResponse[] = [
  {
    id: 'wo-1',
    code: 'OT-DEMO-001',
    origin: 'CUSTOMER',
    customerReference: 'OC-54321',
    description: 'Eje principal de turbina hidráulica',
    requestedQty: 40,
    unitOfMeasure: 'UND',
    receivedAt: '2026-09-18T08:00:00Z',
    requiredDate: '2026-10-15',
    status: 'CONFIRMED',
    cancellationReason: null,
    cancelledAt: null,
    plant: { id: 'plant-1', code: 'PL-01', name: 'Planta Principal' },
    customer: { id: 'cust-1', code: 'CLI-001', name: 'Hidráulica Andina' },
    createdAt: '2026-09-18T08:00:00Z',
    updatedAt: '2026-09-18T08:00:00Z',
    version: 1,
  },
  {
    id: 'wo-2',
    code: 'OT-INT-001',
    origin: 'INTERNAL',
    customerReference: null,
    description: 'Bujes de bronce estándar en stock',
    requestedQty: 100,
    unitOfMeasure: 'PZA',
    receivedAt: null,
    requiredDate: null,
    status: 'DRAFT',
    cancellationReason: null,
    cancelledAt: null,
    plant: { id: 'plant-2', code: 'PL-02', name: 'Planta Mecanizado' },
    customer: null,
    createdAt: '2026-09-18T09:00:00Z',
    updatedAt: '2026-09-18T09:00:00Z',
    version: 0,
  },
];

describe('WorkOrderListPage Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
  });

  const setupAuth = (
    permissions: string[] = ['ORDEN_TRABAJO_VER', 'ORDEN_TRABAJO_CREAR'],
  ) => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: {
        id: 'u-1',
        username: 'supervisor',
        workerName: 'Supervisor de Planta',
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

  it('1. displays loading state while fetching work orders', () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockReturnValue(
      new Promise(() => {}),
    );

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);
    expect(
      screen.getByText(/Cargando catálogo de órdenes de trabajo.../i),
    ).toBeInTheDocument();
  });

  it('2. renders populated work order list with metadata, plant, customer, status and quantities', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('work-orders-list')).toBeInTheDocument();
    });

    expect(screen.getAllByText('OT-DEMO-001').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('OT-INT-001')).toBeInTheDocument();

    expect(screen.getByTestId('wo-qty-OT-DEMO-001')).toHaveTextContent(
      '40 UND',
    );
    expect(screen.getByTestId('wo-qty-OT-INT-001')).toHaveTextContent(
      '100 PZA',
    );

    expect(
      screen.getAllByText(/Hidráulica Andina/i).length,
    ).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Interno/i)).toBeInTheDocument();
  });

  it('3. displays empty state when no work orders match filters', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue([]);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(
        screen.getByText(
          'No hay órdenes de trabajo para los filtros seleccionados.',
        ),
      ).toBeInTheDocument();
    });
  });

  it('4. displays error state when API call fails', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockRejectedValue(
      new Error('Error de conexión con el servidor MES'),
    );

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        /Error de conexión con el servidor MES/i,
      );
    });
  });

  it('30. hides "+ Nueva OT" button when user lacks ORDEN_TRABAJO_CREAR permission', async () => {
    setupAuth(['ORDEN_TRABAJO_VER']); // only view permission, no create
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('work-orders-list')).toBeInTheDocument();
    });

    expect(screen.queryByTestId('btn-new-work-order')).not.toBeInTheDocument();
  });

  it('hides "+ Nueva OT" button when user has role ADMINISTRADOR but lacks ORDEN_TRABAJO_CREAR permission (no role bypass)', async () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      user: {
        id: 'u-admin-no-create',
        username: 'admin.limited',
        workerName: 'Admin Limitado',
        roles: ['ADMINISTRADOR'],
        permissions: ['ORDEN_TRABAJO_VER'],
        scopes: [],
      },
      loading: false,
      authenticated: true,
      roles: ['ADMINISTRADOR'],
      permissions: ['ORDEN_TRABAJO_VER'],
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (p: string) => p === 'ORDEN_TRABAJO_VER',
      hasAnyPermission: (pList: string[]) =>
        pList.includes('ORDEN_TRABAJO_VER'),
      hasAllPermissions: (pList: string[]) =>
        pList.length === 1 && pList[0] === 'ORDEN_TRABAJO_VER',
      hasRole: (r: string) => r === 'ADMINISTRADOR',
    });

    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('work-orders-list')).toBeInTheDocument();
    });

    expect(screen.queryByTestId('btn-new-work-order')).not.toBeInTheDocument();
  });

  it('34. renders responsive layout using flex/cards without rigid <table> elements', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);

    const { container } = render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('work-orders-list')).toBeInTheDocument();
    });

    // Ensure the DOM does not rely on a rigid horizontal <table> that overflows on small screens
    expect(container.querySelector('table')).toBeNull();
  });

  it('navigates to detail page when clicking Ver Detalle on selected order', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);
    const onSelect = vi.fn();

    render(<WorkOrderListPage onSelectOrder={onSelect} />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-view-OT-DEMO-001')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-view-OT-DEMO-001'));
    expect(onSelect).toHaveBeenCalledWith('wo-1');
  });

  it('selecting an order updates preview panel without navigating until Ver Detalle is clicked', async () => {
    setupAuth();
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(mockWorkOrders);
    const onSelect = vi.fn();

    render(<WorkOrderListPage onSelectOrder={onSelect} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-row-OT-INT-001')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('wo-row-OT-INT-001'));

    expect(onSelect).not.toHaveBeenCalled();
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'OT-INT-001',
    );
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'Bujes de bronce estándar en stock',
    );

    fireEvent.click(screen.getByTestId('btn-view-OT-INT-001'));
    expect(onSelect).toHaveBeenCalledWith('wo-2');
  });

  it('preserves selection when still present after refresh and shows clear state if unavailable', async () => {
    setupAuth();
    const getOrdersSpy = vi
      .spyOn(productionApi, 'getWorkOrders')
      .mockResolvedValueOnce(mockWorkOrders)
      .mockResolvedValueOnce([mockWorkOrders[1]])
      .mockResolvedValueOnce([mockWorkOrders[0]]);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-row-OT-INT-001')).toBeInTheDocument();
    });

    // Select second order
    fireEvent.click(screen.getByTestId('wo-row-OT-INT-001'));
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'OT-INT-001',
    );

    // Refresh where second order is still present -> preserved
    fireEvent.click(screen.getByTestId('filter-refresh-btn'));
    await waitFor(() => {
      expect(getOrdersSpy).toHaveBeenCalledTimes(2);
    });
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'OT-INT-001',
    );

    // Refresh where second order is no longer present -> clear unavailable state
    fireEvent.click(screen.getByTestId('filter-refresh-btn'));
    await waitFor(() => {
      expect(
        screen.getByTestId('wo-selection-unavailable'),
      ).toBeInTheDocument();
    });
  });

  it('paginates at 5 orders per page, supports direct page navigation, and keeps selected order detail coherent across pages', async () => {
    setupAuth();
    const manyOrders: WorkOrderResponse[] = Array.from(
      { length: 12 },
      (_, idx) => ({
        ...mockWorkOrders[0],
        id: `wo-${idx + 1}`,
        code: `OT-PAGE-${String(idx + 1).padStart(2, '0')}`,
        description: `Descripción orden ${idx + 1}`,
      }),
    );
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(manyOrders);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-pagination')).toBeInTheDocument();
    });

    // Page 1 shows 5 items (OT-PAGE-01 .. OT-PAGE-05)
    expect(screen.getByTestId('wo-pagination-info')).toHaveTextContent(
      '1–5 de 12',
    );
    expect(screen.getByTestId('wo-prev-page-btn')).toBeDisabled();
    expect(screen.getByTestId('wo-next-page-btn')).not.toBeDisabled();
    expect(screen.getByTestId('wo-row-OT-PAGE-01')).toBeInTheDocument();
    expect(screen.getByTestId('wo-row-OT-PAGE-05')).toBeInTheDocument();
    expect(screen.queryByTestId('wo-row-OT-PAGE-06')).not.toBeInTheDocument();

    // Navigate to Page 2 via Siguiente -> OT-PAGE-01 remains selected in preview
    fireEvent.click(screen.getByTestId('wo-next-page-btn'));
    expect(screen.getByTestId('wo-pagination-info')).toHaveTextContent(
      '6–10 de 12',
    );
    expect(screen.getByTestId('wo-row-OT-PAGE-06')).toBeInTheDocument();
    expect(screen.getByTestId('wo-row-OT-PAGE-10')).toBeInTheDocument();
    expect(screen.queryByTestId('wo-row-OT-PAGE-11')).not.toBeInTheDocument();
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'OT-PAGE-01',
    );

    // Jump directly to Page 3 via page button
    fireEvent.click(screen.getByTestId('wo-page-btn-3'));
    expect(screen.getByTestId('wo-pagination-info')).toHaveTextContent(
      '11–12 de 12',
    );
    expect(screen.getByTestId('wo-next-page-btn')).toBeDisabled();
    expect(screen.getByTestId('wo-row-OT-PAGE-11')).toBeInTheDocument();
    expect(screen.getByTestId('wo-row-OT-PAGE-12')).toBeInTheDocument();

    // Select an order on Page 3
    fireEvent.click(screen.getByTestId('wo-row-OT-PAGE-12'));
    expect(screen.getByTestId('wo-preview-panel')).toHaveTextContent(
      'OT-PAGE-12',
    );
  });

  it('searches across all orders before paginating, resets to page 1, and handles empty search results', async () => {
    setupAuth();
    const manyOrders: WorkOrderResponse[] = Array.from(
      { length: 12 },
      (_, idx) => ({
        ...mockWorkOrders[0],
        id: `wo-${idx + 1}`,
        code: `OT-LIST-${String(idx + 1).padStart(2, '0')}`,
        description:
          idx === 11 ? 'Pieza especial de titanio' : `Eje estándar ${idx + 1}`,
      }),
    );
    vi.spyOn(productionApi, 'getWorkOrders').mockResolvedValue(manyOrders);

    render(<WorkOrderListPage onSelectOrder={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByTestId('wo-pagination')).toBeInTheDocument();
    });

    // Move to page 2 first
    fireEvent.click(screen.getByTestId('wo-next-page-btn'));
    expect(screen.getByTestId('wo-pagination-info')).toHaveTextContent(
      '6–10 de 12',
    );

    // Search for an item that was on page 3 -> resets to page 1 and finds it
    fireEvent.change(screen.getByTestId('wo-search-input'), {
      target: { value: 'titanio' },
    });
    expect(screen.getByTestId('wo-list-count')).toHaveTextContent('1');
    expect(screen.getByTestId('wo-row-OT-LIST-12')).toBeInTheDocument();
    expect(screen.queryByTestId('wo-pagination')).not.toBeInTheDocument();

    // Since OT-LIST-01 was selected and is no longer in filtered results, preview shows unavailable state
    expect(screen.getByTestId('wo-selection-unavailable')).toBeInTheDocument();

    // Search with no results -> shows empty search state
    fireEvent.change(screen.getByTestId('wo-search-input'), {
      target: { value: 'INEXISTENTE-999' },
    });
    expect(screen.getByTestId('wo-search-empty')).toBeInTheDocument();

    // Clear search -> restores full list
    fireEvent.click(screen.getByTestId('wo-search-clear-btn'));
    expect(screen.getByTestId('wo-list-count')).toHaveTextContent('12');
  });
});
