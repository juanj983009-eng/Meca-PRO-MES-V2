import { describe, it, expect, vi, afterEach } from 'vitest';
import { render, screen, fireEvent, act } from '@testing-library/react';
import { ActiveExecutionCard } from './ActiveExecutionCard';
import type {
  EnrichedActiveExecution,
  DowntimeEvent,
} from '../execution.types';

const mockExecution: EnrichedActiveExecution = {
  id: 'exec-1',
  executionId: 'exec-1',
  scheduleId: 'sch-1',
  operationScheduleId: 'sch-1',
  operationId: 'op-1',
  operationCode: 'OP-010',
  operationType: 'TORNEADO',
  hpCode: 'HP-100',
  workOrderCode: 'OT-500',
  status: 'IN_PROGRESS',
  workstationId: 'ws-1',
  workstationCode: 'EST-01',
  machineId: 'm-1',
  machineCode: 'MAQ-01',
  shiftId: 'sh-1',
  shiftCode: 'TURNO_1',
  startedAt: new Date(Date.now() - 3600000).toISOString(), // 1h ago
  plannedQty: 25,
  unitOfMeasure: 'PZA',
};

const mockActiveDowntime: DowntimeEvent = {
  id: 'dt-active-1',
  operationExecutionId: 'exec-1',
  reasonId: 'r-1',
  reasonCode: 'PAR-TEC-01',
  reasonName: 'Fallo eléctrico en husillo',
  reasonCategory: 'TECNICA',
  planned: false,
  note: 'Revisión por electricista',
  status: 'ACTIVE',
  startedAt: new Date(Date.now() - 300000).toISOString(), // 5m ago
  startedByUsername: 'carlos.op',
};

const mockHistoryEvents: DowntimeEvent[] = [
  {
    id: 'dt-closed-1',
    operationExecutionId: 'exec-1',
    reasonId: 'r-2',
    reasonCode: 'PAR-LOG-01',
    reasonName: 'Falta de materia prima',
    reasonCategory: 'LOGISTICA',
    planned: false,
    status: 'CLOSED',
    startedAt: new Date(Date.now() - 1800000).toISOString(),
    endedAt: new Date(Date.now() - 1200000).toISOString(),
    durationSeconds: 600,
    startedByUsername: 'carlos.op',
    endedByUsername: 'carlos.op',
  },
];

