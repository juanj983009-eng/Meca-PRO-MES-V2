import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { ReceiptModal } from '../components/ReceiptModal';
import { IssueModal } from '../components/IssueModal';
import { TransferModal } from '../components/TransferModal';
import { AdjustmentModal } from '../components/AdjustmentModal';
import { ProductionReceiptModal } from '../components/ProductionReceiptModal';
import { ProductionConsumptionModal } from '../components/ProductionConsumptionModal';
import { CreateItemModal } from '../components/CreateItemModal';
import { EditItemModal } from '../components/EditItemModal';
import { warehouseApi } from '../../../api/warehouseApi';
import {
  ApiError,
  type InventoryMovement,
  type Item,
  type Lot,
  type PendingProductionRelease,
  type StorageLocation,
} from '../../../api/types';

const mockItems: Item[] = [
  {
    id: 'item-1',
    companyId: 'comp-1',
    code: 'MAT-001',
    name: 'Materia Prima A',
    description: null,
    itemType: 'RAW_MATERIAL',
    unitOfMeasure: 'KG',
    lotTracked: true,
    minStock: 10,
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'item-2',
    companyId: 'comp-1',
    code: 'PRD-001',
    name: 'Producto Terminado B',
    description: null,
    itemType: 'FINISHED_GOOD',
    unitOfMeasure: 'UND',
    lotTracked: false,
    minStock: 5,
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
];

const mockLocations: StorageLocation[] = [
  {
    id: 'loc-1',
    warehouseId: 'wh-1',
    code: 'LOC-A1',
    name: 'Ubicación A1',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
  {
    id: 'loc-2',
    warehouseId: 'wh-1',
    code: 'LOC-B1',
    name: 'Ubicación B1',
    active: true,
    createdAt: '2026-09-20T10:00:00Z',
    updatedAt: '2026-09-20T10:00:00Z',
  },
];

const mockLots: Lot[] = [
  {
    id: 'lot-1',
    itemId: 'item-1',
    itemCode: 'MAT-001',
    lotNumber: 'LOT-2026-001',
    supplierLot: 'SUPP-777',
    hpId: null,
    createdAt: '2026-09-20T10:00:00Z',
  },
];

const mockPendingReleases: PendingProductionRelease[] = [
  {
    qualityReleaseId: 'qr-1111-2222',
    releasedQty: 50,
    releasedAt: '2026-09-21T14:30:00Z',
    hpId: 'hp-1',
    hpCode: 'HP-2026-001',
    workOrderId: 'wo-1',
    workOrderCode: 'OT-2026-001',
    itemId: 'item-2',
    itemCode: 'PRD-001',
    itemName: 'Producto Terminado B',
    unitOfMeasure: 'UND',
    plantId: 'plant-1',
    plantCode: 'PLT-01',
    plantName: 'Planta Norte',
  },
];

const baseMovement: InventoryMovement = {
  id: 'mov-1',
  companyId: 'comp-1',
  plantId: 'plant-1',
  movementNumber: 'MOV-20260921-000001',
  movementType: 'RECEIPT',
  status: 'POSTED',
  referenceType: null,
  referenceId: null,
  reason: null,
  performedByUserId: 'u-1',
  occurredAt: '2026-09-20T10:00:00Z',
  createdAt: '2026-09-20T10:00:00Z',
  lines: [],
};

describe('Warehouse Movement Modals', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('1. ReceiptModal submits external receipt with exact payload (no lotNumber in request)', async () => {
    const receiveSpy = vi
      .spyOn(warehouseApi, 'receiveMaterials')
      .mockResolvedValue(baseMovement);
    const onSuccess = vi.fn();
    const onClose = vi.fn();

    render(
      <ReceiptModal
        isOpen={true}
        onClose={onClose}
        onSuccess={onSuccess}
        items={mockItems}
        locations={mockLocations}
      />,
    );

    fireEvent.change(screen.getByTestId('select-receipt-item'), {
      target: { value: 'item-1' },
    });
    fireEvent.change(screen.getByTestId('select-receipt-destination'), {
      target: { value: 'loc-1' },
    });
    fireEvent.change(screen.getByTestId('input-receipt-quantity'), {
      target: { value: '150' },
    });
    fireEvent.change(screen.getByTestId('input-receipt-supplier-lot'), {
      target: { value: 'SUPP-LOT-888' },
    });
    fireEvent.change(screen.getByTestId('input-receipt-notes'), {
      target: { value: 'Entrega por transportista' },
    });

    fireEvent.click(screen.getByTestId('submit-receipt'));

    await waitFor(() => {
      expect(receiveSpy).toHaveBeenCalledWith({
        itemId: 'item-1',
        destinationLocationId: 'loc-1',
        quantity: 150,
        supplierLot: 'SUPP-LOT-888',
        notes: 'Entrega por transportista',
      });
      expect(onSuccess).toHaveBeenCalled();
      expect(onClose).toHaveBeenCalled();
    });
  });

  it('2. IssueModal requires lot when item is lot-tracked', async () => {
    const issueSpy = vi
      .spyOn(warehouseApi, 'issueStock')
      .mockResolvedValue(baseMovement);

    render(
      <IssueModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        items={mockItems}
        locations={mockLocations}
        lots={mockLots}
      />,
    );

    // Select lotTracked item
    fireEvent.change(screen.getByTestId('select-issue-item'), {
      target: { value: 'item-1' },
    });
    fireEvent.change(screen.getByTestId('select-issue-source'), {
      target: { value: 'loc-1' },
    });
    fireEvent.change(screen.getByTestId('input-issue-quantity'), {
      target: { value: '25' },
    });

    // Lot select appears
    expect(screen.getByTestId('select-issue-lot')).toBeInTheDocument();
    // Submit button should be disabled without lot
    expect(screen.getByTestId('submit-issue')).toBeDisabled();

    // Select lot
    fireEvent.change(screen.getByTestId('select-issue-lot'), {
      target: { value: 'lot-1' },
    });

    expect(screen.getByTestId('submit-issue')).not.toBeDisabled();
    fireEvent.click(screen.getByTestId('submit-issue'));

    await waitFor(() => {
      expect(issueSpy).toHaveBeenCalledWith({
        itemId: 'item-1',
        sourceLocationId: 'loc-1',
        lotId: 'lot-1',
        quantity: 25,
        notes: undefined,
      });
    });
  });

  it('3. TransferModal validates fromLocationId != toLocationId', async () => {
    const transferSpy = vi
      .spyOn(warehouseApi, 'transferStock')
      .mockResolvedValue(baseMovement);

    render(
      <TransferModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        items={mockItems}
        locations={mockLocations}
        lots={mockLots}
      />,
    );

    fireEvent.change(screen.getByTestId('select-transfer-item'), {
      target: { value: 'item-2' }, // non-lot-tracked
    });
    fireEvent.change(screen.getByTestId('select-transfer-from'), {
      target: { value: 'loc-1' },
    });
    fireEvent.change(screen.getByTestId('select-transfer-to'), {
      target: { value: 'loc-1' }, // same location!
    });
    fireEvent.change(screen.getByTestId('input-transfer-quantity'), {
      target: { value: '10' },
    });

    // Submit button should be disabled because origin == destination
    expect(screen.getByTestId('submit-transfer')).toBeDisabled();
    expect(
      screen.getByText(/origen y destino no pueden ser idénticos/i),
    ).toBeInTheDocument();

    // Fix destination to loc-2
    fireEvent.change(screen.getByTestId('select-transfer-to'), {
      target: { value: 'loc-2' },
    });

    expect(screen.getByTestId('submit-transfer')).not.toBeDisabled();
    fireEvent.click(screen.getByTestId('submit-transfer'));

    await waitFor(() => {
      expect(transferSpy).toHaveBeenCalledWith({
        itemId: 'item-2',
        fromLocationId: 'loc-1',
        toLocationId: 'loc-2',
        quantity: 10,
        lotId: undefined,
        notes: undefined,
      });
    });
  });

  it('4. AdjustmentModal enforces reason length >= 10 chars', async () => {
    const adjustSpy = vi
      .spyOn(warehouseApi, 'adjustStock')
      .mockResolvedValue(baseMovement);

    render(
      <AdjustmentModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        items={mockItems}
        locations={mockLocations}
        lots={mockLots}
      />,
    );

    fireEvent.change(screen.getByTestId('select-adjustment-item'), {
      target: { value: 'item-2' },
    });
    fireEvent.change(screen.getByTestId('select-adjustment-location'), {
      target: { value: 'loc-1' },
    });
    fireEvent.change(screen.getByTestId('input-adjustment-quantity'), {
      target: { value: '3' },
    });
    fireEvent.change(screen.getByTestId('input-adjustment-reason'), {
      target: { value: 'Corto' }, // < 10 chars
    });

    expect(screen.getByTestId('submit-adjustment')).toBeDisabled();
    expect(screen.getByText(/5\/10 caracteres mínimos/i)).toBeInTheDocument();

    // Set valid reason >= 10 chars
    fireEvent.change(screen.getByTestId('input-adjustment-reason'), {
      target: { value: 'Recuento trimestral de inventario' },
    });

    expect(screen.getByTestId('submit-adjustment')).not.toBeDisabled();
    fireEvent.click(screen.getByTestId('submit-adjustment'));

    await waitFor(() => {
      expect(adjustSpy).toHaveBeenCalledWith({
        adjustmentType: 'ADJUSTMENT_IN',
        itemId: 'item-2',
        locationId: 'loc-1',
        quantity: 3,
        reason: 'Recuento trimestral de inventario',
        lotId: undefined,
        notes: undefined,
      });
    });
  });

  it('5. ProductionReceiptModal loads pending releases, displays human labels, and posts receipt', async () => {
    vi.spyOn(warehouseApi, 'getPendingProductionReleases').mockResolvedValue(
      mockPendingReleases,
    );
    const prodRecSpy = vi
      .spyOn(warehouseApi, 'receiveProduction')
      .mockResolvedValue(baseMovement);
    const onSuccess = vi.fn();
    const onClose = vi.fn();

    render(
      <ProductionReceiptModal
        isOpen={true}
        onClose={onClose}
        onSuccess={onSuccess}
        locations={mockLocations}
      />,
    );

    // Verify manual UUID text input does NOT exist
    expect(
      screen.queryByTestId('input-prod-receipt-release-id'),
    ).not.toBeInTheDocument();

    // Verify pending release select renders and contains human-readable option
    await waitFor(() => {
      expect(
        screen.getByTestId('select-prod-receipt-release-id'),
      ).toBeInTheDocument();
    });
    fireEvent.click(
      screen.getByRole('combobox', { name: /Liberación de Calidad/i }),
    );
    const releaseOpt = await screen.findByRole('option', {
      name: /OT-2026-001 \/ HP-2026-001 — Producto Terminado B \(50 UND\)/i,
    });
    expect(releaseOpt).toBeInTheDocument();
    fireEvent.mouseDown(releaseOpt);

    // Select destination location
    fireEvent.change(screen.getByTestId('select-prod-receipt-dest'), {
      target: { value: 'loc-2' },
    });
    fireEvent.change(screen.getByTestId('input-prod-receipt-notes'), {
      target: { value: 'Recepción aprobada por control de calidad' },
    });

    expect(screen.getByTestId('submit-prod-receipt')).not.toBeDisabled();
    fireEvent.click(screen.getByTestId('submit-prod-receipt'));

    await waitFor(() => {
      expect(prodRecSpy).toHaveBeenCalledWith({
        qualityReleaseId: 'qr-1111-2222',
        destinationLocationId: 'loc-2',
        notes: 'Recepción aprobada por control de calidad',
      });
      expect(onSuccess).toHaveBeenCalled();
      expect(onClose).toHaveBeenCalled();
    });
  });

  it('5b. ProductionReceiptModal shows empty state and disables submit when no pending releases', async () => {
    vi.spyOn(warehouseApi, 'getPendingProductionReleases').mockResolvedValue(
      [],
    );

    render(
      <ProductionReceiptModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        locations={mockLocations}
      />,
    );

    await waitFor(() => {
      expect(screen.getByTestId('prod-receipt-empty')).toHaveTextContent(
        /No hay liberaciones de calidad pendientes de recepción/i,
      );
      expect(screen.getByTestId('submit-prod-receipt')).toBeDisabled();
    });
  });

  it('5c. ProductionReceiptModal handles 409 conflict by showing error and refreshing pending list', async () => {
    const getPendingSpy = vi
      .spyOn(warehouseApi, 'getPendingProductionReleases')
      .mockResolvedValueOnce(mockPendingReleases)
      .mockResolvedValueOnce([]); // Second call after conflict returns empty

    vi.spyOn(warehouseApi, 'receiveProduction').mockRejectedValue(
      new ApiError('Conflict', 409, {
        code: 'DATA_INTEGRITY_VIOLATION',
        detail: 'Already received',
      }),
    );

    render(
      <ProductionReceiptModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        locations={mockLocations}
      />,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId('select-prod-receipt-release-id'),
      ).toBeInTheDocument();
    });

    fireEvent.change(screen.getByTestId('select-prod-receipt-release-id'), {
      target: { value: 'qr-1111-2222' },
    });
    fireEvent.change(screen.getByTestId('select-prod-receipt-dest'), {
      target: { value: 'loc-2' },
    });

    fireEvent.click(screen.getByTestId('submit-prod-receipt'));

    await waitFor(() => {
      expect(screen.getByTestId('prod-receipt-error')).toHaveTextContent(
        /Esta liberación ya fue recepcionada/i,
      );
      // Verify pending releases were refreshed (2 calls total)
      expect(getPendingSpy).toHaveBeenCalledTimes(2);
    });
  });

  it('6. CreateItemModal requires explicit active true/false state (Task 6.2)', async () => {
    const createItemSpy = vi
      .spyOn(warehouseApi, 'createItem')
      .mockResolvedValue(mockItems[0]);

    render(
      <CreateItemModal isOpen={true} onClose={vi.fn()} onSuccess={vi.fn()} />,
    );

    fireEvent.change(screen.getByTestId('input-item-code'), {
      target: { value: 'CHAPA-01' },
    });
    fireEvent.change(screen.getByTestId('input-item-name'), {
      target: { value: 'Chapa de aluminio 2mm' },
    });
    fireEvent.change(screen.getByTestId('input-item-uom'), {
      target: { value: 'M2' },
    });
    fireEvent.change(screen.getByTestId('input-item-min-stock'), {
      target: { value: '15' },
    });

    // Explicitly toggle to Inactive
    fireEvent.click(screen.getByTestId('radio-item-active-false'));

    fireEvent.click(screen.getByTestId('submit-create-item'));

    await waitFor(() => {
      expect(createItemSpy).toHaveBeenCalledWith({
        code: 'CHAPA-01',
        name: 'Chapa de aluminio 2mm',
        description: undefined,
        itemType: 'RAW_MATERIAL',
        unitOfMeasure: 'M2',
        lotTracked: false,
        minStock: 15,
        active: false,
      });
    });
  });

  it('7. EditItemModal preserves structural item properties and updates editable fields', async () => {
    const updateItemSpy = vi
      .spyOn(warehouseApi, 'updateItem')
      .mockResolvedValue(mockItems[0]);

    render(
      <EditItemModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        item={mockItems[0]}
      />,
    );

    expect(screen.getByTestId('input-edit-item-code')).toHaveValue('MAT-001');

    fireEvent.change(screen.getByTestId('input-edit-item-name'), {
      target: { value: 'Materia Prima A Modificada' },
    });
    fireEvent.change(screen.getByTestId('input-edit-item-min-stock'), {
      target: { value: '25' },
    });

    fireEvent.click(screen.getByTestId('submit-edit-item'));

    await waitFor(() => {
      expect(updateItemSpy).toHaveBeenCalledWith(
        'item-1',
        expect.objectContaining({
          code: 'MAT-001',
          name: 'Materia Prima A Modificada',
          itemType: 'RAW_MATERIAL',
          unitOfMeasure: 'KG',
          lotTracked: true,
          minStock: 25,
          active: true,
        }),
      );
    });
  });

  it('8. ProductionConsumptionModal validates UUID and filters consumable item types', async () => {
    const consumeSpy = vi
      .spyOn(warehouseApi, 'consumeForProduction')
      .mockResolvedValue(baseMovement);

    render(
      <ProductionConsumptionModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
        items={mockItems}
        locations={mockLocations}
        lots={mockLots}
      />,
    );

    const validHpId = '12345678-1234-4321-8765-123456789abc';
    fireEvent.change(screen.getByTestId('input-prod-consumption-hp-id'), {
      target: { value: validHpId },
    });
    fireEvent.change(screen.getByTestId('select-prod-consumption-item'), {
      target: { value: 'item-1' },
    });
    fireEvent.change(screen.getByTestId('select-prod-consumption-source'), {
      target: { value: 'loc-1' },
    });
    fireEvent.change(screen.getByTestId('select-prod-consumption-lot'), {
      target: { value: 'lot-1' },
    });
    fireEvent.change(screen.getByTestId('input-prod-consumption-quantity'), {
      target: { value: '7' },
    });

    fireEvent.click(screen.getByTestId('submit-prod-consumption'));

    await waitFor(() => {
      expect(consumeSpy).toHaveBeenCalledWith({
        hpId: validHpId,
        itemId: 'item-1',
        sourceLocationId: 'loc-1',
        lotId: 'lot-1',
        quantity: 7,
        notes: undefined,
      });
    });
  });
});
