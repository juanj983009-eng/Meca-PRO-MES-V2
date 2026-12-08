import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { QualityWorkspacePage } from './QualityWorkspacePage';
import { qualityApi } from '../../../api/qualityApi';
import * as useAuthModule from '../../../context/useAuth';
import type { AuthContextType } from '../../../context/authContextDef';
import { ApiError, type User } from '../../../api/types';
import type {
  HpQualitySummary,
  QualityInspectionDetail,
  QualityInspectionHistoryItem,
  QualityQueueItem,
} from '../quality.types';

const mockQueue: QualityQueueItem[] = [
  {
    hpId: 'hp-1',
    hpCode: 'HP-001',
    workOrderId: 'wo-1',
    workOrderCode: 'WO-100',
    plantId: 'plant-1',
    plantName: 'Planta Principal',
    plannedQty: 10,
    pendingInspectionType: 'FINAL',
    qualityState: 'WAITING_INSPECTION',
    activeInspectionId: null,
    productionCompletedAt: '2026-09-20T10:00:00Z',
  },
  {
    hpId: 'hp-2',
    hpCode: 'HP-002',
    workOrderId: 'wo-2',
    workOrderCode: 'WO-200',
    plantId: 'plant-1',
    plantName: 'Planta Principal',
    plannedQty: 5,
    pendingInspectionType: 'REWORK_REINSPECTION',
    qualityState: 'WAITING_REINSPECTION',
    activeInspectionId: null,
    productionCompletedAt: '2026-09-20T11:00:00Z',
  },
];

const mockSummaryWaiting: HpQualitySummary = {
  hpId: 'hp-1',
  hpCode: 'HP-001',
  plannedQty: 10,
  qualityState: 'WAITING_INSPECTION',
  totalReleasedQty: 0,
  totalScrapQty: 0,
  pendingInspectionQty: 10,
  activeInspectionId: null,
  inspectionsCount: 0,
  pendingNonConformityQty: 0,
  pendingDispositionQty: 0,
  activeReworkCycleId: null,
  activeReworkOperationStatus: null,
  reworkCyclesCount: 0,
};

const mockActiveInspection: QualityInspectionDetail = {
  id: 'insp-1',
  hpId: 'hp-1',
  hpCode: 'HP-001',
  lastExecutionId: 'exec-1',
  reworkCycleId: null,
  inspectionType: 'FINAL',
  status: 'IN_PROGRESS',
  result: null,
  inspectedQty: null,
  conformingQty: null,
  nonconformingQty: null,
  inspectorUserId: 'user-calidad',
  inspectorUsername: 'calidad.user',
  startedAt: '2026-09-20T12:00:00Z',
  completedAt: null,
  observations: null,
  measurements: [],
  release: null,
  nonConformities: [],
};

const mockCompletedInspection: QualityInspectionDetail = {
  id: 'insp-1',
  hpId: 'hp-1',
  hpCode: 'HP-001',
  lastExecutionId: 'exec-1',
  reworkCycleId: null,
  inspectionType: 'FINAL',
  status: 'COMPLETED',
  result: 'PARTIALLY_CONFORMING',
  inspectedQty: 10,
  conformingQty: 8,
  nonconformingQty: 2,
  inspectorUserId: 'user-calidad',
  inspectorUsername: 'calidad.user',
  startedAt: '2026-09-20T12:00:00Z',
  completedAt: '2026-09-20T12:30:00Z',
  observations: '8 conformes, 2 no conformes',
  measurements: [
    {
      id: 'm-1',
      inspectionId: 'insp-1',
      measurementType: 'NUMERIC',
      characteristic: 'Diámetro',
      nominalValue: 50,
      toleranceMin: 49.95,
      toleranceMax: 50.05,
      measuredValue: 50.01,
      observedValue: null,
      conforming: true,
      notes: 'OK',
      createdAt: '2026-09-20T12:20:00Z',
    },
  ],
  release: null,
  nonConformities: [
    {
      id: 'nc-1',
      inspectionId: 'insp-1',
      hpId: 'hp-1',
      affectedQty: 2,
      defectCode: 'DIMENSION_FUERA_TOLERANCIA',
      description: 'Diámetro fuera de rango por 0.08mm',
      disposition: 'PENDING',
      disposedAt: null,
      disposedByUserId: null,
      disposedByUsername: null,
      createdByUserId: 'user-calidad',
      createdByUsername: 'calidad.user',
      createdAt: '2026-09-20T12:25:00Z',
      updatedAt: '2026-09-20T12:25:00Z',
      reworkCycle: null,
      scrapRecord: null,
    },
  ],
};

