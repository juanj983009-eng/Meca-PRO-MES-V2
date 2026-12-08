import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { SigCorrectiveAction } from '../../../api/types';
import { ActionsTab } from '../components/ActionsTab';

const buildActions = (count: number): SigCorrectiveAction[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `act-uuid-${padded}-0000-0000-000000000001`,
      eventId: `ev-uuid-${padded}-0000-0000-000000000001`,
      assignedByUserId: 'user-admin',
      description: `Acción correctiva ${padded}`,
      responsibleWorkerId: num === 1 ? 'worker-01' : undefined,
      dueDate: `2026-12-${String(10 + (num % 15)).padStart(2, '0')}`,
      status:
        num === 1
          ? 'PENDING'
          : num === 2
            ? 'IN_PROGRESS'
            : num === 3
              ? 'COMPLETED'
              : num === 4
                ? 'VERIFIED'
                : 'CANCELLED',
      verificationNotes: num === 4 ? 'Verificada en planta' : undefined,
      cancellationReason: num === 5 ? 'Duplicada' : undefined,
      createdAt: '2026-12-03T10:00:00Z',
      updatedAt: '2026-12-03T10:00:00Z',
    };
  });

describe('ActionsTab', () => {
  it('muestra En progreso para IN_PROGRESS, Sin asignar cuando falta responsable e IDs accesibles', () => {
    const actions = buildActions(4);
    render(
      <ActionsTab
        actions={actions}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onStartAction={vi.fn()}
        onOpenCompleteAction={vi.fn()}
        onOpenVerifyAction={vi.fn()}
        onOpenCancelAction={vi.fn()}
        onOpenCreateAction={vi.fn()}
      />,
    );

    const table = screen.getByTestId('actions-table');
    expect(within(table).getByText('En progreso')).toBeInTheDocument();
    expect(within(table).queryByText(/EN PRODUCCIÓN/i)).not.toBeInTheDocument();
    expect(within(table).getAllByText('Sin asignar')).toHaveLength(3);
    expect(
      within(table).getByText('Verificación: Verificada en planta'),
    ).toBeInTheDocument();

    const firstIdChip = screen.getAllByTestId('cell-action-code')[0];
    expect(firstIdChip).toHaveAttribute('title', actions[0].id);
    expect(firstIdChip).toHaveAttribute(
      'aria-label',
      `Identificador completo de acción: ${actions[0].id}`,
    );
  });

  it('oculta la columna Operaciones cuando no hay acciones disponibles y la muestra cuando sí las hay', () => {
    const verifiedOnly = [buildActions(4)[3]]; // VERIFIED
    const { rerender } = render(
      <ActionsTab
        actions={verifiedOnly}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onStartAction={vi.fn()}
        onOpenCompleteAction={vi.fn()}
        onOpenVerifyAction={vi.fn()}
        onOpenCancelAction={vi.fn()}
        onOpenCreateAction={vi.fn()}
      />,
    );

    let table = screen.getByTestId('actions-table');
    expect(
      within(table).queryByRole('columnheader', { name: 'Operaciones' }),
    ).not.toBeInTheDocument();

    rerender(
      <ActionsTab
        actions={buildActions(4)}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onStartAction={vi.fn()}
        onOpenCompleteAction={vi.fn()}
        onOpenVerifyAction={vi.fn()}
        onOpenCancelAction={vi.fn()}
        onOpenCreateAction={vi.fn()}
      />,
    );

    table = screen.getByTestId('actions-table');
    expect(
      within(table).getByRole('columnheader', { name: 'Operaciones' }),
    ).toBeInTheDocument();
    expect(
      within(table).getByLabelText('Sin acciones disponibles'),
    ).toBeInTheDocument();
  });

  it('pagina localmente de 10 en 10 y reinicia al filtrar', () => {
    const actions = buildActions(12);
    render(
      <ActionsTab
        actions={actions}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onStartAction={vi.fn()}
        onOpenCompleteAction={vi.fn()}
        onOpenVerifyAction={vi.fn()}
        onOpenCancelAction={vi.fn()}
        onOpenCreateAction={vi.fn()}
      />,
    );

    expect(screen.getByTestId('actions-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    expect(screen.getByText('Acción correctiva 01')).toBeInTheDocument();
    expect(screen.queryByText('Acción correctiva 11')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('actions-pagination-next'));
    expect(screen.getByTestId('actions-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );

    fireEvent.change(screen.getByTestId('actions-filter-status'), {
      target: { value: 'IN_PROGRESS' },
    });
    expect(screen.getByTestId('actions-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );
    expect(screen.getByText('Acción correctiva 02')).toBeInTheDocument();
  });

  it('muestra estado vacío en búsqueda sin resultados y permite ordenar', () => {
    const actions = buildActions(3);
    render(
      <ActionsTab
        actions={actions}
        loading={false}
        canManageEvents={false}
        canClose={false}
        onStartAction={vi.fn()}
        onOpenCompleteAction={vi.fn()}
        onOpenVerifyAction={vi.fn()}
        onOpenCancelAction={vi.fn()}
        onOpenCreateAction={vi.fn()}
      />,
    );

    const table = screen.getByTestId('actions-table');
    const descHeader = within(table).getByRole('columnheader', {
      name: /Descripción/i,
    });
    expect(descHeader).toHaveAttribute('aria-sort', 'none');
    fireEvent.click(within(descHeader).getByRole('button'));
    expect(descHeader).toHaveAttribute('aria-sort', 'ascending');

    fireEvent.change(screen.getByTestId('actions-search-input'), {
      target: { value: 'SIN-COINCIDENCIA' },
    });
    expect(screen.getByTestId('actions-empty-state')).toBeInTheDocument();
    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer filtros' }),
    );
    expect(screen.getByTestId('actions-summary')).toHaveTextContent(
      'Mostrando 1–3 de 3',
    );
  });
});
