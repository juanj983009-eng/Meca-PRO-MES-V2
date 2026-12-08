import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Lot } from '../../../api/types';
import { LotsTab } from '../components/LotsTab';

const mockLots: Lot[] = [
  {
    id: 'lot-ext-1',
    lotNumber: 'LOTE-EXT-01',
    itemId: 'item-1',
    itemCode: 'ART-01',
    supplierLot: 'PROV-991',
    createdAt: '2026-12-03T10:00:00Z',
  },
  {
    id: 'lot-prod-1',
    lotNumber: 'LOTE-PROD-01',
    itemId: 'item-2',
    itemCode: 'ART-02',
    hpId: 'hp-12345678-abcd',
    createdAt: '2026-12-03T11:00:00Z',
  },
];

describe('LotsTab', () => {
  it('mantiene la vista y el filtro estables al seleccionar Externo con lista vacía', () => {
    render(<LotsTab lots={[]} loading={false} />);

    const tab = screen.getByTestId('tab-content-lots');
    const select = screen.getByTestId(
      'select-lots-origin',
    ) as HTMLSelectElement;

    expect(screen.getByText('No hay lotes registrados.')).toBeInTheDocument();
    expect(screen.getByTestId('lots-summary')).toHaveTextContent(
      'Mostrando 0 de 0 lotes',
    );

    // Seleccionar Externo (Proveedor) con 0 lotes
    fireEvent.change(select, { target: { value: 'EXT' } });
    expect(screen.getByTestId('tab-content-lots')).toBe(tab);
    expect(select.value).toBe('EXT');
    expect(
      screen.getByText(
        'No se encontraron lotes para Origen: Externo (Proveedor).',
      ),
    ).toBeInTheDocument();

    // Cambiar a Producción
    fireEvent.change(select, { target: { value: 'PROD' } });
    expect(select.value).toBe('PROD');
    expect(
      screen.getByText('No se encontraron lotes para Origen: Producción.'),
    ).toBeInTheDocument();

    // Volver a Todos los orígenes
    fireEvent.change(select, { target: { value: '' } });
    expect(select.value).toBe('');
    expect(screen.getByText('No hay lotes registrados.')).toBeInTheDocument();
  });

  it('permite restablecer filtros desde el estado vacío con filtro activo', () => {
    render(<LotsTab lots={[]} loading={false} />);

    const select = screen.getByTestId(
      'select-lots-origin',
    ) as HTMLSelectElement;
    fireEvent.change(select, { target: { value: 'EXT' } });
    expect(select.value).toBe('EXT');

    fireEvent.click(screen.getByTestId('btn-reset-lots-filters'));
    expect(select.value).toBe('');
    expect(screen.getByText('No hay lotes registrados.')).toBeInTheDocument();
  });

  it('filtra correctamente entre Todos, Producción, Externo y búsqueda', () => {
    render(<LotsTab lots={mockLots} loading={false} />);

    expect(screen.getByTestId('lots-summary')).toHaveTextContent(
      'Mostrando 2 de 2 lotes',
    );
    expect(screen.getByTestId('lot-row-LOTE-EXT-01')).toBeInTheDocument();
    expect(screen.getByTestId('lot-row-LOTE-PROD-01')).toBeInTheDocument();

    const select = screen.getByTestId(
      'select-lots-origin',
    ) as HTMLSelectElement;

    fireEvent.change(select, { target: { value: 'EXT' } });
    expect(screen.getByTestId('lots-summary')).toHaveTextContent(
      'Mostrando 1 de 2 lotes',
    );
    expect(screen.getByTestId('lot-row-LOTE-EXT-01')).toBeInTheDocument();
    expect(
      screen.queryByTestId('lot-row-LOTE-PROD-01'),
    ).not.toBeInTheDocument();

    fireEvent.change(select, { target: { value: 'PROD' } });
    expect(screen.getByTestId('lots-summary')).toHaveTextContent(
      'Mostrando 1 de 2 lotes',
    );
    expect(screen.getByTestId('lot-row-LOTE-PROD-01')).toBeInTheDocument();
    expect(screen.queryByTestId('lot-row-LOTE-EXT-01')).not.toBeInTheDocument();

    fireEvent.change(select, { target: { value: '' } });
    fireEvent.change(screen.getByTestId('input-lots-search'), {
      target: { value: 'PROV-991' },
    });
    expect(screen.getByTestId('lot-row-LOTE-EXT-01')).toBeInTheDocument();
    expect(
      screen.queryByTestId('lot-row-LOTE-PROD-01'),
    ).not.toBeInTheDocument();
  });

  it('muestra estado de carga y error con reintento', () => {
    const { rerender } = render(<LotsTab lots={[]} loading={true} />);
    expect(screen.getByText('Cargando lotes...')).toBeInTheDocument();

    const onRetry = vi.fn();
    rerender(
      <LotsTab
        lots={[]}
        loading={false}
        error="Error de lotes"
        onRetry={onRetry}
      />,
    );
    expect(screen.getByText('Error de lotes')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});
