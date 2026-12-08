import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { SigWasteRecord, SigWasteType } from '../../../api/types';
import { WasteTab } from '../components/WasteTab';

const mockWasteTypes: SigWasteType[] = [
  {
    id: 'wt-1',
    companyId: 'comp-1',
    code: 'RES-DEMO-VIR',
    name: '[DEMO] Viruta metálica ferrosa',
    hazardous: false,
    unitOfMeasure: 'KG',
    active: true,
  },
  {
    id: 'wt-2',
    companyId: 'comp-1',
    code: 'RES-DEMO-ACE',
    name: '[DEMO] Aceite y taladrina usada',
    hazardous: true,
    unitOfMeasure: 'L',
    active: true,
  },
];

const buildRecords = (count: number): SigWasteRecord[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `wr-uuid-${padded}-0000-0000-000000000001`,
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: 'area-1',
      wasteTypeId: num % 2 === 0 ? 'wt-2' : 'wt-1',
      quantity: 10 * num,
      recordedByUserId: 'user-sig',
      recordedAt: '2026-12-03T10:00:00Z',
      notes: `Nota residuo ${padded}`,
      status: num === 1 ? 'GENERATED' : num === 2 ? 'DISPOSED' : 'CANCELLED',
      disposedAt: num === 2 ? '2026-12-04T12:00:00Z' : null,
      cancellationReason: num >= 3 ? 'Registro duplicado' : null,
    };
  });

describe('WasteTab', () => {
  it('muestra estados, peligrosidad, disposición final clara y oculta Operaciones si no aplica', () => {
    const records = buildRecords(3);
    const { rerender } = render(
      <WasteTab
        wasteTypes={mockWasteTypes}
        wasteRecords={records}
        loading={false}
        canManageWaste={false}
        onOpenRecordWaste={vi.fn()}
        onOpenCreateWasteType={vi.fn()}
        onOpenDisposeWaste={vi.fn()}
        onOpenCancelWaste={vi.fn()}
      />,
    );

    const table = screen.getByTestId('waste-records-table');
    expect(within(table).getByText('Generado')).toBeInTheDocument();
    expect(within(table).getByText('Dispuesto')).toBeInTheDocument();
    expect(within(table).getByText('Anulado')).toBeInTheDocument();
    expect(within(table).getByText('Peligroso')).toBeInTheDocument();
    expect(within(table).getAllByText('No peligroso')).toHaveLength(2);
    expect(
      within(table).getByText('Pendiente de disposición'),
    ).toBeInTheDocument();
    expect(within(table).getByText(/Dispuesto:/)).toBeInTheDocument();
    expect(
      within(table).getByText('Anulado: Registro duplicado'),
    ).toBeInTheDocument();
    expect(
      within(table).queryByRole('columnheader', { name: 'Operaciones' }),
    ).not.toBeInTheDocument();

    const firstIdChip = screen.getAllByTestId('cell-waste-record-code')[0];
    expect(firstIdChip).toHaveAttribute('title', records[0].id);
    expect(firstIdChip).toHaveAttribute(
      'aria-label',
      `Identificador completo de registro: ${records[0].id}`,
    );

    rerender(
      <WasteTab
        wasteTypes={mockWasteTypes}
        wasteRecords={records}
        loading={false}
        canManageWaste={true}
        onOpenRecordWaste={vi.fn()}
        onOpenCreateWasteType={vi.fn()}
        onOpenDisposeWaste={vi.fn()}
        onOpenCancelWaste={vi.fn()}
      />,
    );

    const updatedTable = screen.getByTestId('waste-records-table');
    expect(
      within(updatedTable).getByRole('columnheader', { name: 'Operaciones' }),
    ).toBeInTheDocument();
    expect(
      within(updatedTable).getAllByLabelText('Sin acciones disponibles'),
    ).toHaveLength(2);
  });

  it('pagina localmente de 10 en 10, filtra por estado y ordena columnas', () => {
    const records = buildRecords(12);
    render(
      <WasteTab
        wasteTypes={mockWasteTypes}
        wasteRecords={records}
        loading={false}
        canManageWaste={true}
        onOpenRecordWaste={vi.fn()}
        onOpenCreateWasteType={vi.fn()}
        onOpenDisposeWaste={vi.fn()}
        onOpenCancelWaste={vi.fn()}
      />,
    );

    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    fireEvent.click(screen.getByTestId('waste-records-next'));
    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );

    fireEvent.change(screen.getByTestId('waste-filter-status'), {
      target: { value: 'DISPOSED' },
    });
    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );

    const table = screen.getByTestId('waste-records-table');
    const qtyHeader = within(table).getByRole('columnheader', {
      name: /Cantidad/i,
    });
    expect(qtyHeader).toHaveAttribute('aria-sort', 'none');
    fireEvent.click(within(qtyHeader).getByRole('button'));
    expect(qtyHeader).toHaveAttribute('aria-sort', 'descending');
    fireEvent.click(within(qtyHeader).getByRole('button'));
    expect(qtyHeader).toHaveAttribute('aria-sort', 'ascending');
  });

  it('muestra el catálogo de tipos de residuo con jerarquía, peligrosidad, estado, búsqueda y paginación local', () => {
    const manyTypes: SigWasteType[] = Array.from({ length: 12 }, (_, idx) => {
      const num = idx + 1;
      const padded = String(num).padStart(2, '0');
      return {
        id: `wt-${padded}`,
        companyId: 'comp-1',
        code: `RES-DEMO-${padded}`,
        name: `[DEMO] Residuo industrial ${padded}`,
        hazardous: num % 2 === 0,
        unitOfMeasure: num % 2 === 0 ? 'L' : 'KG',
        active: num !== 12,
      };
    });

    render(
      <WasteTab
        wasteTypes={manyTypes}
        wasteRecords={[]}
        loading={false}
        canManageWaste={true}
        onOpenRecordWaste={vi.fn()}
        onOpenCreateWasteType={vi.fn()}
        onOpenDisposeWaste={vi.fn()}
        onOpenCancelWaste={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByTestId('subview-waste-types'));

    const table = screen.getByTestId('waste-types-table');
    expect(
      within(table).getByText('[DEMO] Residuo industrial 01'),
    ).toBeInTheDocument();
    expect(within(table).getByText('RES-DEMO-01')).toBeInTheDocument();
    expect(within(table).getAllByText('Peligroso').length).toBeGreaterThan(0);
    expect(within(table).getAllByText('No peligroso').length).toBeGreaterThan(
      0,
    );
    expect(within(table).getAllByText('Activo').length).toBeGreaterThan(0);

    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    fireEvent.click(screen.getByTestId('waste-types-next'));
    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(
      within(screen.getByTestId('waste-types-table')).getByText('Inactivo'),
    ).toBeInTheDocument();

    const nameHeader = within(
      screen.getByTestId('waste-types-table'),
    ).getByRole('columnheader', {
      name: /Residuo/i,
    });
    expect(nameHeader).toHaveAttribute('aria-sort', 'none');
    fireEvent.click(within(nameHeader).getByRole('button'));
    expect(nameHeader).toHaveAttribute('aria-sort', 'ascending');

    fireEvent.change(screen.getByTestId('waste-search-input'), {
      target: { value: 'RES-DEMO-12' },
    });
    expect(screen.getByTestId('waste-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );

    fireEvent.change(screen.getByTestId('waste-search-input'), {
      target: { value: 'INEXISTENTE' },
    });
    expect(screen.getByTestId('waste-types-empty')).toHaveTextContent(
      'No se encontraron tipos de residuos para la búsqueda aplicada.',
    );
  });
});
