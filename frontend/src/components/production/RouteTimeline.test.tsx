import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { RouteTimeline } from './RouteTimeline';
import type { OperationResponse } from '../../api/types';

const mockOperations: OperationResponse[] = [
  {
    id: 'op-2',
    hpId: 'hp-1',
    sequenceNo: 20,
    code: 'OP-20',
    operationType: 'FRESADO',
    description: 'Fresado de chavetero',
    estimatedDurationMinutes: 45,
    status: 'PENDING',
    cancellationReason: null,
    cancelledAt: null,
    requiredCapabilities: [
      { id: 'cap-2', code: 'FRESADO_CNC', name: 'Fresado CNC' },
    ],
    createdAt: '2026-09-18T10:00:00Z',
    updatedAt: '2026-09-18T10:00:00Z',
    version: 0,
  },
  {
    id: 'op-1',
    hpId: 'hp-1',
    sequenceNo: 10,
    code: 'OP-10',
    operationType: 'TORNEADO',
    description: 'Desbaste y acabado exterior',
    estimatedDurationMinutes: 60,
    status: 'READY',
    cancellationReason: null,
    cancelledAt: null,
    requiredCapabilities: [
      { id: 'cap-1', code: 'TORNO_CNC', name: 'Torneado CNC' },
      { id: 'cap-3', code: 'CONTROL_DIM', name: 'Control Dimensional' },
    ],
    createdAt: '2026-09-18T10:00:00Z',
    updatedAt: '2026-09-18T10:00:00Z',
    version: 0,
  },
];

describe('RouteTimeline Component', () => {
  it('renders operations sorted deterministically by sequenceNo ASC', () => {
    render(
      <RouteTimeline
        operations={mockOperations}
        isDraftOrder={true}
        canEditOperation={true}
        canCancelOperation={true}
      />,
    );

    const codeTitles = screen.getAllByTestId('op-code-title');
    expect(codeTitles).toHaveLength(2);
    // Despite mockOperations having OP-20 first, OP-10 must appear first due to sequenceNo 10 < 20
    expect(codeTitles[0]).toHaveTextContent('OP-10');
    expect(codeTitles[1]).toHaveTextContent('OP-20');
  });

  it('clearly distinguishes READY state from PENDING state visually and textually', () => {
    render(
      <RouteTimeline
        operations={mockOperations}
        isDraftOrder={false}
        canEditOperation={false}
        canCancelOperation={false}
      />,
    );

    // Verify READY indicator (Spanish presentation label)
    const readyIndicator = screen.getByTestId('ready-indicator');
    expect(readyIndicator).toBeInTheDocument();
    expect(readyIndicator).toHaveTextContent(
      /Lista para inicio de manufactura/i,
    );

    // Verify PENDING indicator (Spanish presentation label)
    const pendingIndicator = screen.getByTestId('pending-indicator');
    expect(pendingIndicator).toBeInTheDocument();
    expect(pendingIndicator).toHaveTextContent(/En espera de etapas previas/i);

    // Verify status badges
    expect(screen.getByTestId('op-status-OP-10')).toHaveTextContent(
      /LISTA|READY/i,
    );
    expect(screen.getByTestId('op-status-OP-20')).toHaveTextContent(
      /PENDIENTE|PENDING/i,
    );
  });

  it('renders required capability chips with code and name', () => {
    render(
      <RouteTimeline
        operations={mockOperations}
        isDraftOrder={true}
        canEditOperation={true}
        canCancelOperation={true}
      />,
    );

    expect(screen.getByTestId('cap-badge-TORNO_CNC')).toHaveTextContent(
      'TORNO_CNC — Torneado CNC',
    );
    expect(screen.getByTestId('cap-badge-CONTROL_DIM')).toHaveTextContent(
      'CONTROL_DIM — Control Dimensional',
    );
    expect(screen.getByTestId('cap-badge-FRESADO_CNC')).toHaveTextContent(
      'FRESADO_CNC — Fresado CNC',
    );
  });

  it('hides edit and cancel action buttons when order is not DRAFT', () => {
    render(
      <RouteTimeline
        operations={mockOperations}
        isDraftOrder={false} // CONFIRMED or CANCELLED
        canEditOperation={true}
        canCancelOperation={true}
      />,
    );

    expect(screen.queryByTestId('edit-op-OP-10')).not.toBeInTheDocument();
    expect(screen.queryByTestId('cancel-op-OP-10')).not.toBeInTheDocument();
  });

  it('triggers onEditOperation and onCancelOperation callbacks when clicked', () => {
    const onEdit = vi.fn();
    const onCancel = vi.fn();

    render(
      <RouteTimeline
        operations={mockOperations}
        isDraftOrder={true}
        canEditOperation={true}
        canCancelOperation={true}
        onEditOperation={onEdit}
        onCancelOperation={onCancel}
      />,
    );

    fireEvent.click(screen.getByTestId('edit-op-OP-10'));
    expect(onEdit).toHaveBeenCalledWith(
      expect.objectContaining({ code: 'OP-10' }),
    );

    fireEvent.click(screen.getByTestId('cancel-op-OP-20'));
    expect(onCancel).toHaveBeenCalledWith(
      expect.objectContaining({ code: 'OP-20' }),
    );
  });

  it('renders empty state when there are no operations', () => {
    render(
      <RouteTimeline
        operations={[]}
        isDraftOrder={true}
        canEditOperation={true}
        canCancelOperation={true}
      />,
    );

    expect(screen.getByTestId('operations-empty-state')).toHaveTextContent(
      'Esta HP todavía no tiene operaciones registradas en su ruta.',
    );
  });

  it('renders operation with status SCHEDULED without crashing and displays badge', () => {
    const scheduledOp: OperationResponse = {
      ...mockOperations[0],
      code: 'OP-30',
      status: 'SCHEDULED',
    };
    render(
      <RouteTimeline
        operations={[scheduledOp]}
        isDraftOrder={false}
        canEditOperation={false}
        canCancelOperation={false}
      />,
    );

    expect(screen.getByTestId('op-status-OP-30')).toHaveTextContent(
      /PROGRAMADA|SCHEDULED/i,
    );
  });
});
