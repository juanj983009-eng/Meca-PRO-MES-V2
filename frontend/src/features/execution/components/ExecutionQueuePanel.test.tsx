import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { ExecutionQueuePanel } from './ExecutionQueuePanel';
import type { ExecutionQueueItemResponse } from '../execution.types';

const mockItems: ExecutionQueueItemResponse[] = [
  {
    scheduleId: 'sch-1',
    operationId: 'op-1',
    operationCode: 'OP-DEMO-CNC-10',
    operationType: 'FRESADO_CNC',
    workOrderCode: 'OT-DEMO-CNC-01',
    hpCode: 'HP-DEMO-CNC-01',
    hpPriority: 'CRITICAL',
    plannedQty: 6,
    unitOfMeasure: 'UND',
    workstationCode: 'EST-CNC-015',
    workstationName: 'Centro de Mecanizado 5 Ejes',
    shiftId: 'sh-1',
    shiftCode: 'TURNO-1',
    shiftName: 'Turno Mañana',
    scheduledDate: '2026-12-03',
    queuePosition: 1,
    estimatedDurationMinutes: 35,
  },
  {
    scheduleId: 'sch-2',
    operationId: 'op-2',
    operationCode: 'OP-DEMO-CNC-20',
    operationType: 'TORNEADO_CNC',
    workOrderCode: 'OT-DEMO-CNC-02',
    hpCode: 'HP-DEMO-CNC-02',
    hpPriority: 'HIGH',
    plannedQty: 12,
    unitOfMeasure: 'UND',
    workstationCode: 'EST-CNC-015',
    workstationName: 'Centro de Mecanizado 5 Ejes',
    shiftId: 'sh-1',
    shiftCode: 'TURNO-1',
    shiftName: 'Turno Mañana',
    scheduledDate: '2026-12-03',
    queuePosition: 2,
    estimatedDurationMinutes: 50,
  },
  {
    scheduleId: 'sch-3',
    operationId: 'op-3',
    operationCode: 'OP-DEMO-CNC-40',
    operationType: 'ACABADO',
    workOrderCode: 'OT-DEMO-CNC-04',
    hpCode: 'HP-DEMO-CNC-04',
    hpPriority: 'LOW',
    plannedQty: 4,
    unitOfMeasure: 'UND',
    workstationCode: 'EST-CNC-015',
    workstationName: 'Centro de Mecanizado 5 Ejes',
    shiftId: 'sh-2',
    shiftCode: 'TURNO-2',
    shiftName: 'Turno Tarde',
    scheduledDate: '2026-12-04',
    queuePosition: 1,
    estimatedDurationMinutes: 75,
  },
];