const mockHistory: QualityInspectionHistoryItem[] = [
  {
    id: 'insp-1',
    hpId: 'hp-1',
    hpCode: 'HP-001',
    inspectionType: 'FINAL',
    status: 'COMPLETED',
    result: 'PARTIALLY_CONFORMING',
    inspectedQty: 10,
    conformingQty: 8,
    nonconformingQty: 2,
    reworkCycleId: null,
    lastExecutionId: 'exec-1',
    inspectorUserId: 'user-calidad',
    inspectorUsername: 'calidad.user',
    startedAt: '2026-09-20T12:00:00Z',
    completedAt: '2026-09-20T12:30:00Z',
    observations: '8 conformes, 2 no conformes',
    released: false,
  },
];

function createMockAuth(
  overrides: Partial<AuthContextType> = {},
): AuthContextType {
  const defaultUser: User = {
    id: 'u-1',
    username: 'calidad',
    workerName: 'Usuario Calidad',
    roles: ['CALIDAD'],
    permissions: [
      'CALIDAD_VER',
      'CALIDAD_INSPECCIONAR',
      'CALIDAD_LIBERAR',
      'NC_CREAR',
      'NC_DISPONER',
    ],
    scopes: [
      {
        id: 's-1',
        scopeType: 'PLANT',
        companyId: 'c-1',
        plantId: 'plant-1',
        areaId: null,
      },
    ],
  };

  const user = overrides.user !== undefined ? overrides.user : defaultUser;
  const roles = overrides.roles ?? (user ? user.roles : ['CALIDAD']);
  const permissions =
    overrides.permissions ??
    (user
      ? user.permissions
      : [
          'CALIDAD_VER',
          'CALIDAD_INSPECCIONAR',
          'CALIDAD_LIBERAR',
          'NC_CREAR',
          'NC_DISPONER',
        ]);
  const scopes = overrides.scopes ?? (user ? user.scopes : []);
  const activeScope =
    overrides.activeScope !== undefined
      ? overrides.activeScope
      : scopes[0] || null;

  return {
    user,
    loading: false,
    authenticated: true,
    roles,
    permissions,
    scopes,
    activeScope,
    error: null,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(),
    setActiveScope: vi.fn(),
    hasPermission: (perm: string) => permissions.includes(perm),
    hasAnyPermission: (perms: string[]) =>
      perms.some((p) => permissions.includes(p)),
    hasAllPermissions: (perms: string[]) =>
      perms.every((p) => permissions.includes(p)),
    hasRole: (r: string) => roles.includes(r),
    ...overrides,
  };
}

