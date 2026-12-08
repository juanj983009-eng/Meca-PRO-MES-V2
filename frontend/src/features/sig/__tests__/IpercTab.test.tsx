import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type {
  SigRiskAssessment,
  SigRiskAssessmentItem,
} from '../../../api/types';
import { IpercTab } from '../components/IpercTab';

const mockAssessments: SigRiskAssessment[] = [
  {
    id: 'iperc-1',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-1',
    code: 'IPERC-DEMO-MEC-01',
    name: '[DEMO] Matriz IPERC Taller Mecanizado CNC',
    revisionNumber: 1,
    status: 'ACTIVE',
    effectiveFrom: '2026-12-03',
    createdByUserId: 'user-1',
  },
  {
    id: 'iperc-2',
    companyId: 'comp-1',
    plantId: 'plant-1',
    areaId: 'area-2',
    code: 'IPERC-DEMO-ENS-01',
    name: '[DEMO] Matriz IPERC Ensamble Mecánico',
    revisionNumber: 1,
    status: 'DRAFT',
    createdByUserId: 'user-1',
  },
];

const mockItems: SigRiskAssessmentItem[] = [
  {
    id: 'item-1',
    assessmentId: 'iperc-1',
    sequenceNo: 1,
    processName: 'Mecanizado CNC',
    activity: 'Torneado de ejes',
    routine: true,
    hazard: 'Proyección de virutas metálicas calientes',
    risk: 'Lesión ocular o quemadura leve',
    existingControls: 'Guarda frontal cerrada y lentes de seguridad',
    proposedControls: 'Inspección semanal de policarbonato de guarda',
    probability: 3,
    severity: 3,
    riskScore: 9,
    riskLevel: 'MEDIUM',
  },
];

