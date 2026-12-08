import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { WarehouseWorkspacePage } from '../pages/WarehouseWorkspacePage';
import { warehouseApi } from '../../../api/warehouseApi';
import { organizationApi } from '../../../api/organization';
import * as useAuthModule from '../../../context/useAuth';
import type { AuthContextType } from '../../../context/authContextDef';
import type {
  InventoryMovement,
  Item,
  Lot,
  Plant,
  StockBalance,
  StorageLocation,
  User,
  Warehouse,
} from '../../../api/types';

const mockItems: Item[] = [
  {
    id: 'item-1',
    companyId: 'comp-1',
    code: 'MAT-ACERO-1018',
    name: 'Barra Acero 1018',
    description: 'Barra cilíndrica 1 pulgada',
    itemType: 'RAW_MATERIAL',
    unitOfMeasure: 'KG',
    lotTracked: true,
    minStock: 50,
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'item-2',
    companyId: 'comp-1',
    code: 'PRD-EJE-001',
    name: 'Eje Mecanizado Final',
    description: 'Eje para reductor',
    itemType: 'FINISHED_GOOD',
    unitOfMeasure: 'UND',
    lotTracked: true,
    minStock: 20,
    active: true,
    createdAt: '2026-09-20T11:00:00Z',
    updatedAt: '2026-09-20T11:00:00Z',
  },
];