describe('ExecutionQueuePanel selection and recovery', () => {
  it('shows first operation by default, updates detail on selection, allows returning to first, and starts selected item', () => {
    const onStart = vi.fn();

    render(
      <ExecutionQueuePanel
        items={mockItems}
        canStart
        hasActiveExecution={false}
        onStart={onStart}
      />,
    );

    // Default: first item in detail panel
    expect(screen.getByTestId('detail-panel-heading')).toHaveTextContent(
      'SIGUIENTE OPERACIÓN',
    );
    expect(screen.getByTestId('queue-card-sch-1')).toBeInTheDocument();
    expect(screen.getByTestId('queue-select-sch-1')).toHaveAttribute(
      'aria-selected',
      'true',
    );

    // Select third item from queue rail
    fireEvent.click(screen.getByTestId('queue-select-sch-3'));
    expect(onStart).not.toHaveBeenCalled();

    expect(screen.getByTestId('detail-panel-heading')).toHaveTextContent(
      'OPERACIÓN SELECCIONADA',
    );
    expect(screen.getByTestId('queue-card-sch-3')).toBeInTheDocument();
    expect(screen.getByTestId('queue-op-sch-3')).toHaveTextContent(
      'OP-DEMO-CNC-40 (ACABADO)',
    );
    expect(screen.getByTestId('queue-wo-sch-3')).toHaveTextContent(
      'OT-DEMO-CNC-04',
    );
    expect(screen.getByTestId('queue-hp-sch-3')).toHaveTextContent(
      'HP-DEMO-CNC-04',
    );
    expect(screen.getByTestId('queue-planned-sch-3')).toHaveTextContent(
      '4 UND',
    );
    expect(screen.getByTestId('queue-priority-sch-3')).toHaveTextContent('LOW');
    expect(screen.getByTestId('queue-select-sch-3')).toHaveAttribute(
      'aria-selected',
      'true',
    );

    // Start button corresponds to selected operation
    fireEvent.click(screen.getByTestId('start-btn-sch-3'));
    expect(onStart).toHaveBeenCalledTimes(1);
    expect(onStart).toHaveBeenCalledWith(mockItems[2]);

    // Return to first operation
    fireEvent.click(screen.getByTestId('queue-select-sch-1'));
    expect(screen.getByTestId('detail-panel-heading')).toHaveTextContent(
      'SIGUIENTE OPERACIÓN',
    );
    expect(screen.getByTestId('queue-card-sch-1')).toBeInTheDocument();
  });

  it('respects permissions and active execution restrictions on selected operation', () => {
    const { rerender } = render(
      <ExecutionQueuePanel
        items={mockItems}
        canStart={false}
        hasActiveExecution={false}
        onStart={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByTestId('queue-select-sch-2'));
    expect(screen.queryByTestId('start-btn-sch-2')).not.toBeInTheDocument();

    rerender(
      <ExecutionQueuePanel
        items={mockItems}
        canStart
        hasActiveExecution
        onStart={vi.fn()}
      />,
    );

    expect(screen.getByTestId('start-btn-sch-2')).toBeDisabled();
    expect(screen.getByTestId('start-disabled-reason-sch-2')).toHaveTextContent(
      'Finaliza la operación en curso antes de iniciar otra.',
    );
  });

  it('preserves selection on queue refresh if still present, and falls back to first or empty when removed', () => {
    const { rerender } = render(
      <ExecutionQueuePanel
        items={mockItems}
        canStart
        hasActiveExecution={false}
        onStart={vi.fn()}
      />,
    );

    fireEvent.click(screen.getByTestId('queue-select-sch-2'));
    expect(screen.getByTestId('queue-card-sch-2')).toBeInTheDocument();

    // Refresh where sch-2 is still present (sch-1 removed)
    rerender(
      <ExecutionQueuePanel
        items={[mockItems[1], mockItems[2]]}
        canStart
        hasActiveExecution={false}
        onStart={vi.fn()}
      />,
    );
    expect(screen.getByTestId('queue-card-sch-2')).toBeInTheDocument();
    // Since sch-2 is now items[0], heading updates to SIGUIENTE OPERACIÓN
    expect(screen.getByTestId('detail-panel-heading')).toHaveTextContent(
      'SIGUIENTE OPERACIÓN',
    );

    // Select sch-3, then refresh where sch-3 is removed
    fireEvent.click(screen.getByTestId('queue-select-sch-3'));
    expect(screen.getByTestId('queue-card-sch-3')).toBeInTheDocument();

    rerender(
      <ExecutionQueuePanel
        items={[mockItems[0], mockItems[1]]}
        canStart
        hasActiveExecution={false}
        onStart={vi.fn()}
      />,
    );
    expect(screen.getByTestId('queue-card-sch-1')).toBeInTheDocument();
    expect(screen.getByTestId('detail-panel-heading')).toHaveTextContent(
      'SIGUIENTE OPERACIÓN',
    );

    // Empty queue
    rerender(
      <ExecutionQueuePanel
        items={[]}
        canStart
        hasActiveExecution={false}
        onStart={vi.fn()}
      />,
    );
    expect(screen.getByTestId('queue-empty-state')).toBeInTheDocument();
  });
});