describe('IpercTab', () => {
  it('muestra estados en español, filtra por estado y selecciona matriz', () => {
    const onSelectAssessment = vi.fn();
    render(
      <IpercTab
        assessments={mockAssessments}
        selectedAssessment={null}
        items={[]}
        loadingAssessments={false}
        loadingItems={false}
        canManageIperc={true}
        canClose={true}
        onSelectAssessment={onSelectAssessment}
        onOpenCreateAssessment={vi.fn()}
        onOpenAddItem={vi.fn()}
        onCreateRevision={vi.fn()}
        onOpenActivate={vi.fn()}
        onArchive={vi.fn()}
      />,
    );

    const table = screen.getByTestId('iperc-assessments-table');
    expect(within(table).getByText('Activa')).toBeInTheDocument();
    expect(within(table).getByText('Borrador')).toBeInTheDocument();
    expect(within(table).queryByText('ACTIVE')).not.toBeInTheDocument();

    fireEvent.change(screen.getByTestId('iperc-filter-status'), {
      target: { value: 'DRAFT' },
    });
    expect(screen.getByTestId('iperc-assessments-summary')).toHaveTextContent(
      'Mostrando 1 de 2 matrices',
    );
    expect(screen.getByText('IPERC-DEMO-ENS-01')).toBeInTheDocument();
    expect(screen.queryByText('IPERC-DEMO-MEC-01')).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('btn-select-iperc-iperc-2'));
    expect(onSelectAssessment).toHaveBeenCalledWith(mockAssessments[1]);
  });

  it('muestra código y cantidad de peligros separados en el detalle y explica P y S', () => {
    render(
      <IpercTab
        assessments={mockAssessments}
        selectedAssessment={mockAssessments[0]}
        items={mockItems}
        loadingAssessments={false}
        loadingItems={false}
        canManageIperc={true}
        canClose={true}
        onSelectAssessment={vi.fn()}
        onOpenCreateAssessment={vi.fn()}
        onOpenAddItem={vi.fn()}
        onCreateRevision={vi.fn()}
        onOpenActivate={vi.fn()}
        onArchive={vi.fn()}
      />,
    );

    expect(screen.getByTestId('iperc-detail-code')).toHaveTextContent(
      'Código: IPERC-DEMO-MEC-01',
    );
    expect(screen.getByTestId('iperc-detail-count')).toHaveTextContent(
      '1 peligro evaluado',
    );

    const itemsTable = screen.getByTestId('iperc-items-table');
    expect(
      within(itemsTable).getByLabelText(
        'Probabilidad (1: Remota .. 5: Muy Frecuente)',
      ),
    ).toBeInTheDocument();
    expect(
      within(itemsTable).getByLabelText(
        'Severidad (1: Leve .. 5: Catastrófica)',
      ),
    ).toBeInTheDocument();
    expect(within(itemsTable).getByText('Medio')).toBeInTheDocument();
    expect(within(itemsTable).getByText('9')).toBeInTheDocument();
    expect(
      within(itemsTable).getByText('Proyección de virutas metálicas calientes'),
    ).toBeInTheDocument();
  });

  it('muestra estado de carga y matriz sin peligros', () => {
    const { rerender } = render(
      <IpercTab
        assessments={[]}
        selectedAssessment={null}
        items={[]}
        loadingAssessments={true}
        loadingItems={false}
        canManageIperc={true}
        canClose={true}
        onSelectAssessment={vi.fn()}
        onOpenCreateAssessment={vi.fn()}
        onOpenAddItem={vi.fn()}
        onCreateRevision={vi.fn()}
        onOpenActivate={vi.fn()}
        onArchive={vi.fn()}
      />,
    );
    expect(screen.getByText('Cargando matrices IPERC...')).toBeInTheDocument();

    rerender(
      <IpercTab
        assessments={mockAssessments}
        selectedAssessment={mockAssessments[1]}
        items={[]}
        loadingAssessments={false}
        loadingItems={false}
        canManageIperc={true}
        canClose={true}
        onSelectAssessment={vi.fn()}
        onOpenCreateAssessment={vi.fn()}
        onOpenAddItem={vi.fn()}
        onCreateRevision={vi.fn()}
        onOpenActivate={vi.fn()}
        onArchive={vi.fn()}
      />,
    );
    expect(screen.getByTestId('iperc-items-empty')).toBeInTheDocument();
    expect(screen.getByTestId('btn-add-first-iperc-item')).toBeInTheDocument();
  });

  it('mantiene todas las columnas visibles, ordenación funcional y región desplazable por teclado', () => {
    const twoItems: SigRiskAssessmentItem[] = [
      mockItems[0],
      {
        id: 'item-2',
        assessmentId: 'iperc-1',
        sequenceNo: 2,
        processName: 'Soldadura MIG',
        activity: 'Unión de chasis',
        routine: false,
        hazard: 'Humos metálicos y arco eléctrico',
        risk: 'Irritación respiratoria o fotoconjuntivitis',
        existingControls: 'Extractor localizado y careta fotosensible',
        proposedControls: 'Monitoreo semestral de humos',
        probability: 4,
        severity: 4,
        riskScore: 16,
        riskLevel: 'HIGH',
      },
    ];

    render(
      <IpercTab
        assessments={mockAssessments}
        selectedAssessment={mockAssessments[0]}
        items={twoItems}
        loadingAssessments={false}
        loadingItems={false}
        canManageIperc={true}
        canClose={true}
        onSelectAssessment={vi.fn()}
        onOpenCreateAssessment={vi.fn()}
        onOpenAddItem={vi.fn()}
        onCreateRevision={vi.fn()}
        onOpenActivate={vi.fn()}
        onArchive={vi.fn()}
      />,
    );

    const scrollRegion = screen.getByTestId('iperc-items-scroll');
    expect(scrollRegion).toHaveAttribute('tabindex', '0');
    expect(scrollRegion).toHaveAttribute('role', 'region');

    const itemsTable = screen.getByTestId('iperc-items-table');
    const headers = within(itemsTable).getAllByRole('columnheader');
    expect(headers).toHaveLength(12);
    expect(headers.map((h) => h.textContent?.trim())).toEqual([
      '#',
      'Proceso',
      'Actividad',
      'Rutinario',
      'Peligro',
      'Riesgo y Consecuencia',
      'Controles Actuales',
      'P',
      'S',
      'Score',
      'Nivel de Riesgo',
      'Controles Propuestos',
    ]);

    // Ordenar por Score (descendente en primer clic, ascendente en segundo clic)
    const scoreSortBtn = within(itemsTable).getByRole('button', {
      name: /Puntuación de riesgo/i,
    });
    fireEvent.click(scoreSortBtn);
    const scoreHeader = scoreSortBtn.closest('th');
    expect(scoreHeader).toHaveAttribute('aria-sort', 'descending');
    const rowsAfterDesc = within(itemsTable).getAllByRole('row').slice(1);
    expect(rowsAfterDesc[0]).toHaveTextContent('Soldadura MIG');
    expect(rowsAfterDesc[1]).toHaveTextContent('Mecanizado CNC');

    fireEvent.click(scoreSortBtn);
    expect(scoreHeader).toHaveAttribute('aria-sort', 'ascending');
    const rowsAfterAsc = within(itemsTable).getAllByRole('row').slice(1);
    expect(rowsAfterAsc[0]).toHaveTextContent('Mecanizado CNC');
    expect(rowsAfterAsc[1]).toHaveTextContent('Soldadura MIG');
  });
});
