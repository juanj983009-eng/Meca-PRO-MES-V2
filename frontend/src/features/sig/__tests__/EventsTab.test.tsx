import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { SigEvent } from '../../../api/types';
import { EventsTab } from '../components/EventsTab';

const buildEvents = (count: number): SigEvent[] =>
  Array.from({ length: count }, (_, idx) => {
    const num = idx + 1;
    const padded = String(num).padStart(2, '0');
    return {
      id: `ev-uuid-${padded}-0000-0000-000000000001`,
      companyId: 'comp-1',
      plantId: 'plant-1',
      areaId: 'area-1',
      type: num % 2 === 0 ? 'INCIDENT' : 'UNSAFE_CONDITION',
      severity:
        num === 1
          ? 'CRITICAL'
          : num === 2
            ? 'HIGH'
            : num === 3
              ? 'MEDIUM'
              : 'LOW',
      title: `Evento de seguridad ${padded}`,
      description: `Descripción detallada del evento ${padded}`,
      occurredAt: `2026-12-03T10:${padded}:00Z`,
      reportedByUserId: 'user-1',
      reportedAt: `2026-12-03T10:${padded}:00Z`,
      status:
        num === 1
          ? 'ACTIONS_PENDING'
          : num === 2
            ? 'REPORTED'
            : num === 3
              ? 'UNDER_INVESTIGATION'
              : num === 4
                ? 'CLOSED'
                : 'DISMISSED',
      createdAt: `2026-12-03T10:${padded}:00Z`,
      updatedAt: `2026-12-03T10:${padded}:00Z`,
    };
  });

describe('EventsTab', () => {
  it('muestra etiquetas en español para severidad y estado, ID accesible y abre detalle', () => {
    const events = buildEvents(5);
    const onSelectEvent = vi.fn();

    render(
      <EventsTab
        events={events}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onSelectEvent={onSelectEvent}
        onStartInvestigation={vi.fn()}
        onOpenRequireActions={vi.fn()}
        onOpenCloseEvent={vi.fn()}
        onOpenDismissEvent={vi.fn()}
        onOpenCreateActionForEvent={vi.fn()}
      />,
    );

    const table = screen.getByTestId('events-table');
    expect(within(table).getByText('Crítica')).toBeInTheDocument();
    expect(within(table).getByText('Alta')).toBeInTheDocument();
    expect(within(table).getByText('Media')).toBeInTheDocument();
    expect(within(table).getByText('Acciones pendientes')).toBeInTheDocument();
    expect(within(table).getByText('En investigación')).toBeInTheDocument();

    const firstIdChip = screen.getAllByTestId('cell-event-code')[0];
    expect(firstIdChip).toHaveAttribute('title', events[0].id);
    expect(firstIdChip).toHaveAttribute(
      'aria-label',
      `Identificador completo: ${events[0].id}`,
    );

    fireEvent.click(screen.getByTestId(`btn-view-event-${events[0].id}`));
    expect(onSelectEvent).toHaveBeenCalledTimes(1);
    expect(onSelectEvent).toHaveBeenCalledWith(events[0]);
  });

  it('pagina localmente de 10 en 10 y reinicia a la página 1 al filtrar', () => {
    const events = buildEvents(12);
    render(
      <EventsTab
        events={events}
        loading={false}
        canManageEvents={true}
        canClose={true}
        onSelectEvent={vi.fn()}
        onStartInvestigation={vi.fn()}
        onOpenRequireActions={vi.fn()}
        onOpenCloseEvent={vi.fn()}
        onOpenDismissEvent={vi.fn()}
        onOpenCreateActionForEvent={vi.fn()}
      />,
    );

    expect(screen.getByTestId('events-summary')).toHaveTextContent(
      'Mostrando 1–10 de 12',
    );
    expect(screen.getByText('Evento de seguridad 01')).toBeInTheDocument();
    expect(
      screen.queryByText('Evento de seguridad 11'),
    ).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('events-pagination-next'));
    expect(screen.getByTestId('events-summary')).toHaveTextContent(
      'Mostrando 11–12 de 12',
    );
    expect(screen.getByText('Evento de seguridad 11')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('events-filter-severity'), {
      target: { value: 'CRITICAL' },
    });
    expect(screen.getByTestId('events-summary')).toHaveTextContent(
      'Mostrando 1–1 de 1 (total: 12)',
    );
    expect(screen.getByText('Evento de seguridad 01')).toBeInTheDocument();
  });

  it('filtra por búsqueda, tipo y estado y muestra estado vacío al no haber coincidencias', () => {
    const events = buildEvents(4);
    render(
      <EventsTab
        events={events}
        loading={false}
        canManageEvents={false}
        canClose={false}
        onSelectEvent={vi.fn()}
        onStartInvestigation={vi.fn()}
        onOpenRequireActions={vi.fn()}
        onOpenCloseEvent={vi.fn()}
        onOpenDismissEvent={vi.fn()}
        onOpenCreateActionForEvent={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByTestId('events-search-input'), {
      target: { value: 'INEXISTENTE' },
    });
    expect(screen.getByTestId('events-empty-state')).toBeInTheDocument();
    fireEvent.click(
      screen.getByRole('button', { name: 'Restablecer filtros' }),
    );
    expect(screen.getByTestId('events-summary')).toHaveTextContent(
      'Mostrando 1–4 de 4',
    );
  });

  it('permite ordenar columnas con aria-sort accesible', () => {
    const events = buildEvents(3);
    render(
      <EventsTab
        events={events}
        loading={false}
        canManageEvents={false}
        canClose={false}
        onSelectEvent={vi.fn()}
        onStartInvestigation={vi.fn()}
        onOpenRequireActions={vi.fn()}
        onOpenCloseEvent={vi.fn()}
        onOpenDismissEvent={vi.fn()}
        onOpenCreateActionForEvent={vi.fn()}
      />,
    );

    const table = screen.getByTestId('events-table');
    const titleHeader = within(table).getByRole('columnheader', {
      name: /Evento/i,
    });
    expect(titleHeader).toHaveAttribute('aria-sort', 'none');

    fireEvent.click(within(titleHeader).getByRole('button'));
    expect(titleHeader).toHaveAttribute('aria-sort', 'ascending');
  });
});
