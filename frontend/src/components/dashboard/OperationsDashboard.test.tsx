import { fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { OperationsDashboard } from './OperationsDashboard';

vi.mock('../../api/resources', () => ({
  resourcesApi: { getMachines: vi.fn() },
}));
vi.mock('../../api/productionApi', () => ({
  productionApi: { getWorkOrders: vi.fn() },
}));
vi.mock('../../api/maintenanceApi', () => ({
  maintenanceApi: { listFailureReports: vi.fn() },
}));
vi.mock('../../api/warehouseApi', () => ({
  warehouseApi: { getStock: vi.fn() },
}));
import { resourcesApi } from '../../api/resources';
import { productionApi } from '../../api/productionApi';
import { maintenanceApi } from '../../api/maintenanceApi';
import { warehouseApi } from '../../api/warehouseApi';

describe('OperationsDashboard', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(resourcesApi.getMachines).mockResolvedValue([
      {
        id: '1',
        companyId: 'c',
        code: 'M-1',
        name: 'Torno',
        machineType: 'CNC',
        active: true,
        operationalStatus: 'EN_PRODUCCION',
        currentLocation: { plantId: 'p' },
      },
      {
        id: '2',
        companyId: 'c',
        code: 'M-2',
        name: 'Fresa',
        machineType: 'CNC',
        active: true,
        operationalStatus: 'OPERATIVA',
        currentLocation: { plantId: 'other' },
      },
    ]);
    vi.mocked(productionApi.getWorkOrders).mockResolvedValue([]);
    vi.mocked(maintenanceApi.listFailureReports).mockResolvedValue([]);
    vi.mocked(warehouseApi.getStock).mockResolvedValue([]);
  });

  it('shows scoped machine data and chart labels', async () => {
    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines
        canOrders
        canMaintenance
        onNavigate={vi.fn()}
      />,
    );
    expect(await screen.findByText('Torno')).toBeInTheDocument();
    expect(screen.queryByText('Fresa')).not.toBeInTheDocument();
    expect(screen.getByText('Estado de máquinas')).toBeInTheDocument();
    expect(screen.getByText('Órdenes por estado')).toBeInTheDocument();
    expect(productionApi.getWorkOrders).toHaveBeenCalledWith({ plantId: 'p' });
  });

  it('shows machines without waiting for a slow orders request', async () => {
    vi.mocked(productionApi.getWorkOrders).mockReturnValue(
      new Promise(() => {}),
    );
    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines
        canOrders
        canMaintenance={false}
        onNavigate={vi.fn()}
      />,
    );

    expect(await screen.findByText('Torno')).toBeVisible();
    expect(screen.getByText('Cargando órdenes…')).toBeVisible();
  });

  it('does not request data without permissions', async () => {
    render(
      <OperationsDashboard
        name="Ana"
        scope={null}
        canMachines={false}
        canOrders={false}
        canMaintenance={false}
        onNavigate={vi.fn()}
      />,
    );
    expect(
      await screen.findByText(/No tienes módulos disponibles/),
    ).toBeInTheDocument();
    expect(resourcesApi.getMachines).not.toHaveBeenCalled();
    expect(productionApi.getWorkOrders).not.toHaveBeenCalled();
    expect(maintenanceApi.listFailureReports).not.toHaveBeenCalled();
    expect(warehouseApi.getStock).not.toHaveBeenCalled();
  });

  it('filters recent orders from the status chart and restores the full list', async () => {
    const order = {
      origin: 'INTERNAL' as const,
      description: 'Fabricación de ejes',
      requestedQty: 10,
      unitOfMeasure: 'UND',
      plant: { id: 'p', code: 'PL-02', name: 'Mecanizado' },
      createdAt: '2026-12-03T10:00:00Z',
      updatedAt: '2026-12-03T10:00:00Z',
      version: 0,
    };
    vi.mocked(productionApi.getWorkOrders).mockResolvedValue([
      { ...order, id: '1', code: 'OT-BORRADOR', status: 'DRAFT' },
      { ...order, id: '2', code: 'OT-EN-CURSO', status: 'IN_PRODUCTION' },
    ]);

    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines={false}
        canOrders
        canMaintenance={false}
        onNavigate={vi.fn()}
      />,
    );
    expect(await screen.findByText('OT-EN-CURSO')).toBeVisible();
    const filter = screen.getByRole('button', { name: /^Borrador/ });
    fireEvent.click(filter);
    expect(filter).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('OT-BORRADOR')).toBeVisible();
    expect(screen.queryByText('OT-EN-CURSO')).not.toBeInTheDocument();
    const emptyFilter = screen.getByRole('button', { name: /^Finalizadas/ });
    expect(emptyFilter).toBeDisabled();
    fireEvent.click(emptyFilter);
    expect(filter).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('OT-BORRADOR')).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent(
      'Borrador · 1 de 2 órdenes',
    );
    fireEvent.click(screen.getByRole('button', { name: 'Ver todas' }));
    expect(filter).toHaveAttribute('aria-pressed', 'false');
    expect(screen.getByText('OT-EN-CURSO')).toBeVisible();
  });

  it('shows stock loading errors rather than reporting an empty inventory', async () => {
    vi.mocked(warehouseApi.getStock).mockRejectedValue(
      new Error('unavailable'),
    );
    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines={false}
        canOrders={false}
        canMaintenance={false}
        canWarehouse
        onNavigate={vi.fn()}
      />,
    );
    expect(
      await screen.findByText('No se pudo cargar el inventario.'),
    ).toBeInTheDocument();
    expect(warehouseApi.getStock).toHaveBeenCalledWith({
      plantId: 'p',
      lowStock: true,
    });
  });

  it('filters machines by legend/segment, shows hover/focus percentage, and resets with Ver todas', async () => {
    const onNavigate = vi.fn();
    vi.mocked(resourcesApi.getMachines).mockResolvedValue([
      {
        id: '1',
        companyId: 'c',
        code: 'M-1',
        name: 'Torno Alpha',
        machineType: 'CNC',
        active: true,
        operationalStatus: 'EN_PRODUCCION',
        currentLocation: { plantId: 'p', workstationCode: 'EST-01' },
      },
      {
        id: '2',
        companyId: 'c',
        code: 'M-2',
        name: 'Fresa Beta',
        machineType: 'CNC',
        active: true,
        operationalStatus: 'EN_PRODUCCION',
        currentLocation: { plantId: 'p', workstationCode: 'EST-02' },
      },
      {
        id: '3',
        companyId: 'c',
        code: 'M-3',
        name: 'Prensa Gamma',
        machineType: 'PRE',
        active: true,
        operationalStatus: 'OPERATIVA',
        currentLocation: { plantId: 'p', workstationCode: 'EST-03' },
      },
      {
        id: '4',
        companyId: 'c',
        code: 'M-4',
        name: 'Taladro Delta',
        machineType: 'TAL',
        active: true,
        operationalStatus: 'MANTENIMIENTO',
        currentLocation: { plantId: 'p', workstationCode: 'EST-04' },
      },
    ]);

    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines
        canOrders={false}
        canMaintenance={false}
        onNavigate={onNavigate}
      />,
    );

    expect(await screen.findByText('Torno Alpha')).toBeInTheDocument();
    const machineCard = screen
      .getByRole('heading', { name: 'Estado de máquinas' })
      .closest('section')!;

    // Preview limit indicator when more than 3 machines exist
    expect(
      within(machineCard).getByText('Mostrando 3 de 4 máquinas'),
    ).toBeInTheDocument();
    expect(
      within(machineCard).queryByText('Taladro Delta'),
    ).not.toBeInTheDocument();

    const legend = within(machineCard).getByRole('list', {
      name: 'Leyenda de estado de máquinas',
    });

    // Zero-machine state button is disabled
    const detenidasBtn = within(legend).getByRole('button', {
      name: /Detenidas/i,
    });
    expect(detenidasBtn).toBeDisabled();

    // Focusing/hovering a legend button shows state, count, and percentage of active fleet
    const mantBtn = within(legend).getByRole('button', {
      name: /Mantenimiento/i,
    });
    const readout = within(machineCard).getByRole('status');
    expect(readout).toHaveTextContent('Selecciona un estado para filtrar.');
    fireEvent.mouseEnter(mantBtn);
    expect(readout).toHaveTextContent('Mantenimiento: 1 máquina (25%)');
    fireEvent.mouseLeave(mantBtn);
    expect(readout).toHaveTextContent('Selecciona un estado para filtrar.');
    fireEvent.focus(mantBtn);
    expect(readout).toHaveTextContent('Mantenimiento: 1 máquina (25%)');
    fireEvent.blur(mantBtn);
    expect(readout).toHaveTextContent('Selecciona un estado para filtrar.');

    // Selecting Mantenimiento via legend filters the list and keeps total (4) in the donut center
    fireEvent.click(mantBtn);
    expect(mantBtn).toHaveAttribute('aria-pressed', 'true');
    expect(within(machineCard).getByText('Taladro Delta')).toBeInTheDocument();
    expect(
      within(machineCard).queryByText('Torno Alpha'),
    ).not.toBeInTheDocument();
    expect(within(machineCard).getByText(/Filtro:/)).toHaveTextContent(
      'Filtro: Mantenimiento (1)',
    );
    expect(
      within(machineCard).getByText('4', {
        selector: '.ops-donut-center strong',
      }),
    ).toBeInTheDocument();

    // Selecting a donut segment also filters the list
    const operativaSlice = within(machineCard).getByRole('button', {
      name: /Operativas: 1 máquinas \(25%\)/i,
    });
    fireEvent.click(operativaSlice);
    expect(within(machineCard).getByText('Prensa Gamma')).toBeInTheDocument();
    expect(
      within(machineCard).queryByText('Taladro Delta'),
    ).not.toBeInTheDocument();
    expect(within(machineCard).getByText(/Filtro:/)).toHaveTextContent(
      'Filtro: Operativas (1)',
    );

    // Resetting with "Ver todas" restores the full list
    fireEvent.click(
      within(machineCard).getByRole('button', { name: 'Ver todas' }),
    );
    expect(within(machineCard).queryByText(/Filtro:/)).not.toBeInTheDocument();
    expect(within(machineCard).getByText('Torno Alpha')).toBeInTheDocument();
    expect(
      within(machineCard).getByText('Mostrando 3 de 4 máquinas'),
    ).toBeInTheDocument();

    // Recursos navigation remains available
    fireEvent.click(
      within(machineCard).getByRole('button', { name: /Ver recursos/i }),
    );
    expect(onNavigate).toHaveBeenCalledWith('resources');
  });

  it('shows empty fleet state when no active machines match scope', async () => {
    vi.mocked(resourcesApi.getMachines).mockResolvedValue([]);
    render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines
        canOrders={false}
        canMaintenance={false}
        onNavigate={vi.fn()}
      />,
    );

    expect(
      await screen.findByText('No hay máquinas activas en este contexto.'),
    ).toBeInTheDocument();
  });

  it('groups open failures, registered failures, and low stock in balanced ops-alerts grid across empty and populated states', async () => {
    const nowIso = new Date().toISOString();
    const baseFailure = {
      companyId: 'c',
      plantId: 'p',
      areaId: null,
      workstationId: null,
      operationExecutionId: null,
      downtimeEventId: null,
      category: 'MECANICA' as const,
      requiresMachineBlocking: false,
      reportedAt: nowIso,
      reportedByUserId: 'u-1',
      reportedByWorkerId: null,
      acknowledgedAt: null,
      acknowledgedByUserId: null,
      assignedToWorkerId: null,
      assignedAt: null,
      assignedByUserId: null,
      resolvedAt: null,
      resolvedByUserId: null,
      closedAt: null,
      closedByUserId: null,
      cancellationReason: null,
      cancelledAt: null,
      cancelledByUserId: null,
    };
    vi.mocked(maintenanceApi.listFailureReports).mockResolvedValue([
      {
        ...baseFailure,
        id: 'fr-1',
        code: 'FR-101',
        machineId: 'm-1',
        symptomDescription: 'Vibración anormal en husillo principal',
        severity: 'HIGH',
        status: 'REPORTED',
      },
      {
        ...baseFailure,
        id: 'fr-2',
        code: 'FR-102',
        machineId: 'm-2',
        symptomDescription: 'Fuga en circuito hidráulico',
        severity: 'MEDIUM',
        status: 'IN_PROGRESS',
      },
    ]);
    vi.mocked(warehouseApi.getStock).mockResolvedValue([
      {
        id: 'sb-1',
        warehouseId: 'wh-1',
        warehouseCode: 'ALM-01',
        storageLocationId: 'sl-1',
        storageLocationCode: 'EST-A1',
        itemId: 'it-1',
        itemCode: 'ROD-6205',
        itemName: 'Rodamiento SKF 6205',
        quantity: 2,
        availableQty: 2,
        lowStock: true,
      },
    ]);

    const onNavigate = vi.fn();
    const { container, rerender } = render(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p',
          areaId: null,
        }}
        canMachines={false}
        canOrders={false}
        canMaintenance
        canWarehouse
        onNavigate={onNavigate}
      />,
    );

    expect(await screen.findByText('FR-101')).toBeInTheDocument();
    expect(screen.getByText('FR-102')).toBeInTheDocument();
    expect(screen.getByText('Rodamiento SKF 6205')).toBeInTheDocument();

    const alertsGrid = container.querySelector('.ops-alerts');
    expect(alertsGrid).toBeInTheDocument();
    expect(
      container.querySelector('.ops-status-card--attention'),
    ).toBeInTheDocument();
    expect(
      alertsGrid?.querySelector('.ops-status-card--history'),
    ).toBeInTheDocument();
    expect(
      container.querySelector('.ops-status-card--stock'),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Ir a mantenimiento' }));
    fireEvent.click(screen.getByRole('button', { name: 'Ver almacén' }));
    expect(onNavigate).toHaveBeenCalledWith('maintenance');
    expect(onNavigate).toHaveBeenCalledWith('warehouse');

    // Zero failures and zero low stock
    vi.mocked(maintenanceApi.listFailureReports).mockResolvedValue([]);
    vi.mocked(warehouseApi.getStock).mockResolvedValue([]);
    rerender(
      <OperationsDashboard
        name="Ana"
        scope={{
          id: 's2',
          scopeType: 'PLANT',
          companyId: null,
          plantId: 'p2',
          areaId: null,
        }}
        canMachines={false}
        canOrders={false}
        canMaintenance
        canWarehouse
        onNavigate={onNavigate}
      />,
    );

    expect(
      await screen.findByText('Sin fallas abiertas en este contexto.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('No hay saldos bajo el mínimo en este contexto.'),
    ).toBeInTheDocument();
  });
});
