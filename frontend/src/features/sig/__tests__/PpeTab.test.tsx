import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { sigApi } from '../../../api/sigApi';
import type {
  Item,
  SigPpeAssignment,
  SigPpeDefinition,
} from '../../../api/types';
import { PpeDetailModal } from '../components/PpeDetailModal';
import { PpeTab } from '../components/PpeTab';

const mockItems: Item[] = [
  {
    id: 'item-1',
    companyId: 'comp-1',
    code: 'DEMO-EPP-02',
    name: 'Lentes de seguridad demo',
    itemType: 'CONSUMABLE',
    unitOfMeasure: 'UND',
    lotTracked: false,
    minStock: 5,
    active: true,
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z',
  },
];

const mockDefs: SigPpeDefinition[] = [
  {
    id: 'def-1',
    companyId: 'comp-1',
    itemId: 'item-1',
    replacementDays: 180,
    requiresReturn: false,
    active: true,
  },
  {
    id: 'def-2',
    companyId: 'comp-1',
    itemId: 'item-1',
    replacementDays: 365,
    requiresReturn: true,
    active: false,
  },
];

const buildAssignments = (count: number): SigPpeAssignment[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `asgn-uuid-${padded}-0000-0000-000000000001`,
      companyId: 'comp-1',
      workerId: `74f17154-f9b2-31ab-a21c-ed6b4deeee${padded}`,
      itemId: 'item-1',
      quantity: 1,
      deliveredAt: '2026-12-03T10:00:00Z',
      expiresAt: '2027-06-01',
      deliveredByUserId: 'user-sig',
      notes: `Entrega ${padded}`,
      persistedStatus: num === 2 ? 'RETURNED' : 'DELIVERED',
      effectiveStatus:
        num === 2 ? 'RETURNED' : num === 3 ? 'EXPIRED' : 'ACTIVE',
    };
  });

