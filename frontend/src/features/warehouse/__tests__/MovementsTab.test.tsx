import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { InventoryMovement } from '../../../api/types';
import { MovementsTab } from '../components/MovementsTab';

const buildMovements = (count: number): InventoryMovement[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `mov-${padded}`,
      companyId: 'comp-1',
      plantId: 'plant-1',
      performedByUserId: 'user-1',
      movementNumber: `MOV-20261203-${padded}`,
      movementType: num % 2 === 0 ? 'ISSUE' : 'RECEIPT',
      status: 'POSTED',
      reason:
        num === 1 ? 'Compra proveedor acero' : `Motivo movimiento ${padded}`,
      referenceType: num === 2 ? 'PO-889' : 'WO',
      referenceId: `REF-${padded}`,
      occurredAt: `2026-12-03T10:${padded}:00Z`,
      createdAt: `2026-12-03T10:${padded}:00Z`,
      lines: [
        {
          id: `line-${padded}`,
          movementId: `mov-${padded}`,
          lineNumber: 1,
          itemId: `item-${padded}`,
          itemCode: `ART-${padded}`,
          itemName: `Pieza ${padded}`,
          quantity: 10 + num,
          createdAt: `2026-12-03T10:${padded}:00Z`,
        },
      ],
    };
  });

describe('MovementsTab', () => {
  it('muestra estado de carga y error con reintento', () => {
    const onViewDetail = vi.fn();
    const { rerender } = render(
      <MovementsTab
        movements={[]}
        loading={true}
        onViewDetail={onViewDetail}
      />,
    );
    expect(
      screen.getByText('Cargando historial de movimientos...'),
    ).toBeInTheDocument();

    const onRetry = vi.fn();
    rerender(
      <MovementsTab
        movements={[]}
        loading={false}
        error="Error al cargar movimientos"
        onRetry={onRetry}
        onViewDetail={onViewDetail}
      />,
    );
    expect(screen.getByText('Error al cargar movimientos')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('muestra estado vacío cuando no hay movimientos registrados', () => {
    render(
      <MovementsTab movements={[]} loading={false} onViewDetail={vi.fn()} />,
    );
    expect(
      screen.getByText('No hay movimientos registrados.'),
    ).toBeInTheDocument();
    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      '0 movimientos',
    );
  });

  it('pagina localmente de 10 en 10 y reinicia a la página 1 al filtrar', () => {
    const movements = buildMovements(12);
    render(
      <MovementsTab
        movements={movements}
        loading={false}
        onViewDetail={vi.fn()}
      />,
    );

    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    expect(screen.getByText('MOV-20261203-01')).toBeInTheDocument();
    expect(screen.queryByText('MOV-20261203-11')).not.toBeInTheDocument();

    const prevBtn = screen.getByTestId('movements-pagination-prev');
    const nextBtn = screen.getByTestId('movements-pagination-next');
    expect(prevBtn).toBeDisabled();
    expect(nextBtn).not.toBeDisabled();

    fireEvent.click(nextBtn);
    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('MOV-20261203-11')).toBeInTheDocument();
    expect(screen.queryByText('MOV-20261203-01')).not.toBeInTheDocument();
    expect(nextBtn).toBeDisabled();

    // Filtrar por tipo reinicia a la página 1 y muestra total filtrado
    fireEvent.change(screen.getByTestId('select-movements-type'), {
      target: { value: 'ISSUE' },
    });
    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      'Mostrando 1–6 de 6 (total: 12)',
    );
    expect(screen.getByText('MOV-20261203-02')).toBeInTheDocument();
    expect(screen.queryByText('MOV-20261203-01')).not.toBeInTheDocument();
  });

  it('filtra por búsqueda, traduce POSTED a Registrado y abre el detalle', () => {
    const movements = buildMovements(3);
    const onViewDetail = vi.fn();
    render(
      <MovementsTab
        movements={movements}
        loading={false}
        onViewDetail={onViewDetail}
      />,
    );

    expect(screen.getAllByText('Registrado')).toHaveLength(3);

    fireEvent.change(screen.getByTestId('input-movements-search'), {
      target: { value: 'PO-889' },
    });
    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 3)',
    );
    expect(screen.getByText('MOV-20261203-02')).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('btn-view-detail-MOV-20261203-02'));
    expect(onViewDetail).toHaveBeenCalledTimes(1);
    expect(onViewDetail).toHaveBeenCalledWith(movements[1]);

    // Búsqueda sin resultados y botón de restablecer
    fireEvent.change(screen.getByTestId('input-movements-search'), {
      target: { value: 'INEXISTENTE' },
    });
    expect(
      screen.getByText(
        'No se encontraron movimientos para los filtros aplicados.',
      ),
    ).toBeInTheDocument();
    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer filtros' }),
    );
    expect(screen.getByTestId('movements-summary')).toHaveTextContent(
      'Mostrando 1–3 de 3',
    );
  });

  it('permite ordenar columnas con aria-sort accesible', () => {
    const movements = buildMovements(3);
    render(
      <MovementsTab
        movements={movements}
        loading={false}
        onViewDetail={vi.fn()}
      />,
    );

    const table = screen.getByRole('table', {
      name: 'Historial de movimientos de inventario',
    });
    const numHeader = within(table).getByRole('columnheader', {
      name: /N° Movimiento/i,
    });
    expect(numHeader).toHaveAttribute('aria-sort', 'none');

    fireEvent.click(within(numHeader).getByRole('button'));
    expect(numHeader).toHaveAttribute('aria-sort', 'ascending');
  });
});
