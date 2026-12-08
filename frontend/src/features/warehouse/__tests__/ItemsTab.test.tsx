import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Item } from '../../../api/types';
import { ItemsTab } from '../components/ItemsTab';

const buildItems = (count: number): Item[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `item-${padded}`,
      companyId: 'comp-1',
      code: `ART-${padded}`,
      name: `Material Mecanizado ${padded}`,
      description:
        num === 1 ? 'Acero inoxidable AISI 304' : `Especificación ${padded}`,
      itemType: num % 2 === 0 ? 'COMPONENT' : 'RAW_MATERIAL',
      unitOfMeasure: num % 2 === 0 ? 'UND' : 'KG',
      lotTracked: num % 2 === 1,
      minStock: num * 5,
      active: num !== 3,
      createdAt: '2026-12-03T10:00:00Z',
      updatedAt: '2026-12-03T10:00:00Z',
    };
  });

describe('ItemsTab', () => {
  it('muestra estado de carga y error con reintento', () => {
    const { rerender } = render(
      <ItemsTab
        items={[]}
        loading={true}
        canManageItems={true}
        onOpenCreateItem={vi.fn()}
        onEditItem={vi.fn()}
      />,
    );
    expect(
      screen.getByText('Cargando catálogo de artículos...'),
    ).toBeInTheDocument();

    const onRetry = vi.fn();
    rerender(
      <ItemsTab
        items={[]}
        loading={false}
        error="Error al cargar artículos"
        onRetry={onRetry}
        canManageItems={true}
        onOpenCreateItem={vi.fn()}
        onEditItem={vi.fn()}
      />,
    );
    expect(screen.getByText('Error al cargar artículos')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('muestra estado vacío y botón de crear primer artículo solo con permiso', () => {
    const onOpenCreateItem = vi.fn();
    const { rerender } = render(
      <ItemsTab
        items={[]}
        loading={false}
        canManageItems={false}
        onOpenCreateItem={onOpenCreateItem}
        onEditItem={vi.fn()}
      />,
    );
    expect(
      screen.getByText('No hay artículos registrados en el catálogo.'),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Crear primer artículo' }),
    ).not.toBeInTheDocument();

    rerender(
      <ItemsTab
        items={[]}
        loading={false}
        canManageItems={true}
        onOpenCreateItem={onOpenCreateItem}
        onEditItem={vi.fn()}
      />,
    );
    fireEvent.click(
      screen.getByRole('button', { name: 'Crear primer artículo' }),
    );
    expect(onOpenCreateItem).toHaveBeenCalledTimes(1);
  });

  it('pagina localmente de 10 en 10 y reinicia a la página 1 al filtrar', () => {
    const items = buildItems(12);
    render(
      <ItemsTab
        items={items}
        loading={false}
        canManageItems={true}
        onOpenCreateItem={vi.fn()}
        onEditItem={vi.fn()}
      />,
    );

    expect(screen.getByTestId('items-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    expect(screen.getByText('ART-01')).toBeInTheDocument();
    expect(screen.queryByText('ART-11')).not.toBeInTheDocument();

    const prevBtn = screen.getByTestId('items-pagination-prev');
    const nextBtn = screen.getByTestId('items-pagination-next');
    expect(prevBtn).toBeDisabled();
    expect(nextBtn).not.toBeDisabled();

    fireEvent.click(nextBtn);
    expect(screen.getByTestId('items-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('ART-11')).toBeInTheDocument();
    expect(screen.queryByText('ART-01')).not.toBeInTheDocument();
    expect(nextBtn).toBeDisabled();

    // Filtrar por tipo reinicia a la página 1
    fireEvent.change(screen.getByTestId('select-items-type'), {
      target: { value: 'COMPONENT' },
    });
    expect(screen.getByTestId('items-summary')).toHaveTextContent(
      'Mostrando 1–6 de 6 (total: 12)',
    );
    expect(screen.getByText('ART-02')).toBeInTheDocument();
    expect(screen.queryByText('ART-01')).not.toBeInTheDocument();
  });

  it('muestra Unidad de Medida, filtros, permisos de edición y apertura de editar', () => {
    const items = buildItems(4);
    const onEditItem = vi.fn();
    const { rerender } = render(
      <ItemsTab
        items={items}
        loading={false}
        canManageItems={false}
        onOpenCreateItem={vi.fn()}
        onEditItem={onEditItem}
      />,
    );

    expect(
      screen.getByRole('columnheader', { name: /Unidad de Medida/i }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('columnheader', { name: /UoM/i }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-edit-item-ART-01'),
    ).not.toBeInTheDocument();

    rerender(
      <ItemsTab
        items={items}
        loading={false}
        canManageItems={true}
        onOpenCreateItem={vi.fn()}
        onEditItem={onEditItem}
      />,
    );

    // Filtrar por estado Inactivo
    fireEvent.change(screen.getByTestId('select-items-status'), {
      target: { value: 'false' },
    });
    expect(screen.getByTestId('items-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 4)',
    );
    expect(screen.getByText('ART-03')).toBeInTheDocument();
    expect(screen.getByText('Inactivo')).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('btn-edit-item-ART-03'));
    expect(onEditItem).toHaveBeenCalledTimes(1);
    expect(onEditItem).toHaveBeenCalledWith(items[2]);

    // Búsqueda sin resultados y restablecer
    fireEvent.change(screen.getByTestId('input-items-search'), {
      target: { value: 'SIN-COINCIDENCIA' },
    });
    expect(
      screen.getByText(
        'No se encontraron artículos para los filtros aplicados.',
      ),
    ).toBeInTheDocument();
    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer filtros' }),
    );
    expect(screen.getByTestId('items-summary')).toHaveTextContent(
      'Mostrando 1–4 de 4',
    );
  });

  it('permite ordenar columnas con aria-sort accesible', () => {
    const items = buildItems(3);
    render(
      <ItemsTab
        items={items}
        loading={false}
        canManageItems={true}
        onOpenCreateItem={vi.fn()}
        onEditItem={vi.fn()}
      />,
    );

    const table = screen.getByRole('table', { name: 'Catálogo de artículos' });
    const codeHeader = within(table).getByRole('columnheader', {
      name: /Código/i,
    });
    expect(codeHeader).toHaveAttribute('aria-sort', 'ascending');

    fireEvent.click(within(codeHeader).getByRole('button'));
    expect(codeHeader).toHaveAttribute('aria-sort', 'descending');
  });
});