const mockWarehouses: Warehouse[] = [
  {
    id: 'wh-1',
    plantId: 'plant-1',
    code: 'ALM-MP-01',
    name: 'Almacén Materias Primas',
    warehouseType: 'RAW_MATERIALS',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'wh-2',
    plantId: 'plant-1',
    code: 'ALM-PT-01',
    name: 'Almacén Productos Terminados',
    warehouseType: 'FINISHED_GOODS',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
];

const mockLocations: StorageLocation[] = [
  {
    id: 'loc-1',
    warehouseId: 'wh-1',
    code: 'EST-A1',
    name: 'Estantería A Nivel 1',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'loc-2',
    warehouseId: 'wh-2',
    code: 'PAL-B2',
    name: 'Palet B2',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
];

const mockStock: StockBalance[] = [
  {
    id: 'bal-1',
    itemId: 'item-1',
    itemCode: 'MAT-ACERO-1018',
    itemName: 'Barra Acero 1018',
    storageLocationId: 'loc-1',
    storageLocationCode: 'EST-A1',
    warehouseId: 'wh-1',
    warehouseCode: 'ALM-MP-01',
    lotId: 'lot-1',
    lotNumber: 'LOT-AC-001',
    quantity: 120,
    availableQty: 120,
    lowStock: false,
  },
  {
    id: 'bal-2',
    itemId: 'item-2',
    itemCode: 'PRD-EJE-001',
    itemName: 'Eje Mecanizado Final',
    storageLocationId: 'loc-2',
    storageLocationCode: 'PAL-B2',
    warehouseId: 'wh-2',
    warehouseCode: 'ALM-PT-01',
    lotId: 'lot-2',
    lotNumber: 'LOT-EJE-002',
    quantity: 5,
    availableQty: 5,
    lowStock: true, // under minStock: 20
  },
];

const mockLots: Lot[] = [
  {
    id: 'lot-1',
    itemId: 'item-1',
    itemCode: 'MAT-ACERO-1018',
    lotNumber: 'LOT-AC-001',
    supplierLot: 'SUPP-ACERO-99',
    hpId: null,
    createdAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'lot-2',
    itemId: 'item-2',
    itemCode: 'PRD-EJE-001',
    lotNumber: 'LOT-EJE-002',
    supplierLot: null,
    hpId: 'hp-12345',
    createdAt: '2026-09-20T11:00:00Z',
  },
];

const mockMovements: InventoryMovement[] = [
  {
    id: 'mov-1',
    companyId: 'comp-1',
    plantId: 'plant-1',
    movementNumber: 'MOV-20260921-000001',
    movementType: 'RECEIPT',
    status: 'POSTED',
    referenceType: 'OC',
    referenceId: '12345',
    reason: 'Recepción de proveedor inicial',
    performedByUserId: 'u-1',
    occurredAt: '2026-09-20T10:00:00Z',
    createdAt: '2026-09-20T10:00:00Z',
    lines: [
      {
        id: 'line-1',
        movementId: 'mov-1',
        lineNumber: 1,
        itemId: 'item-1',
        itemCode: 'MAT-ACERO-1018',
        itemName: 'Barra Acero 1018',
        lotId: 'lot-1',
        lotNumber: 'LOT-AC-001',
        fromLocationId: null,
        fromLocationCode: null,
        toLocationId: 'loc-1',
        toLocationCode: 'EST-A1',
        quantity: 120,
        createdAt: '2026-09-20T10:00:00Z',
      },
    ],
  },
];

const mockPlants: Plant[] = [
  {
    id: 'plant-1',
    companyId: 'comp-1',
    code: 'PL-01',
    name: 'Planta Principal',
    status: 'ACTIVA',
  },
];

function createMockAuth(
  overrides: Partial<AuthContextType> = {},
): AuthContextType {
  const defaultUser: User = {
    id: 'u-almacen',
    username: 'almacen.user',
    workerName: 'Jefe Almacén',
    roles: ['ALMACEN'],
    permissions: [
      'ALMACEN_VER',
      'ALMACEN_RECIBIR',
      'ALMACEN_DESPACHAR',
      'ALMACEN_TRANSFERIR',
      'ALMACEN_AJUSTAR',
      'ITEM_GESTIONAR',
      'ALMACEN_GESTIONAR',
    ],
    scopes: [
      {
        id: 'sc-1',
        scopeType: 'COMPANY',
        companyId: 'comp-1',
        plantId: null,
        areaId: null,
      },
    ],
  };

  const user = overrides.user !== undefined ? overrides.user : defaultUser;
  const roles = overrides.roles ?? (user ? user.roles : ['ALMACEN']);
  const permissions =
    overrides.permissions ??
    (user
      ? user.permissions
      : [
          'ALMACEN_VER',
          'ALMACEN_RECIBIR',
          'ALMACEN_DESPACHAR',
          'ALMACEN_TRANSFERIR',
          'ALMACEN_AJUSTAR',
          'ITEM_GESTIONAR',
          'ALMACEN_GESTIONAR',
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

describe('WarehouseWorkspacePage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(createMockAuth());
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue(mockItems);
    vi.spyOn(warehouseApi, 'getWarehouses').mockResolvedValue(mockWarehouses);
    vi.spyOn(warehouseApi, 'getLocations').mockResolvedValue(mockLocations);
    vi.spyOn(warehouseApi, 'getStock').mockResolvedValue(mockStock);
    vi.spyOn(warehouseApi, 'getLots').mockResolvedValue(mockLots);
    vi.spyOn(warehouseApi, 'getMovements').mockResolvedValue(mockMovements);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue(mockPlants);
  });

  it('1. Renders warehouse header, title, and overview metrics', async () => {
    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('warehouse-header')).toBeInTheDocument();
      expect(screen.getByText(/Almacén e Inventario/i)).toBeInTheDocument();
      expect(screen.getByTestId('kpi-card-items')).toBeInTheDocument();
      expect(screen.getByTestId('kpi-card-low-stock')).toBeInTheDocument();
    });

    // Check low stock count badge in subnav
    expect(screen.getByTestId('nav-low-stock-badge')).toHaveTextContent(
      '1 bajo mín.',
    );
  });

  it('2. Navigates between subnav tabs and displays correct tab views', async () => {
    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-content-overview')).toBeInTheDocument();
    });

    // Navigate to Stock
    fireEvent.click(screen.getByTestId('tab-warehouse-stock'));
    expect(screen.getByTestId('tab-content-stock')).toBeInTheDocument();
    expect(screen.getByText('Barra Acero 1018')).toBeInTheDocument();
    expect(screen.getByText('Eje Mecanizado Final')).toBeInTheDocument();
    expect(screen.getByTestId('stock-low-badge')).toHaveTextContent(
      'Stock bajo',
    );

    // Filter only low stock
    fireEvent.click(screen.getByTestId('checkbox-low-stock'));
    expect(screen.getByText('Eje Mecanizado Final')).toBeInTheDocument();
    expect(screen.queryByText('Barra Acero 1018')).not.toBeInTheDocument();

    // Navigate to Items
    fireEvent.click(screen.getByTestId('tab-warehouse-items'));
    expect(screen.getByTestId('tab-content-items')).toBeInTheDocument();
    expect(screen.getByTestId('item-row-MAT-ACERO-1018')).toHaveTextContent(
      'Materia Prima',
    );
    expect(screen.getByTestId('item-row-PRD-EJE-001')).toHaveTextContent(
      'Producto Terminado',
    );

    // Navigate to Warehouses
    fireEvent.click(screen.getByTestId('tab-warehouse-warehouses'));
    expect(screen.getByTestId('tab-content-warehouses')).toBeInTheDocument();
    expect(screen.getByText('ALM-MP-01')).toBeInTheDocument();
    expect(screen.getByText('EST-A1')).toBeInTheDocument();

    // Navigate to Lots
    fireEvent.click(screen.getByTestId('tab-warehouse-lots'));
    expect(screen.getByTestId('tab-content-lots')).toBeInTheDocument();
    expect(screen.getByText('LOT-AC-001')).toBeInTheDocument();
    expect(screen.getByText('LOT-EJE-002')).toBeInTheDocument();
    expect(screen.getByText('Externo')).toBeInTheDocument();
    expect(screen.getByText('Producción')).toBeInTheDocument();

    // Navigate to Movements
    fireEvent.click(screen.getByTestId('tab-warehouse-movements'));
    expect(screen.getByTestId('tab-content-movements')).toBeInTheDocument();
    expect(
      screen.getByTestId('movement-row-MOV-20260921-000001'),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId('movement-row-MOV-20260921-000001'),
    ).toHaveTextContent('Recepción Externa');
  });

  it('3. Opens Movement Detail Modal when clicking Ver Detalle', async () => {
    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-warehouse-movements')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByTestId('tab-warehouse-movements'));

    const detailBtn = screen.getByTestId('btn-view-detail-MOV-20260921-000001');
    fireEvent.click(detailBtn);

    await waitFor(() => {
      expect(screen.getByTestId('movement-detail-modal')).toBeInTheDocument();
      expect(
        screen.getByText(/Detalle de Movimiento MOV-20260921-000001/i),
      ).toBeInTheDocument();
      expect(screen.getByTestId('movement-line-1')).toBeInTheDocument();
    });
  });

  it('4. Rejects AREA-only user and renders explanation banner', async () => {
    const areaOnlyUser: User = {
      id: 'u-op',
      username: 'operario.torno',
      workerName: 'Juan Mecanizado',
      roles: ['OPERARIO'],
      permissions: ['ALMACEN_VER'],
      scopes: [
        {
          id: 'sc-area',
          scopeType: 'AREA',
          companyId: null,
          plantId: 'plant-1',
          areaId: 'area-mec',
        },
      ],
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({ user: areaOnlyUser }),
    );

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('warehouse-area-denied')).toBeInTheDocument();
      expect(
        screen.getByText(/Acceso Restringido en Scope de Área/i),
      ).toBeInTheDocument();
      expect(screen.getByText(/Planta o Compañía/i)).toBeInTheDocument();
    });
  });

  it('5. Read-only user (ALMACEN_VER only) cannot see mutation action buttons', async () => {
    const readOnlyUser: User = {
      id: 'u-auditor',
      username: 'auditor.externo',
      workerName: 'Auditor Calidad y Almacén',
      roles: ['AUDITOR'],
      permissions: ['ALMACEN_VER'],
      scopes: [
        {
          id: 'sc-comp',
          scopeType: 'COMPANY',
          companyId: 'comp-1',
          plantId: null,
          areaId: null,
        },
      ],
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({ user: readOnlyUser }),
    );

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('warehouse-header')).toBeInTheDocument();
    });

    // Verification: Mutation buttons are NOT present
    expect(screen.queryByTestId('btn-open-receipt')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-issue')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-transfer')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-adjustment')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-open-prod-receipt'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-open-prod-consumption'),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('btn-open-create-item'),
    ).not.toBeInTheDocument();
  });

  it('6. Admin user without warehouse operational permissions sees master data buttons but not movement buttons', async () => {
    const adminUser: User = {
      id: 'u-admin',
      username: 'admin.general',
      workerName: 'Administrador General',
      roles: ['ADMINISTRADOR'],
      permissions: ['ALMACEN_VER', 'ITEM_GESTIONAR', 'ALMACEN_GESTIONAR'],
      scopes: [
        {
          id: 'sc-comp',
          scopeType: 'COMPANY',
          companyId: 'comp-1',
          plantId: null,
          areaId: null,
        },
      ],
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({ user: adminUser }),
    );

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('warehouse-header')).toBeInTheDocument();
    });

    // Master data buttons present
    expect(screen.getByTestId('btn-open-create-item')).toBeInTheDocument();
    expect(screen.getByTestId('btn-open-create-warehouse')).toBeInTheDocument();
    expect(screen.getByTestId('btn-open-create-location')).toBeInTheDocument();

    // Operational stock movement buttons NOT present
    expect(screen.queryByTestId('btn-open-receipt')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-issue')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-transfer')).not.toBeInTheDocument();
    expect(screen.queryByTestId('btn-open-adjustment')).not.toBeInTheDocument();
  });

  it('7. ADMINISTRADOR with AREA-only scope and warehouse permissions is strictly denied in frontend', async () => {
    const adminAreaOnly: User = {
      id: 'u-admin-area',
      username: 'admin.area',
      workerName: 'Admin Area Local',
      roles: ['ADMINISTRADOR'],
      permissions: [
        'ALMACEN_VER',
        'ITEM_GESTIONAR',
        'ALMACEN_GESTIONAR',
        'ALMACEN_RECIBIR',
      ],
      scopes: [
        {
          id: 'sc-area-only',
          scopeType: 'AREA',
          companyId: null,
          plantId: 'plant-1',
          areaId: 'area-1',
        },
      ],
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({ user: adminAreaOnly }),
    );

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('warehouse-area-denied')).toBeInTheDocument();
      expect(
        screen.getByText(/Acceso Restringido en Scope de Área/i),
      ).toBeInTheDocument();
    });

    // Ensure no warehouse header or tables are rendered
    expect(screen.queryByTestId('warehouse-header')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('tab-content-overview'),
    ).not.toBeInTheDocument();
  });

  it('8. EditItemModal allows editing code, name, description, minStock, active and blocks itemType, unitOfMeasure, lotTracked', async () => {
    const managerUser: User = {
      id: 'u-mgr',
      username: 'jefe.almacen',
      workerName: 'Jefe Almacén',
      roles: ['ALMACEN'],
      permissions: ['ALMACEN_VER', 'ITEM_GESTIONAR'],
      scopes: [
        {
          id: 'sc-plant',
          scopeType: 'PLANT',
          companyId: 'comp-1',
          plantId: 'plant-1',
          areaId: null,
        },
      ],
    };

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue(
      createMockAuth({ user: managerUser }),
    );

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-warehouse-items')).toBeInTheDocument();
    });

    // Go to Items tab
    fireEvent.click(screen.getByTestId('tab-warehouse-items'));
    expect(screen.getByTestId('tab-content-items')).toBeInTheDocument();

    // Open Edit modal for first item
    const editBtn = screen.getByTestId('btn-edit-item-MAT-ACERO-1018');
    fireEvent.click(editBtn);

    await waitFor(() => {
      expect(screen.getByTestId('input-edit-item-code')).toBeInTheDocument();
    });

    // Editable fields: code, name, description, minStock, active
    const codeInput = screen.getByTestId('input-edit-item-code');
    const nameInput = screen.getByTestId('input-edit-item-name');
    const descInput = screen.getByTestId('input-edit-item-description');
    const minStockInput = screen.getByTestId('input-edit-item-min-stock');
    const activeTrueRadio = screen.getByTestId('radio-edit-item-active-true');

    expect(codeInput).not.toBeDisabled();
    expect(nameInput).not.toBeDisabled();
    expect(descInput).not.toBeDisabled();
    expect(minStockInput).not.toBeDisabled();
    expect(activeTrueRadio).not.toBeDisabled();

    // Locked/Immutable fields: unitOfMeasure, lotTracked
    const uomInput = screen.getByTestId('input-edit-item-uom-locked');
    const lotTrackedInput = screen.getByTestId(
      'input-edit-item-lot-tracked-locked',
    );

    expect(uomInput).toBeDisabled();
    expect(lotTrackedInput).toBeDisabled();
  });

  it('9. Final Contract Audit: lot origin strictly derived from hpId, no isProductionLot, and low-stock badge', async () => {
    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('tab-warehouse-lots')).toBeInTheDocument();
    });

    // 1. Lots origin check
    fireEvent.click(screen.getByTestId('tab-warehouse-lots'));
    expect(screen.getByTestId('tab-content-lots')).toBeInTheDocument();

    const rowExt = screen.getByTestId('lot-row-LOT-AC-001');
    const rowProd = screen.getByTestId('lot-row-LOT-EJE-002');

    // hpId == null -> Externo
    expect(rowExt).toHaveTextContent('Externo');
    expect(
      rowExt.querySelector('.meca-badge-movement-receipt'),
    ).toBeInTheDocument();

    // hpId != null -> Producción
    expect(rowProd).toHaveTextContent('Producción');
    expect(
      rowProd.querySelector('.meca-badge-movement-production'),
    ).toBeInTheDocument();

    // Verify mock lot objects strictly do not require or have isProductionLot
    mockLots.forEach((l) => {
      expect(
        (l as unknown as Record<string, unknown>).isProductionLot,
      ).toBeUndefined();
      expect('isProductionLot' in l).toBe(false);
    });

    // 2. Low-stock badge check in StockTab
    fireEvent.click(screen.getByTestId('tab-warehouse-stock'));
    expect(screen.getByTestId('tab-content-stock')).toBeInTheDocument();

    const lowBadge = screen.getByTestId('stock-low-badge');
    expect(lowBadge).toHaveTextContent('Stock bajo');
    expect(lowBadge).toHaveClass('meca-badge-warning');
  });

  it('muestra ceros reales cuando la carga es exitosa con listas vacías', async () => {
    window.history.replaceState({}, '', '/warehouse');
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue([]);
    vi.spyOn(warehouseApi, 'getWarehouses').mockResolvedValue([]);
    vi.spyOn(warehouseApi, 'getLocations').mockResolvedValue([]);
    vi.spyOn(warehouseApi, 'getStock').mockResolvedValue([]);
    vi.spyOn(warehouseApi, 'getLots').mockResolvedValue([]);
    vi.spyOn(warehouseApi, 'getMovements').mockResolvedValue([]);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([]);

    render(<WarehouseWorkspacePage />);

    await waitFor(() => {
      expect(screen.getByTestId('kpi-card-low-stock')).toHaveTextContent(
        'Todas las existencias están sobre el mínimo',
      );
    });
    expect(screen.getByTestId('kpi-card-items')).toHaveTextContent('0');
    expect(
      screen.queryByTestId('warehouse-error-banner'),
    ).not.toBeInTheDocument();
  });

  it('sanitiza Failed to fetch, oculta ceros falsos y permite Reintentar ante error total de red', async () => {
    window.history.replaceState({}, '', '/warehouse');
    const networkErr = new TypeError('Failed to fetch');
    const getItemsSpy = vi
      .spyOn(warehouseApi, 'getItems')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockItems);
    vi.spyOn(warehouseApi, 'getWarehouses')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockWarehouses);
    vi.spyOn(warehouseApi, 'getLocations')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockLocations);
    vi.spyOn(warehouseApi, 'getStock')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockStock);
    vi.spyOn(warehouseApi, 'getLots')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockLots);
    vi.spyOn(warehouseApi, 'getMovements')
      .mockRejectedValueOnce(networkErr)
      .mockResolvedValueOnce(mockMovements);
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([] as Plant[]);

    render(<WarehouseWorkspacePage />);

    const banner = await screen.findByTestId('warehouse-error-banner');
    expect(banner).toHaveTextContent(
      'No se pudieron cargar los datos de Almacén',
    );
    expect(banner).toHaveTextContent('No se pudo conectar con el servidor');
    expect(screen.queryByText(/Failed to fetch/i)).not.toBeInTheDocument();

    // No debe mostrar ceros falsos ni el mensaje positivo de stock mínimo
    expect(screen.getByTestId('kpi-card-items')).toHaveTextContent('—');
    expect(screen.getByTestId('kpi-card-low-stock')).toHaveTextContent(
      'Dato no disponible',
    );
    expect(
      screen.queryByText('Todas las existencias están sobre el mínimo'),
    ).not.toBeInTheDocument();

    // Reintentar recupera los datos reales
    fireEvent.click(screen.getByTestId('warehouse-retry-btn'));
    await waitFor(() => {
      expect(getItemsSpy).toHaveBeenCalledTimes(2);
      expect(screen.getByTestId('kpi-card-items')).toHaveTextContent('2');
    });
    expect(
      screen.queryByTestId('warehouse-error-banner'),
    ).not.toBeInTheDocument();
  });

  it('conserva datos válidos en carga parcial e indica qué consultas fallaron', async () => {
    window.history.replaceState({}, '', '/warehouse');
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue(mockItems);
    vi.spyOn(warehouseApi, 'getWarehouses').mockResolvedValue(mockWarehouses);
    vi.spyOn(warehouseApi, 'getLocations').mockResolvedValue(mockLocations);
    vi.spyOn(warehouseApi, 'getStock').mockRejectedValue(
      new TypeError('Failed to fetch'),
    );
    vi.spyOn(warehouseApi, 'getLots').mockResolvedValue(mockLots);
    vi.spyOn(warehouseApi, 'getMovements').mockRejectedValue(
      new TypeError('Failed to fetch'),
    );
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([] as Plant[]);

    render(<WarehouseWorkspacePage />);

    const banner = await screen.findByTestId('warehouse-error-banner');
    expect(banner).toHaveTextContent('Carga parcial de Almacén');
    expect(banner).toHaveTextContent('Existencias');
    expect(banner).toHaveTextContent('Movimientos');

    // Datos válidos conservados
    expect(screen.getByTestId('kpi-card-items')).toHaveTextContent('2');
    expect(screen.getByTestId('kpi-card-warehouses')).toHaveTextContent('2');
    // Datos fallidos marcados como no disponibles
    expect(screen.getByTestId('kpi-card-low-stock')).toHaveTextContent('—');
    expect(screen.getByTestId('kpi-card-movements')).toHaveTextContent('—');
  });

  it('abre y cierra los tres modales de creación con Cancelar y Escape manteniendo accesibilidad', async () => {
    window.history.replaceState({}, '', '/warehouse');
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([
      {
        id: 'plant-1',
        companyId: 'comp-1',
        code: 'PLT-01',
        name: 'Planta Principal',
        status: 'ACTIVA',
      },
    ]);

    render(<WarehouseWorkspacePage />);

    const openItemBtn = await screen.findByTestId('btn-open-create-item');
    fireEvent.click(openItemBtn);
    const itemDialog = screen.getByRole('dialog');
    expect(itemDialog).toHaveAttribute('aria-modal', 'true');
    expect(itemDialog).toHaveTextContent('Nuevo artículo');
    fireEvent.click(screen.getByTestId('cancel-create-item'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    const openWhBtn = screen.getByTestId('btn-open-create-warehouse');
    fireEvent.click(openWhBtn);
    const whDialog = screen.getByRole('dialog');
    expect(whDialog).toHaveAttribute('aria-modal', 'true');
    expect(whDialog).toHaveTextContent('Nuevo almacén');
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    const openLocBtn = screen.getByTestId('btn-open-create-location');
    fireEvent.click(openLocBtn);
    const locDialog = screen.getByRole('dialog');
    expect(locDialog).toHaveAttribute('aria-modal', 'true');
    expect(locDialog).toHaveTextContent('Nueva ubicación');
    fireEvent.click(screen.getByLabelText('Cerrar modal'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('valida campos obligatorios y muestra errores de API en los tres modales de creación', async () => {
    window.history.replaceState({}, '', '/warehouse');
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([
      {
        id: 'plant-1',
        companyId: 'comp-1',
        code: 'PLT-01',
        name: 'Planta Principal',
        status: 'ACTIVA',
      },
    ]);
    vi.spyOn(warehouseApi, 'createItem').mockRejectedValue(
      new Error('Código de artículo duplicado'),
    );
    vi.spyOn(warehouseApi, 'createWarehouse').mockRejectedValue(
      new Error('Código de almacén duplicado'),
    );
    vi.spyOn(warehouseApi, 'createLocation').mockRejectedValue(
      new Error('Código de ubicación duplicado'),
    );

    render(<WarehouseWorkspacePage />);

    // 1) Nuevo artículo: validación local y error de API
    fireEvent.click(await screen.findByTestId('btn-open-create-item'));
    fireEvent.click(screen.getByTestId('submit-create-item'));
    expect(screen.getByTestId('create-item-error')).toHaveTextContent(
      'El código del artículo es obligatorio.',
    );
    fireEvent.change(screen.getByTestId('input-item-code'), {
      target: { value: 'MAT-999' },
    });
    fireEvent.change(screen.getByTestId('input-item-name'), {
      target: { value: 'Tornillo M8' },
    });
    fireEvent.click(screen.getByTestId('submit-create-item'));
    expect(await screen.findByTestId('create-item-error')).toHaveTextContent(
      'Código de artículo duplicado',
    );
    fireEvent.click(screen.getByTestId('cancel-create-item'));

    // 2) Nuevo almacén: validación local y error de API
    fireEvent.click(screen.getByTestId('btn-open-create-warehouse'));
    fireEvent.click(screen.getByTestId('submit-create-warehouse'));
    expect(screen.getByTestId('create-warehouse-error')).toHaveTextContent(
      'El código del almacén es obligatorio.',
    );
    fireEvent.change(screen.getByTestId('input-warehouse-code'), {
      target: { value: 'ALM-99' },
    });
    fireEvent.change(screen.getByTestId('input-warehouse-name'), {
      target: { value: 'Almacén Temporal' },
    });
    fireEvent.click(screen.getByTestId('submit-create-warehouse'));
    expect(
      await screen.findByTestId('create-warehouse-error'),
    ).toHaveTextContent('Código de almacén duplicado');
    fireEvent.click(screen.getByTestId('cancel-create-warehouse'));

    // 3) Nueva ubicación: validación local y error de API
    fireEvent.click(screen.getByTestId('btn-open-create-location'));
    fireEvent.click(screen.getByTestId('submit-create-location'));
    expect(screen.getByTestId('create-location-error')).toHaveTextContent(
      'El código de la ubicación es obligatorio.',
    );
    fireEvent.change(screen.getByTestId('input-location-code'), {
      target: { value: 'LOC-99' },
    });
    fireEvent.change(screen.getByTestId('input-location-name'), {
      target: { value: 'Estante Temporal' },
    });
    fireEvent.click(screen.getByTestId('submit-create-location'));
    expect(
      await screen.findByTestId('create-location-error'),
    ).toHaveTextContent('Código de ubicación duplicado');
  });
});