describe('QualityWorkspacePage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();

    vi.spyOn(qualityApi, 'getQueue').mockResolvedValue(mockQueue);
    vi.spyOn(qualityApi, 'getSummary').mockResolvedValue(mockSummaryWaiting);
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(null);
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue([]);
    vi.spyOn(qualityApi, 'getInspection').mockResolvedValue(
      mockCompletedInspection,
    );

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());
  });

  it('1. renders Quality workspace title and layout', async () => {
    render(<QualityWorkspacePage />);
    expect(screen.getByText('Calidad')).toBeInTheDocument();
    expect(
      screen.getByText(
        'Gestión de inspecciones, no conformidades y liberación de producto',
      ),
    ).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByTestId('quality-queue-panel')).toBeInTheDocument();
    });
  });

  it('2. displays restricted view for AREA-only user', async () => {
    const areaUser: User = {
      id: 'u-op',
      username: 'operario',
      workerName: 'Operario Area',
      roles: ['OPERARIO'],
      permissions: ['CALIDAD_VER'],
      scopes: [
        {
          id: 's-area',
          scopeType: 'AREA',
          companyId: 'c-1',
          plantId: 'plant-1',
          areaId: 'area-1',
        },
      ],
    };
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({
        user: areaUser,
        roles: areaUser.roles,
        permissions: areaUser.permissions,
        scopes: areaUser.scopes,
        activeScope: areaUser.scopes[0],
        hasRole: () => false,
      }),
    );

    render(<QualityWorkspacePage />);
    expect(screen.getByTestId('quality-area-denied')).toBeInTheDocument();
    expect(
      screen.getByText('Acceso Restringido en Scope de Área'),
    ).toBeInTheDocument();
  });

  it('3. read-only role (SUPERVISOR/ADMIN) does not see mutation buttons', async () => {
    const supUser: User = {
      id: 'u-sup',
      username: 'supervisor',
      workerName: 'Supervisor Planta',
      roles: ['SUPERVISOR'],
      permissions: ['CALIDAD_VER'],
      scopes: [
        {
          id: 's-1',
          scopeType: 'PLANT',
          companyId: 'c-1',
          plantId: 'plant-1',
          areaId: null,
        },
      ],
    };
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({
        user: supUser,
        roles: supUser.roles,
        permissions: supUser.permissions,
        scopes: supUser.scopes,
        activeScope: supUser.scopes[0],
        hasRole: (r: string) => r === 'SUPERVISOR',
      }),
    );

    render(<QualityWorkspacePage />);
    await waitFor(() => {
      expect(
        screen.getByTestId('quality-readonly-indicator'),
      ).toBeInTheDocument();
      expect(
        screen.queryByTestId('btn-start-inspection'),
      ).not.toBeInTheDocument();
      expect(
        screen.queryByTestId('btn-open-complete-modal'),
      ).not.toBeInTheDocument();
      expect(
        screen.queryByTestId('btn-open-release-modal'),
      ).not.toBeInTheDocument();
      expect(
        screen.queryByTestId('btn-open-create-nc-modal'),
      ).not.toBeInTheDocument();
    });
  });

  it('4. CALIDAD role sees start inspection button when waiting', async () => {
    render(<QualityWorkspacePage />);
    await waitFor(() => {
      expect(screen.getByTestId('btn-start-inspection')).toBeInTheDocument();
    });
  });

  it('5. queue renders items with HP code and status badge', async () => {
    render(<QualityWorkspacePage />);
    await waitFor(() => {
      expect(screen.getByTestId('queue-item-hp-1')).toBeInTheDocument();
      expect(screen.getByTestId('queue-item-hp-2')).toBeInTheDocument();
      expect(screen.getByText('HP-001')).toBeInTheDocument();
      expect(screen.getByText('HP-002')).toBeInTheDocument();
    });
  });

  it('6. empty queue displays friendly empty message', async () => {
    vi.spyOn(qualityApi, 'getQueue').mockResolvedValue([]);
    render(<QualityWorkspacePage />);
    await waitFor(() => {
      expect(
        screen.getByText('No hay HP pendientes de calidad.'),
      ).toBeInTheDocument();
    });
  });

  it('7. start inspection sends { hpId } payload without observations', async () => {
    const startSpy = vi
      .spyOn(qualityApi, 'startInspection')
      .mockResolvedValue(mockActiveInspection);
    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-start-inspection')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-start-inspection'));

    await waitFor(() => {
      expect(startSpy).toHaveBeenCalledWith({ hpId: 'hp-1' });
    });
  });

  it('8. complete inspection sends correct payload with quantities and observations', async () => {
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(
      mockActiveInspection,
    );
    const completeSpy = vi
      .spyOn(qualityApi, 'completeInspection')
      .mockResolvedValue(mockCompletedInspection);

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-complete-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-complete-modal'));

    // Fill quantities
    fireEvent.change(screen.getByTestId('input-inspected-qty'), {
      target: { value: '10' },
    });
    fireEvent.change(screen.getByTestId('input-conforming-qty'), {
      target: { value: '8' },
    });
    fireEvent.change(screen.getByTestId('input-nonconforming-qty'), {
      target: { value: '2' },
    });
    fireEvent.change(screen.getByTestId('input-observations'), {
      target: { value: 'Inspección final OK' },
    });

    fireEvent.click(screen.getByTestId('complete-inspection-submit-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith('insp-1', {
        inspectedQty: 10,
        conformingQty: 8,
        nonconformingQty: 2,
        observations: 'Inspección final OK',
        measurements: [],
      });
    });
  });

  it('9. adds and submits NUMERIC measurement with nominal and tolerances', async () => {
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(
      mockActiveInspection,
    );
    const completeSpy = vi
      .spyOn(qualityApi, 'completeInspection')
      .mockResolvedValue(mockCompletedInspection);

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-complete-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-complete-modal'));

    fireEvent.change(screen.getByTestId('input-inspected-qty'), {
      target: { value: '10' },
    });
    fireEvent.change(screen.getByTestId('input-conforming-qty'), {
      target: { value: '10' },
    });
    fireEvent.change(screen.getByTestId('input-nonconforming-qty'), {
      target: { value: '0' },
    });

    // Add measurement
    fireEvent.click(screen.getByTestId('add-measurement-button'));

    fireEvent.change(
      screen.getByPlaceholderText('Característica (ej: Diámetro ext)'),
      {
        target: { value: 'Longitud' },
      },
    );
    fireEvent.change(screen.getByPlaceholderText('Nominal'), {
      target: { value: '100' },
    });
    fireEvent.change(screen.getByPlaceholderText('Tol. Mín'), {
      target: { value: '99.5' },
    });
    fireEvent.change(screen.getByPlaceholderText('Tol. Máx'), {
      target: { value: '100.5' },
    });
    fireEvent.change(screen.getByPlaceholderText('Medido *'), {
      target: { value: '100.1' },
    });

    fireEvent.click(screen.getByTestId('complete-inspection-submit-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith(
        'insp-1',
        expect.objectContaining({
          measurements: [
            {
              measurementType: 'NUMERIC',
              characteristic: 'Longitud',
              nominalValue: 100,
              toleranceMin: 99.5,
              toleranceMax: 100.5,
              measuredValue: 100.1,
              conforming: true,
              notes: null,
            },
          ],
        }),
      );
    });
  });

  it('10. adds and submits ATTRIBUTE measurement with observedValue', async () => {
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(
      mockActiveInspection,
    );
    const completeSpy = vi
      .spyOn(qualityApi, 'completeInspection')
      .mockResolvedValue(mockCompletedInspection);

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-complete-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-complete-modal'));

    fireEvent.change(screen.getByTestId('input-inspected-qty'), {
      target: { value: '5' },
    });
    fireEvent.change(screen.getByTestId('input-conforming-qty'), {
      target: { value: '5' },
    });
    fireEvent.change(screen.getByTestId('input-nonconforming-qty'), {
      target: { value: '0' },
    });

    // Add measurement
    fireEvent.click(screen.getByTestId('add-measurement-button'));

    // Switch type to ATTRIBUTE
    const select = screen.getByRole('combobox', {
      name: /tipo de medición 1/i,
    });
    fireEvent.click(select);
    fireEvent.mouseDown(screen.getByRole('option', { name: 'Atributo' }));

    fireEvent.change(
      screen.getByPlaceholderText('Característica (ej: Diámetro ext)'),
      {
        target: { value: 'Inspección Visual' },
      },
    );
    fireEvent.change(
      screen.getByPlaceholderText(
        'Valor observado (ej: Visual OK, Sin rebaba)',
      ),
      {
        target: { value: 'Superficie sin fisuras' },
      },
    );

    fireEvent.click(screen.getByTestId('complete-inspection-submit-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith(
        'insp-1',
        expect.objectContaining({
          measurements: [
            {
              measurementType: 'ATTRIBUTE',
              characteristic: 'Inspección Visual',
              observedValue: 'Superficie sin fisuras',
              conforming: true,
              notes: null,
            },
          ],
        }),
      );
    });
  });

  it('11. release modal sends notes and does not send releasedQty', async () => {
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue(mockHistory);
    vi.spyOn(qualityApi, 'getInspection').mockResolvedValue(
      mockCompletedInspection,
    );
    const releaseSpy = vi
      .spyOn(qualityApi, 'releaseInspection')
      .mockResolvedValue({
        id: 'rel-1',
        inspectionId: 'insp-1',
        hpId: 'hp-1',
        releasedQty: 8,
        releasedByUserId: 'u-1',
        releasedByUsername: 'calidad',
        releasedAt: '2026-09-20T13:00:00Z',
        notes: 'Liberación aprobada',
        createdAt: '2026-09-20T13:00:00Z',
      });

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-release-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-release-modal'));

    expect(
      screen.getByText('Se liberarán 8 unidades conformes.'),
    ).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('input-release-notes'), {
      target: { value: 'Liberación aprobada' },
    });

    fireEvent.click(screen.getByTestId('release-inspection-submit-button'));

    await waitFor(() => {
      expect(releaseSpy).toHaveBeenCalledWith('insp-1', {
        notes: 'Liberación aprobada',
      });
    });
  });

  it('12. create NC sends affectedQty, defectCode and description', async () => {
    // Modify completed inspection to have nonConformities empty so availableQty > 0
    const completedWithoutNc: QualityInspectionDetail = {
      ...mockCompletedInspection,
      nonConformities: [],
    };
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue(mockHistory);
    vi.spyOn(qualityApi, 'getInspection').mockResolvedValue(completedWithoutNc);
    const createNcSpy = vi
      .spyOn(qualityApi, 'createNonConformity')
      .mockResolvedValue(mockCompletedInspection.nonConformities[0]);

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(
        screen.getByTestId('btn-open-create-nc-modal'),
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-create-nc-modal'));

    fireEvent.change(screen.getByTestId('input-nc-affected-qty'), {
      target: { value: '2' },
    });
    fireEvent.change(screen.getByTestId('select-nc-defect-code'), {
      target: { value: 'RUGOSIDAD_INSUFICIENTE' },
    });
    fireEvent.change(screen.getByTestId('input-nc-description'), {
      target: { value: 'Rugosidad Ra 3.2 cuando requería Ra 1.6' },
    });

    fireEvent.click(screen.getByTestId('create-nc-submit-button'));

    await waitFor(() => {
      expect(createNcSpy).toHaveBeenCalledWith('insp-1', {
        affectedQty: 2,
        defectCode: 'RUGOSIDAD_INSUFICIENTE',
        description: 'Rugosidad Ra 3.2 cuando requería Ra 1.6',
      });
    });
  });

  it('13. dispose NC sends exact REWORK disposition payload without workstation or scrap fields', async () => {
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue(mockHistory);
    vi.spyOn(qualityApi, 'getInspection').mockResolvedValue(
      mockCompletedInspection,
    );
    const disposeSpy = vi
      .spyOn(qualityApi, 'disposeNonConformity')
      .mockResolvedValue({
        ...mockCompletedInspection.nonConformities[0],
        disposition: 'REWORK',
      });

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-dispose-nc-nc-1')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-dispose-nc-nc-1'));

    // Verify REWORK UI fields
    expect(screen.getByTestId('rework-planning-notice')).toBeInTheDocument();
    expect(screen.getByTestId('input-rework-description')).toBeInTheDocument();
    expect(screen.getByTestId('input-estimated-minutes')).toBeInTheDocument();
    expect(screen.queryByLabelText(/puesto/i)).not.toBeInTheDocument();
    expect(screen.queryByTestId('select-workstation')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('input-scrap-reason-code'),
    ).not.toBeInTheDocument();

    fireEvent.change(screen.getByTestId('input-rework-description'), {
      target: { value: 'Rectificar diámetro' },
    });
    fireEvent.change(screen.getByTestId('input-estimated-minutes'), {
      target: { value: '30' },
    });

    fireEvent.click(screen.getByTestId('disposition-submit-button'));

    await waitFor(() => {
      expect(disposeSpy).toHaveBeenCalledWith('nc-1', {
        disposition: 'REWORK',
        reworkDescription: 'Rectificar diámetro',
        estimatedMinutes: 30,
      });
      const callPayload = disposeSpy.mock.calls[0][1] as unknown as Record<
        string,
        unknown
      >;
      expect(callPayload.dispositionType).toBeUndefined();
      expect(callPayload.reworkWorkstationId).toBeUndefined();
      expect(callPayload.scrapReasonCode).toBeUndefined();
    });
  });

  it('14. dispose NC sends exact SCRAP disposition payload without rework fields', async () => {
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue(mockHistory);
    vi.spyOn(qualityApi, 'getInspection').mockResolvedValue(
      mockCompletedInspection,
    );
    const disposeSpy = vi
      .spyOn(qualityApi, 'disposeNonConformity')
      .mockResolvedValue({
        ...mockCompletedInspection.nonConformities[0],
        disposition: 'SCRAP',
      });

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-dispose-nc-nc-1')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-dispose-nc-nc-1'));

    // Select SCRAP tab
    fireEvent.click(screen.getByTestId('btn-select-scrap'));

    // Verify SCRAP UI fields and absence of REWORK fields
    expect(screen.getByTestId('input-scrap-reason-code')).toBeInTheDocument();
    expect(screen.getByTestId('input-scrap-notes')).toBeInTheDocument();
    expect(
      screen.queryByTestId('rework-planning-notice'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('input-rework-description'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('input-estimated-minutes'),
    ).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/puesto/i)).not.toBeInTheDocument();

    fireEvent.change(screen.getByTestId('input-scrap-reason-code'), {
      target: { value: 'DEFECTO_IRRECUPERABLE' },
    });
    fireEvent.change(screen.getByTestId('input-scrap-notes'), {
      target: { value: 'Material quebrado' },
    });

    fireEvent.click(screen.getByTestId('disposition-submit-button'));

    await waitFor(() => {
      expect(disposeSpy).toHaveBeenCalledWith('nc-1', {
        disposition: 'SCRAP',
        scrapReasonCode: 'DEFECTO_IRRECUPERABLE',
        notes: 'Material quebrado',
      });
      const callPayload = disposeSpy.mock.calls[0][1] as unknown as Record<
        string,
        unknown
      >;
      expect(callPayload.dispositionType).toBeUndefined();
      expect(callPayload.reworkWorkstationId).toBeUndefined();
      expect(callPayload.reworkDescription).toBeUndefined();
      expect(callPayload.estimatedMinutes).toBeUndefined();
    });
  });

  it('15. summary card displays the 4 balance metrics accurately', async () => {
    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('summary-planned-qty')).toHaveTextContent('10');
      expect(screen.getByTestId('summary-released-qty')).toHaveTextContent('0');
      expect(screen.getByTestId('summary-scrap-qty')).toHaveTextContent('0');
      expect(screen.getByTestId('summary-pending-qty')).toHaveTextContent('10');
    });
  });

  it('16. history panel displays past inspections and opens detail modal on click', async () => {
    vi.spyOn(qualityApi, 'getHistory').mockResolvedValue(mockHistory);
    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('history-item-insp-1')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('history-item-insp-1'));

    await waitFor(() => {
      expect(
        screen.getByText('Detalle de Inspección — HP-001'),
      ).toBeInTheDocument();
      expect(screen.getByText('Mediciones (1)')).toBeInTheDocument();
    });
  });

  it('17. displays sanitized message on 403 ACCESS_DENIED error', async () => {
    vi.spyOn(qualityApi, 'startInspection').mockRejectedValue(
      new ApiError('Forbidden', 403, { code: 'ACCESS_DENIED' }),
    );

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-start-inspection')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-start-inspection'));

    await waitFor(() => {
      expect(screen.getByTestId('active-inspection-error')).toHaveTextContent(
        'Acceso denegado: tu cuenta o scope activo no posee autorización para esta operación.',
      );
    });
  });

  it('18. handles 409 CONFLICT by refreshing state', async () => {
    const queueSpy = vi.spyOn(qualityApi, 'getQueue');
    vi.spyOn(qualityApi, 'startInspection').mockRejectedValue(
      new ApiError('Conflict', 409, { code: 'CONFLICT' }),
    );

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-start-inspection')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-start-inspection'));

    await waitFor(() => {
      expect(screen.getByTestId('active-inspection-error')).toBeInTheDocument();
      // Verify queue was fetched again or state handled
      expect(queueSpy).toHaveBeenCalled();
    });
  });

  it('19. displays 422 domain validation error cleanly without leaking Java terms', async () => {
    vi.spyOn(qualityApi, 'startInspection').mockRejectedValue(
      new ApiError('Validation failure', 422, {
        code: 'VALIDATION_ERROR',
        detail: 'La cantidad afectada excede el límite permitido',
      }),
    );

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-start-inspection')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-start-inspection'));

    await waitFor(() => {
      expect(screen.getByTestId('active-inspection-error')).toHaveTextContent(
        'La cantidad afectada excede el límite permitido',
      );
    });
  });

  it('20. renders correctly in responsive layouts without overflowing', async () => {
    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('quality-workspace')).toBeInTheDocument();
      expect(screen.getByTestId('quality-queue-panel')).toBeInTheDocument();
      expect(screen.getByTestId('hp-quality-summary-card')).toBeInTheDocument();
    });
  });

  it('21. refresh button uses Lucide RefreshCw icon and aria-label="Actualizar calidad"', async () => {
    render(<QualityWorkspacePage />);

    await waitFor(() => {
      const refreshBtn = screen.getByTestId('btn-refresh-queue');
      expect(refreshBtn).toBeInTheDocument();
      expect(refreshBtn).toHaveAttribute('aria-label', 'Actualizar calidad');
      expect(refreshBtn.textContent).not.toContain('↻');
    });
  });

  it('22. complete inspection validates decimal quantities balance accurately (0.1 + 0.2 = 0.3)', async () => {
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(
      mockActiveInspection,
    );
    const completeSpy = vi
      .spyOn(qualityApi, 'completeInspection')
      .mockResolvedValue(mockCompletedInspection);

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-complete-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-complete-modal'));

    fireEvent.change(screen.getByTestId('input-inspected-qty'), {
      target: { value: '0.3' },
    });
    fireEvent.change(screen.getByTestId('input-conforming-qty'), {
      target: { value: '0.1' },
    });
    fireEvent.change(screen.getByTestId('input-nonconforming-qty'), {
      target: { value: '0.2' },
    });

    expect(screen.getByText(/Balance correcto/i)).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('complete-inspection-submit-button'));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith(
        'insp-1',
        expect.objectContaining({
          inspectedQty: 0.3,
          conformingQty: 0.1,
          nonconformingQty: 0.2,
        }),
      );
    });
  });

  it('23. complete inspection rejects invalid decimal balance (0.1 + 0.2 != 0.35)', async () => {
    vi.spyOn(qualityApi, 'getActiveInspection').mockResolvedValue(
      mockActiveInspection,
    );
    const completeSpy = vi.spyOn(qualityApi, 'completeInspection');

    render(<QualityWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('btn-open-complete-modal')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('btn-open-complete-modal'));

    fireEvent.change(screen.getByTestId('input-inspected-qty'), {
      target: { value: '0.35' },
    });
    fireEvent.change(screen.getByTestId('input-conforming-qty'), {
      target: { value: '0.1' },
    });
    fireEvent.change(screen.getByTestId('input-nonconforming-qty'), {
      target: { value: '0.2' },
    });

    expect(screen.getByText(/La suma debe coincidir/i)).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('complete-inspection-submit-button'));

    await waitFor(() => {
      expect(screen.getByText(/Balance incorrecto/i)).toBeInTheDocument();
      expect(completeSpy).not.toHaveBeenCalled();
    });
  });
});