describe('ActiveExecutionCard', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('renderiza estado normal: badge En Ejecución, botón Iniciar parada y Finalizar Operación', () => {
    const onStartDowntime = vi.fn();
    const onComplete = vi.fn();

    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalize={true}
        canStart={true}
        onOpenComplete={onComplete}
        onOpenStartDowntime={onStartDowntime}
      />,
    );

    expect(screen.getByTestId('active-execution-badge')).toHaveTextContent(
      'En Ejecución',
    );
    expect(screen.getByTestId('active-execution-timer')).toBeInTheDocument();
    expect(
      screen.queryByTestId('active-downtime-timer'),
    ).not.toBeInTheDocument();

    const startDtBtn = screen.getByTestId('start-downtime-button');
    expect(startDtBtn).toBeInTheDocument();
    fireEvent.click(startDtBtn);
    expect(onStartDowntime).toHaveBeenCalledTimes(1);

    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).not.toBeDisabled();
    fireEvent.click(finishBtn);
    expect(onComplete).toHaveBeenCalledTimes(1);
  });

  it('renderiza estado de parada activa: badge Parada activa, detalles de motivo y dual timers', () => {
    const onEndDowntime = vi.fn();

    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalize={true}
        canStart={true}
        activeDowntime={mockActiveDowntime}
        onOpenComplete={vi.fn()}
        onEndDowntime={onEndDowntime}
      />,
    );

    expect(screen.getByTestId('active-downtime-badge')).toHaveTextContent(
      'Parada activa',
    );
    expect(screen.getByTestId('active-downtime-reason')).toHaveTextContent(
      '[PAR-TEC-01] Fallo eléctrico en husillo',
    );
    expect(screen.getByTestId('active-downtime-note')).toHaveTextContent(
      'Revisión por electricista',
    );

    // Dual timers
    expect(screen.getByTestId('active-execution-timer')).toBeInTheDocument();
    expect(screen.getByTestId('active-downtime-timer')).toBeInTheDocument();

    // Dominant CTA: Reanudar producción
    const resumeBtn = screen.getByTestId('resume-production-button');
    expect(resumeBtn).toBeInTheDocument();
    fireEvent.click(resumeBtn);
    expect(onEndDowntime).toHaveBeenCalledTimes(1);

    // Finalizar Operación is disabled with hint
    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).toBeDisabled();
    expect(
      screen.getByTestId('finish-execution-disabled-hint'),
    ).toHaveTextContent('Finaliza la parada antes de completar la ejecución.');
  });

  it('actualiza el contador de parada cada segundo', () => {
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'Date'] });

    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalize={true}
        canStart={true}
        activeDowntime={mockActiveDowntime}
        onOpenComplete={vi.fn()}
      />,
    );

    const initialDtTimer = screen.getByTestId(
      'active-downtime-timer',
    ).textContent;

    act(() => {
      vi.advanceTimersByTime(2000);
    });

    const updatedDtTimer = screen.getByTestId(
      'active-downtime-timer',
    ).textContent;
    expect(updatedDtTimer).not.toBe(initialDtTimer);
  });

  it('muestra el historial de paradas cerradas si existen eventos pasados', () => {
    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalize={true}
        canStart={true}
        downtimeHistory={mockHistoryEvents}
        onOpenComplete={vi.fn()}
      />,
    );

    expect(screen.getByTestId('downtime-history-panel')).toBeInTheDocument();
    expect(
      screen.getByTestId(`downtime-history-item-${mockHistoryEvents[0].id}`),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId(`downtime-history-reason-${mockHistoryEvents[0].id}`),
    ).toHaveTextContent('[PAR-LOG-01] Falta de materia prima');
    expect(
      screen.getByTestId(
        `downtime-history-duration-${mockHistoryEvents[0].id}`,
      ),
    ).toHaveTextContent('10:00');
  });

  it('renderiza banner de error y deshabilita Finalizar Operación si activeDowntimeStatus es ERROR', () => {
    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalizeExecution={true}
        canStartDowntime={true}
        activeDowntimeStatus="ERROR"
        activeDowntimeError="No se pudo verificar el estado de paradas. Actualiza para continuar."
        onOpenComplete={vi.fn()}
      />,
    );

    expect(
      screen.getByTestId('active-downtime-error-banner'),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId('active-downtime-error-banner'),
    ).toHaveTextContent(
      'No se pudo verificar el estado de paradas. Actualiza para continuar.',
    );

    const finishBtn = screen.getByTestId('finish-execution-button');
    expect(finishBtn).toBeDisabled();
    expect(
      screen.getByTestId('finish-execution-disabled-hint'),
    ).toHaveTextContent(
      'No se pudo verificar el estado de paradas. Actualiza para continuar.',
    );
  });

  it('muestra mensaje de error degradado en el panel de historial si falla su carga', () => {
    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalizeExecution={true}
        canStartDowntime={true}
        downtimeHistory={[]}
        downtimeHistoryError="No se pudo cargar el historial de paradas."
        onOpenComplete={vi.fn()}
      />,
    );

    expect(screen.getByTestId('downtime-history-panel')).toBeInTheDocument();
    expect(screen.getByTestId('downtime-history-error')).toHaveTextContent(
      'No se pudo cargar el historial de paradas.',
    );
  });

  it('respeta permisos granulares: canStartDowntime, canEndDowntime, canFinalizeExecution', () => {
    // 1. Without canStartDowntime
    const { unmount } = render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalizeExecution={true}
        canStartDowntime={false}
        onOpenComplete={vi.fn()}
      />,
    );

    expect(
      screen.queryByTestId('start-downtime-button'),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId('finish-execution-button')).toBeInTheDocument();

    unmount();

    // 2. In active downtime, without canEndDowntime
    render(
      <ActiveExecutionCard
        execution={mockExecution}
        canFinalizeExecution={true}
        canStartDowntime={false}
        canEndDowntime={false}
        activeDowntime={mockActiveDowntime}
        onOpenComplete={vi.fn()}
      />,
    );

    expect(
      screen.queryByTestId('resume-production-button'),
    ).not.toBeInTheDocument();
  });
});
