import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Plant, StorageLocation, Warehouse } from '../../../api/types';
import { CreateLocationModal } from '../components/CreateLocationModal';
import { CreateWarehouseModal } from '../components/CreateWarehouseModal';
import { WarehousesTab } from '../components/WarehousesTab';

const buildWarehouses = (count: number): Warehouse[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `wh-${padded}`,
      plantId: 'plant-1',
      code: `ALM-${padded}`,
      name: `Almacén ${padded}`,
      warehouseType: num % 2 === 0 ? 'RAW_MATERIALS' : 'GENERAL',
      active: num !== 3,
      createdAt: '2026-12-03T10:00:00Z',
      updatedAt: '2026-12-03T10:00:00Z',
    };
  });

const buildLocations = (count: number): StorageLocation[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `loc-${padded}`,
      warehouseId: num % 2 === 0 ? 'wh-02' : 'wh-01',
      code: `UBI-${padded}`,
      name: `Estantería ${padded}`,
      active: num !== 4,
      createdAt: '2026-12-03T10:00:00Z',
      updatedAt: '2026-12-03T10:00:00Z',
    };
  });

const mockPlants: Plant[] = [
  {
    id: 'plant-1',
    companyId: 'comp-1',
    code: 'PLT-01',
    name: 'Planta Norte',
    status: 'ACTIVA',
  },
];

describe('WarehousesTab', () => {
  it('muestra estado de carga y error con reintento', () => {
    const { rerender } = render(
      <WarehousesTab
        warehouses={[]}
        locations={[]}
        loading={true}
        canManageWarehouses={true}
        onOpenCreateWarehouse={vi.fn()}
        onOpenCreateLocation={vi.fn()}
      />,
    );
    expect(
      screen.getByText('Cargando almacenes y ubicaciones...'),
    ).toBeInTheDocument();

    const onRetry = vi.fn();
    rerender(
      <WarehousesTab
        warehouses={[]}
        locations={[]}
        loading={false}
        error="Error al cargar almacenes"
        onRetry={onRetry}
        canManageWarehouses={true}
        onOpenCreateWarehouse={vi.fn()}
        onOpenCreateLocation={vi.fn()}
      />,
    );
    expect(screen.getByText('Error al cargar almacenes')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('muestra estados vacíos con acciones según permiso', () => {
    const onOpenCreateWarehouse = vi.fn();
    const onOpenCreateLocation = vi.fn();
    const { rerender } = render(
      <WarehousesTab
        warehouses={[]}
        locations={[]}
        loading={false}
        canManageWarehouses={false}
        onOpenCreateWarehouse={onOpenCreateWarehouse}
        onOpenCreateLocation={onOpenCreateLocation}
      />,
    );
    expect(
      screen.getByText('No hay almacenes registrados'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('No hay ubicaciones registradas'),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Crear primer almacén' }),
    ).not.toBeInTheDocument();

    rerender(
      <WarehousesTab
        warehouses={[]}
        locations={[]}
        loading={false}
        canManageWarehouses={true}
        onOpenCreateWarehouse={onOpenCreateWarehouse}
        onOpenCreateLocation={onOpenCreateLocation}
      />,
    );
    fireEvent.click(
      screen.getByRole('button', { name: 'Crear primer almacén' }),
    );
    fireEvent.click(
      screen.getByRole('button', { name: 'Crear primera ubicación' }),
    );
    expect(onOpenCreateWarehouse).toHaveBeenCalledTimes(1);
    expect(onOpenCreateLocation).toHaveBeenCalledTimes(1);
  });

  it('filtra ubicaciones al seleccionar un almacén y permite limpiar el filtro', () => {
    const warehouses = buildWarehouses(2);
    const locations = buildLocations(4);
    render(
      <WarehousesTab
        warehouses={warehouses}
        locations={locations}
        loading={false}
        canManageWarehouses={true}
        onOpenCreateWarehouse={vi.fn()}
        onOpenCreateLocation={vi.fn()}
      />,
    );

    expect(screen.getByTestId('warehouses-count')).toHaveTextContent('2');
    expect(screen.getByTestId('locations-count')).toHaveTextContent('4');

    fireEvent.click(screen.getByTestId('warehouse-row-ALM-02'));
    expect(screen.getByTestId('locations-count')).toHaveTextContent('2 / 4');
    expect(screen.getByText('UBI-02')).toBeInTheDocument();
    expect(screen.queryByText('UBI-01')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('btn-clear-warehouse-filter'));
    expect(screen.getByTestId('locations-count')).toHaveTextContent('4');
    expect(screen.getByText('UBI-01')).toBeInTheDocument();
  });

  it('pagina localmente almacenes y ubicaciones de 10 en 10', () => {
    const warehouses = buildWarehouses(12);
    const locations = buildLocations(12);
    render(
      <WarehousesTab
        warehouses={warehouses}
        locations={locations}
        loading={false}
        canManageWarehouses={true}
        onOpenCreateWarehouse={vi.fn()}
        onOpenCreateLocation={vi.fn()}
      />,
    );

    expect(screen.getByText('ALM-01')).toBeInTheDocument();
    expect(screen.queryByText('ALM-11')).not.toBeInTheDocument();
    fireEvent.click(screen.getByTestId('warehouses-pagination-next'));
    expect(screen.getByText('ALM-11')).toBeInTheDocument();
    expect(screen.queryByText('ALM-01')).not.toBeInTheDocument();

    expect(screen.getByText('UBI-01')).toBeInTheDocument();
    expect(screen.queryByText('UBI-11')).not.toBeInTheDocument();
    fireEvent.click(screen.getByTestId('locations-pagination-next'));
    expect(screen.getByText('UBI-11')).toBeInTheDocument();
    expect(screen.queryByText('UBI-01')).not.toBeInTheDocument();
  });

  it('abre los modales de creación de almacén y ubicación sin guardar datos', () => {
    const onCloseWh = vi.fn();
    const onCloseLoc = vi.fn();
    render(
      <>
        <CreateWarehouseModal
          isOpen={true}
          onClose={onCloseWh}
          onSuccess={vi.fn()}
          plants={mockPlants}
        />
        <CreateLocationModal
          isOpen={true}
          onClose={onCloseLoc}
          onSuccess={vi.fn()}
          warehouses={buildWarehouses(1)}
        />
      </>,
    );

    expect(screen.getByText('Nuevo almacén')).toBeInTheDocument();
    expect(screen.getByText('Nueva ubicación')).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('cancel-create-warehouse'));
    fireEvent.click(screen.getByTestId('cancel-create-location'));
    expect(onCloseWh).toHaveBeenCalledTimes(1);
    expect(onCloseLoc).toHaveBeenCalledTimes(1);
  });
});
