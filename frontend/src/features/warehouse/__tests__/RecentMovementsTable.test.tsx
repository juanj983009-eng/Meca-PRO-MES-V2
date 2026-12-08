import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { RecentMovementsTable } from '../components/RecentMovementsTable';
import type { InventoryMovement } from '../../../api/types';

const makeMovement = (
  id: string,
  movementNumber: string,
  movementType: InventoryMovement['movementType'],
  linesCount: number,
  occurredAt: string,
): InventoryMovement => ({
  id,
  companyId: 'comp-1',
  plantId: 'plant-1',
  movementNumber,
  movementType,
  referenceType: 'WORK_ORDER',
  referenceId: `ref-${id}`,
  reason: `Motivo ${movementNumber}`,
  occurredAt,
  createdAt: occurredAt,
  performedByUserId: 'user-1',
  status: 'POSTED',
  lines: Array.from({ length: linesCount }, (_, idx) => ({
    id: `line-${id}-${idx}`,
    movementId: id,
    lineNumber: idx + 1,
    itemId: 'item-1',
    itemCode: 'IT-001',
    itemName: 'Eje',
    fromLocationId: null,
    fromLocationCode: null,
    toLocationId: 'loc-1',
    toLocationCode: 'LOC-01',
    lotId: null,
    lotNumber: null,
    quantity: 5,
    unitOfMeasure: 'UND',
    createdAt: occurredAt,
  })),
});

describe('RecentMovementsTable', () => {
  const sampleMovements: InventoryMovement[] = [
    makeMovement('1', 'MOV-005', 'RECEIPT', 2, '2026-12-03T10:00:00Z'),
    makeMovement('2', 'MOV-004', 'ISSUE', 1, '2026-12-03T09:00:00Z'),
    makeMovement('3', 'MOV-003', 'TRANSFER', 4, '2026-12-03T08:00:00Z'),
    makeMovement('4', 'MOV-002', 'ADJUSTMENT_IN', 3, '2026-12-03T07:00:00Z'),
    makeMovement(
      '5',
      'MOV-001',
      'PRODUCTION_RECEIPT',
      2,
      '2026-12-03T06:00:00Z',
    ),
    makeMovement('6', 'MOV-000', 'RECEIPT', 9, '2026-12-03T05:00:00Z'),
  ];

  it('renders at most 5 movements in default system order and notes local sorting scope', () => {
    render(
      <RecentMovementsTable movements={sampleMovements} onViewAll={vi.fn()} />,
    );

    const table = screen.getByTestId('recent-movements-table');
    const rows = within(table).getAllByRole('row');
    // 1 header row + 5 data rows
    expect(rows).toHaveLength(6);
    expect(rows[1]).toHaveTextContent('MOV-005');
    expect(rows[5]).toHaveTextContent('MOV-001');
    expect(screen.queryByText('MOV-000')).not.toBeInTheDocument();
    expect(
      screen.getByText(
        /Mostrando 5 de 6 · ordenación local sobre estos registros/i,
      ),
    ).toBeInTheDocument();
  });

  it('sorts only the displayed subset via accessible column headers', () => {
    render(
      <RecentMovementsTable movements={sampleMovements} onViewAll={vi.fn()} />,
    );

    const sortByCode = screen.getByRole('button', {
      name: /Ordenar por N° Movimiento/i,
    });
    fireEvent.click(sortByCode);

    const table = screen.getByTestId('recent-movements-table');
    const rowsAfterAsc = within(table).getAllByRole('row');
    expect(rowsAfterAsc[1]).toHaveTextContent('MOV-001');
    expect(rowsAfterAsc[5]).toHaveTextContent('MOV-005');
    expect(sortByCode.closest('th')).toHaveAttribute('aria-sort', 'ascending');
  });

  it('handles loading, error with retry, empty states, and view-all navigation', () => {
    const onRetry = vi.fn();
    const onViewAll = vi.fn();

    const { rerender } = render(
      <RecentMovementsTable
        movements={[]}
        loading={true}
        onRetry={onRetry}
        onViewAll={onViewAll}
      />,
    );
    expect(
      screen.getByText(/Cargando últimos movimientos/i),
    ).toBeInTheDocument();

    rerender(
      <RecentMovementsTable
        movements={[]}
        loading={false}
        error="Error de red"
        onRetry={onRetry}
        onViewAll={onViewAll}
      />,
    );
    expect(screen.getByText('Error de red')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Reintentar/i }));
    expect(onRetry).toHaveBeenCalledTimes(1);

    rerender(
      <RecentMovementsTable
        movements={[]}
        loading={false}
        error={null}
        onViewAll={onViewAll}
      />,
    );
    expect(
      screen.getByText(
        /No se han registrado movimientos de inventario todavía/i,
      ),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('btn-view-all-movements'));
    expect(onViewAll).toHaveBeenCalledTimes(1);
  });
});