describe('PpeTab', () => {
  it('muestra estados en español, ID de trabajador accesible y oculta Operaciones si no aplica', () => {
    const assignments = buildAssignments(3);
    const { rerender } = render(
      <PpeTab
        definitions={mockDefs}
        assignments={assignments}
        loading={false}
        canManagePpe={false}
        onOpenDeliverPpe={vi.fn()}
        onOpenCreateDefinition={vi.fn()}
        onReturnPpe={vi.fn()}
        onOpenReplacePpe={vi.fn()}
        warehouseItems={mockItems}
      />,
    );

    const table = screen.getByTestId('ppe-assignments-table');
    expect(within(table).getByText('En custodia')).toBeInTheDocument();
    expect(within(table).getByText('Devuelto')).toBeInTheDocument();
    expect(within(table).getByText('Vencido')).toBeInTheDocument();
    expect(within(table).queryByText('ACTIVE')).not.toBeInTheDocument();
    expect(
      within(table).queryByRole('columnheader', { name: 'Operaciones' }),
    ).not.toBeInTheDocument();
    expect(
      within(table).getByLabelText(
        `ID trabajador receptor: ${assignments[0].workerId}`,
      ),
    ).toBeInTheDocument();

    rerender(
      <PpeTab
        definitions={mockDefs}
        assignments={assignments}
        loading={false}
        canManagePpe={true}
        onOpenDeliverPpe={vi.fn()}
        onOpenCreateDefinition={vi.fn()}
        onReturnPpe={vi.fn()}
        onOpenReplacePpe={vi.fn()}
        warehouseItems={mockItems}
      />,
    );
    expect(
      within(screen.getByTestId('ppe-assignments-table')).getByRole(
        'columnheader',
        {
          name: 'Operaciones',
        },
      ),
    ).toBeInTheDocument();
  });

  it('filtra por estado DELIVERED, pagina localmente y cambia a Catálogo de EPPs', () => {
    const assignments = buildAssignments(12);
    render(
      <PpeTab
        definitions={mockDefs}
        assignments={assignments}
        loading={false}
        canManagePpe={true}
        onOpenDeliverPpe={vi.fn()}
        onOpenCreateDefinition={vi.fn()}
        onReturnPpe={vi.fn()}
        onOpenReplacePpe={vi.fn()}
        warehouseItems={mockItems}
      />,
    );

    expect(screen.getByTestId('ppe-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    fireEvent.click(screen.getByTestId('ppe-assignments-next'));
    expect(screen.getByTestId('ppe-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );

    fireEvent.change(screen.getByTestId('ppe-filter-status'), {
      target: { value: 'DELIVERED' },
    });
    expect(screen.getByTestId('ppe-summary')).toHaveTextContent(
      'Mostrando 1–10 de 10 (total: 12)',
    );

    fireEvent.click(screen.getByTestId('subview-ppe-definitions'));
    const defsTable = screen.getByTestId('ppe-definitions-table');
    expect(defsTable).toBeInTheDocument();
    expect(
      within(defsTable).getAllByText('Lentes de seguridad demo'),
    ).toHaveLength(2);
    expect(within(defsTable).getAllByText('DEMO-EPP-02')).toHaveLength(2);
    expect(within(defsTable).getByText('180 días')).toBeInTheDocument();
    expect(within(defsTable).getByText('365 días')).toBeInTheDocument();
    expect(
      within(defsTable).getByLabelText('Requiere devolución: No'),
    ).toHaveTextContent('No');
    expect(
      within(defsTable).getByLabelText('Requiere devolución: Sí'),
    ).toHaveTextContent('Sí');
    expect(
      within(defsTable).queryByText(/Consumible/i),
    ).not.toBeInTheDocument();
    expect(within(defsTable).getByText('Activo')).toBeInTheDocument();
    expect(within(defsTable).getByText('Inactivo')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('ppe-search-input'), {
      target: { value: 'SIN-COINCIDENCIA' },
    });
    expect(screen.getByTestId('ppe-definitions-empty')).toHaveTextContent(
      'No se encontraron tipos de EPP para la búsqueda aplicada.',
    );
    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer búsqueda' }),
    );
    expect(screen.getByTestId('ppe-definitions-table')).toBeInTheDocument();
  });

  it('abre la ficha de EPP desde entregas y catálogo, muestra estados vacíos sin inventar datos y respeta permisos de edición', async () => {
    const assignments = buildAssignments(1);
    const onOpenPpeDetail = vi.fn();

    render(
      <PpeTab
        definitions={mockDefs}
        assignments={assignments}
        loading={false}
        canManagePpe={false}
        onOpenDeliverPpe={vi.fn()}
        onOpenCreateDefinition={vi.fn()}
        onReturnPpe={vi.fn()}
        onOpenReplacePpe={vi.fn()}
        onOpenPpeDetail={onOpenPpeDetail}
        warehouseItems={mockItems}
      />,
    );

    // Desde Entregas y custodia
    fireEvent.click(
      screen.getByTestId(`ppe-assignment-detail-btn-${assignments[0].id}`),
    );
    expect(onOpenPpeDetail).toHaveBeenCalledWith(
      expect.objectContaining({
        definition: mockDefs[0],
        item: mockItems[0],
        assignment: assignments[0],
      }),
    );

    // Desde Catálogo de EPP
    fireEvent.click(screen.getByTestId('subview-ppe-definitions'));
    fireEvent.click(screen.getByTestId('ppe-definition-detail-btn-def-1'));
    expect(onOpenPpeDetail).toHaveBeenLastCalledWith(
      expect.objectContaining({
        definition: mockDefs[0],
        item: mockItems[0],
        assignment: null,
      }),
    );

    // Modal en modo solo lectura desde entrega: muestra datos faltantes claros y contexto de entrega
    const onUpdated = vi.fn();
    const { rerender } = render(
      <PpeDetailModal
        isOpen={true}
        onClose={vi.fn()}
        definition={mockDefs[0]}
        item={mockItems[0]}
        assignment={assignments[0]}
        canManagePpe={false}
        onUpdated={onUpdated}
      />,
    );

    const dialog = screen.getByTestId('ppe-detail-modal');
    expect(within(dialog).getByTestId('ppe-detail-no-image')).toHaveTextContent(
      'Sin imagen registrada',
    );
    expect(
      within(dialog).getByTestId('ppe-detail-guidance-section'),
    ).toHaveTextContent('No hay finalidad registrada para este equipo.');
    expect(
      within(dialog).getByTestId('ppe-detail-delivery-section'),
    ).toHaveTextContent(assignments[0].workerId);
    expect(
      within(dialog).queryByTestId('ppe-detail-edit-btn'),
    ).not.toBeInTheDocument();

    // Modal desde catálogo con permiso SIG_EPP_GESTIONAR: sin contexto de entrega y permite editar
    const updateSpy = vi
      .spyOn(sigApi, 'updatePpeDefinition')
      .mockResolvedValue({
        ...mockDefs[0],
        purpose: 'Protección ocular contra partículas',
        characteristics: 'Lente policarbonato antiempañante',
        usageRecommendations: 'Guardar en estuche limpio',
      });

    rerender(
      <PpeDetailModal
        isOpen={true}
        onClose={vi.fn()}
        definition={mockDefs[0]}
        item={mockItems[0]}
        assignment={null}
        canManagePpe={true}
        onUpdated={onUpdated}
      />,
    );

    expect(
      screen.queryByTestId('ppe-detail-delivery-section'),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByTestId('ppe-detail-edit-btn'));

    fireEvent.change(screen.getByTestId('ppe-edit-purpose-input'), {
      target: { value: 'Protección ocular contra partículas' },
    });
    fireEvent.change(screen.getByTestId('ppe-edit-characteristics-input'), {
      target: { value: 'Lente policarbonato antiempañante' },
    });
    fireEvent.change(screen.getByTestId('ppe-edit-recommendations-input'), {
      target: { value: 'Guardar en estuche limpio' },
    });
    fireEvent.click(screen.getByTestId('ppe-detail-save-btn'));

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledWith('def-1', {
        replacementDays: 180,
        requiresReturn: false,
        active: true,
        purpose: 'Protección ocular contra partículas',
        characteristics: 'Lente policarbonato antiempañante',
        usageRecommendations: 'Guardar en estuche limpio',
      });
    });
    expect(onUpdated).toHaveBeenCalled();
  });
});
