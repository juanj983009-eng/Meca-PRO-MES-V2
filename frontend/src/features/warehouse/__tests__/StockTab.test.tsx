import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { StockBalance, Warehouse } from '../../../api/types';
import { StockTab } from '../components/StockTab';

const mockWarehouses: Warehouse[] = [
  {
    id: '1',
    plantId: 'p1',
    code: 'ALM-01',
    name: 'Almacén Principal',
    warehouseType: 'GENERAL',
    active: true,
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z',
  },
  {
    id: '2',
    plantId: 'p1',
    code: 'ALM-02',
    name: 'Almacén Auxiliar',
    warehouseType: 'RAW_MATERIALS',
    active: true,
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z',
  },
];

const buildStock = (count: number): StockBalance[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: String(num),
      itemId: String(num),
      itemCode: `ART-${padded}`,
      itemName: `Pieza Mecanizada ${padded}`,
      warehouseId: num % 2 === 0 ? '2' : '1',
      warehouseCode: num % 2 === 0 ? 'ALM-02' : 'ALM-01',
      storageLocationId: String(num),
      storageLocationCode: `EST-${padded}`,
      lotId: String(num),
      lotNumber: num === 1 ? 'LOTE-ALFA' : `LOTE-${padded}`,
      quantity: 50 + num,
      reservedQty: 0,
      availableQty: 40 + num,
      lowStock: num === 2 || num === 11,
      updatedAt: '2026-12-03T10:00:00Z',
    };
  });

describe('StockTab', () => {
  it('muestra estado de carga y error con reintento', () => {
    const { rerender } = render(
      <StockTab stock={[]} warehouses={mockWarehouses} loading={true} />,
    );
    expect(screen.getByText('Cargando existencias...')).toBeInTheDocument();

    const onRetry = vi.fn();
    rerender(
      <StockTab
        stock={[]}
        warehouses={mockWarehouses}
        loading={false}
        error="Error al cargar existencias"
        onRetry={onRetry}
      />,
    );
    expect(screen.getByText('Error al cargar existencias')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('muestra estado vacío cuando no hay existencias registradas', () => {
    render(<StockTab stock={[]} warehouses={mockWarehouses} loading={false} />);
    expect(
      screen.getByText('No hay existencias registradas.'),
    ).toBeInTheDocument();
    expect(screen.getByTestId('stock-summary')).toHaveTextContent(
      '0 registros',
    );
  });

  it('pagina localmente de 10 en 10 y reinicia a la página 1 al filtrar', () => {
    const stock = buildStock(12);
    render(
      <StockTab stock={stock} warehouses={mockWarehouses} loading={false} />,
    );

    expect(screen.getByTestId('stock-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    expect(screen.getByText('ART-01')).toBeInTheDocument();
    expect(screen.queryByText('ART-11')).not.toBeInTheDocument();

    const prevBtn = screen.getByTestId('stock-pagination-prev');
    const nextBtn = screen.getByTestId('stock-pagination-next');
    expect(prevBtn).toBeDisabled();
    expect(nextBtn).not.toBeDisabled();

    fireEvent.click(nextBtn);
    expect(screen.getByTestId('stock-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('ART-11')).toBeInTheDocument();
    expect(screen.queryByText('ART-01')).not.toBeInTheDocument();
    expect(nextBtn).toBeDisabled();

    // Al aplicar filtro, vuelve a la página 1 y muestra el resumen filtrado
    fireEvent.click(screen.getByTestId('checkbox-low-stock'));
    expect(screen.getByTestId('stock-summary')).toHaveTextContent(
      'Mostrando 1–2 de 2 (total: 12)',
    );
    expect(screen.getAllByTestId('stock-low-badge')).toHaveLength(2);
    expect(screen.getByText('ART-02')).toBeInTheDocument();
    expect(screen.getByText('ART-11')).toBeInTheDocument();
  });

  it('filtra por búsqueda, almacén y permite limpiar cuando no hay resultados', () => {
    const stock = buildStock(4);
    render(
      <StockTab stock={stock} warehouses={mockWarehouses} loading={false} />,
    );

    fireEvent.change(screen.getByTestId('select-stock-warehouse'), {
      target: { value: '2' },
    });
    expect(screen.queryByText('ART-01')).not.toBeInTheDocument();
    expect(screen.getByText('ART-02')).toBeInTheDocument();
    expect(screen.getByText('ART-04')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('input-stock-search'), {
      target: { value: 'LOTE-ALFA' },
    });
    expect(
      screen.getByText(
        'No se encontraron existencias para los filtros aplicados.',
      ),
    ).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer filtros' }),
    );
    expect(screen.getByText('ART-01')).toBeInTheDocument();
    expect(screen.getByTestId('stock-summary')).toHaveTextContent(
      'Mostrando 1–4 de 4',
    );
  });

  it('permite ordenar columnas con aria-sort accesible', () => {
    const stock = buildStock(3);
    render(
      <StockTab stock={stock} warehouses={mockWarehouses} loading={false} />,
    );

    const table = screen.getByRole('table', {
      name: 'Existencias de inventario',
    });
    const itemHeader = within(table).getByRole('columnheader', {
      name: /Artículo/i,
    });
    expect(itemHeader).toHaveAttribute('aria-sort', 'ascending');

    fireEvent.click(within(itemHeader).getByRole('button'));
    expect(itemHeader).toHaveAttribute('aria-sort', 'descending');
  });
});
