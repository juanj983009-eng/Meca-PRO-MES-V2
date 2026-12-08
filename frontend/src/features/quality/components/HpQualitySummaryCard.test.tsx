import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { HpQualitySummaryCard } from './HpQualitySummaryCard';
import type { HpQualitySummary } from '../quality.types';

const baseSummary: HpQualitySummary = {
  hpId: 'hp-1',
  hpCode: 'HP-CAL-DEMO-04',
  plannedQty: 8,
  qualityState: 'NON_CONFORMING_PENDING_DISPOSITION',
  inspectionsCount: 1,
  totalReleasedQty: 0,
  totalScrapQty: 0,
  pendingInspectionQty: 0,
  pendingNonConformityQty: 2,
  pendingDispositionQty: 2,
  reworkCyclesCount: 0,
  activeReworkCycleId: null,
  activeReworkOperationStatus: null,
};

describe('HpQualitySummaryCard', () => {
  it('shows a single combined indicator when state is NON_CONFORMING_PENDING_DISPOSITION and qty > 0', () => {
    render(<HpQualitySummaryCard summary={baseSummary} />);

    expect(
      screen.getByTestId('summary-combined-nc-indicator'),
    ).toHaveTextContent('2 unidades pendientes de disposición');
    expect(screen.queryByTestId('quality-state-badge')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('summary-pending-disposition-pill'),
    ).not.toBeInTheDocument();
    expect(screen.getByText(/Total Inspecciones:/i)).toBeInTheDocument();
  });

  it('uses singular wording when pendingDispositionQty is 1', () => {
    render(
      <HpQualitySummaryCard
        summary={{ ...baseSummary, pendingDispositionQty: 1 }}
      />,
    );

    expect(
      screen.getByTestId('summary-combined-nc-indicator'),
    ).toHaveTextContent('1 unidad pendiente de disposición');
  });

  it('falls back to the state badge when pendingDispositionQty is 0', () => {
    render(
      <HpQualitySummaryCard
        summary={{ ...baseSummary, pendingDispositionQty: 0 }}
      />,
    );

    expect(screen.getByTestId('quality-state-badge')).toHaveTextContent(
      'NC pendiente de disposición',
    );
    expect(
      screen.queryByTestId('summary-combined-nc-indicator'),
    ).not.toBeInTheDocument();
  });

  it('preserves both state badge and pending disposition pill for other states with pending disposition qty', () => {
    render(
      <HpQualitySummaryCard
        summary={{
          ...baseSummary,
          qualityState: 'PARTIALLY_RELEASED',
          totalReleasedQty: 5,
          pendingDispositionQty: 3,
          reworkCyclesCount: 1,
          activeReworkCycleId: 'rw-1',
          activeReworkOperationStatus: 'IN_PROGRESS',
        }}
      />,
    );

    expect(screen.getByTestId('quality-state-badge')).toHaveTextContent(
      'Liberación parcial',
    );
    expect(
      screen.getByTestId('summary-pending-disposition-pill'),
    ).toHaveTextContent('3 unidades pendientes de disposición');
    expect(
      screen.getByText(/Estado de reproceso: Reproceso en curso/i),
    ).toBeInTheDocument();
  });

  it('renders standard state without alert pills when no NC disposition is pending', () => {
    render(
      <HpQualitySummaryCard
        summary={{
          ...baseSummary,
          qualityState: 'RELEASED',
          totalReleasedQty: 8,
          pendingNonConformityQty: 0,
          pendingDispositionQty: 0,
        }}
      />,
    );

    expect(screen.getByTestId('quality-state-badge')).toHaveTextContent(
      'Liberado',
    );
    expect(
      screen.queryByTestId('summary-combined-nc-indicator'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('summary-pending-disposition-pill'),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId('summary-released-qty')).toHaveTextContent('8');
  });
});
