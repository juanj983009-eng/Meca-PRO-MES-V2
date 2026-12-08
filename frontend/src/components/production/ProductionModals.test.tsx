import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { CreateWorkOrderModal } from './CreateWorkOrderModal';
import { EditWorkOrderModal } from './EditWorkOrderModal';
import { CreateHpModal } from './CreateHpModal';
import { ChangePriorityModal } from './ChangePriorityModal';
import { CreateOperationModal } from './CreateOperationModal';
import { productionApi } from '../../api/productionApi';
import { warehouseApi } from '../../api/warehouseApi';
import { organizationApi } from '../../api/organization';
import type {
  CapabilitySummaryDto,
  CustomerDto,
  HpResponse,
  Item,
  Plant,
  WorkOrderResponse,
} from '../../api/types';

const mockPlant: Plant = {
  id: 'plant-uuid-1',
  companyId: 'company-uuid-1',
  code: 'PL-01',
  name: 'Planta Principal',
  status: 'ACTIVA',
};

const mockCustomer: CustomerDto = {
  id: 'cust-uuid-1',
  companyId: 'company-uuid-1',
  code: 'CLI-01',
  name: 'Cliente Industrial',
  taxId: '20100000001',
  status: 'ACTIVO',
  createdAt: '2026-09-18T08:00:00Z',
  updatedAt: '2026-09-18T08:00:00Z',
  version: 0,
};

const mockCapabilities: CapabilitySummaryDto[] = [
  { id: 'cap-uuid-1', code: 'TORNO_CNC', name: 'Torneado CNC' },
  { id: 'cap-uuid-2', code: 'FRESADO_CNC', name: 'Fresado CNC' },
  { id: 'cap-uuid-3', code: 'RECTIFICADO', name: 'Rectificado Cilíndrico' },
];

const mockItem: Item = {
  id: 'item-uuid-1',
  companyId: 'company-uuid-1',
  code: 'ITM-001',
  name: 'Eje Mecanizado',
  description: 'Eje 50mm',
  itemType: 'FINISHED_GOOD',
  unitOfMeasure: 'UND',
  lotTracked: true,
  minStock: 5,
  active: true,
  createdAt: '2026-09-18T08:00:00Z',
  updatedAt: '2026-09-18T08:00:00Z',
};

const baseWorkOrder: WorkOrderResponse = {
  id: 'wo-uuid-1',
  code: 'OT-100',
  origin: 'CUSTOMER',
  customerReference: 'OC-1234',
  description: 'Descripción base',
  requestedQty: 50,
  unitOfMeasure: 'UND',
  receivedAt: null,
  requiredDate: '2026-10-01',
  status: 'DRAFT',
  cancellationReason: null,
  cancelledAt: null,
  plant: { id: mockPlant.id, code: mockPlant.code, name: mockPlant.name },
  customer: {
    id: mockCustomer.id,
    code: mockCustomer.code,
    name: mockCustomer.name,
  },
  createdAt: '2026-09-18T08:00:00Z',
  updatedAt: '2026-09-18T08:00:00Z',
  version: 0,
};

const baseHp: HpResponse = {
  id: 'hp-uuid-1',
  workOrderId: baseWorkOrder.id,
  code: 'HP-001',
  sequenceInOrder: 1,
  plannedQty: 25,
  unitOfMeasure: 'UND',
  priority: 'NORMAL',
  priorityReason: null,
  priorityChangedAt: null,
  priorityChangedBy: null,
  status: 'DRAFT',
  description: 'Lote de prueba',
  cancellationReason: null,
  cancelledAt: null,
  createdAt: '2026-09-18T08:00:00Z',
  updatedAt: '2026-09-18T08:00:00Z',
  version: 0,
};

describe('Production Forms and Modals (Phase 3 Contracts)', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(organizationApi, 'getPlants').mockResolvedValue([mockPlant]);
    vi.spyOn(productionApi, 'getCustomersByCompany').mockResolvedValue([
      mockCustomer,
    ]);
    vi.spyOn(productionApi, 'getCapabilities').mockResolvedValue(
      mockCapabilities,
    );
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue([mockItem]);
  });

  it('9, 10, 11, 12. Create WorkOrder loads items from warehouse catalog, selects item, and submits with real itemId', async () => {
    const createWoSpy = vi
      .spyOn(productionApi, 'createWorkOrder')
      .mockResolvedValue(baseWorkOrder);
    const onSuccess = vi.fn();
    const onClose = vi.fn();

    render(
      <CreateWorkOrderModal
        isOpen={true}
        onClose={onClose}
        onSuccess={onSuccess}
      />,
    );

    await waitFor(() => {
      expect(screen.getByTestId('input-wo-code')).toBeInTheDocument();
      expect(screen.getByTestId('select-item')).toBeInTheDocument();
      expect(screen.getByTestId('select-customer')).toBeInTheDocument();
    });

    // Check item loaded
    expect(screen.getByText(/ITM-001 — Eje Mecanizado/i)).toBeInTheDocument();

    // Open customer MecaSelect and verify loaded option
    fireEvent.click(screen.getByRole('combobox', { name: /Cliente/i }));
    const customerOption = await screen.findByRole('option', {
      name: /CLI-01 — Cliente Industrial/i,
    });
    expect(customerOption).toBeInTheDocument();
    fireEvent.mouseDown(customerOption);

    // Fill form
    fireEvent.change(screen.getByTestId('input-wo-code'), {
      target: { value: 'OT-2026-001' },
    });
    fireEvent.change(screen.getByTestId('input-wo-description'), {
      target: { value: 'Fabricación de 50 ejes' },
    });
    fireEvent.change(screen.getByTestId('input-wo-requested-qty'), {
      target: { value: '50' },
    });

    // Verify submit button is enabled
    const submitBtn = screen.getByTestId('submit-create-wo');
    expect(submitBtn).not.toBeDisabled();

    // Submit
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(createWoSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          plantId: 'plant-uuid-1',
          itemId: 'item-uuid-1',
          code: 'OT-2026-001',
          requestedQty: 50,
          unitOfMeasure: 'UND',
        }),
      );
      expect(onSuccess).toHaveBeenCalledWith(baseWorkOrder);
      expect(onClose).toHaveBeenCalled();
    });
  });

  it('13. Create WorkOrder disables submit button when no item is available in catalog', async () => {
    vi.spyOn(warehouseApi, 'getItems').mockResolvedValue([]);

    render(
      <CreateWorkOrderModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
      />,
    );

    await waitFor(() => {
      expect(screen.getByTestId('input-wo-code')).toBeInTheDocument();
    });

    const submitBtn = screen.getByTestId('submit-create-wo');
    expect(submitBtn).toBeDisabled();
    expect(
      screen.getByText(/Debe existir al menos un artículo activo/i),
    ).toBeInTheDocument();
  });

  it('13b. Create WorkOrder validates CUSTOMER requires customer and INTERNAL allows creating without customer', async () => {
    const createWoSpy = vi
      .spyOn(productionApi, 'createWorkOrder')
      .mockResolvedValue({
        ...baseWorkOrder,
        origin: 'INTERNAL',
        customer: null,
      });

    render(
      <CreateWorkOrderModal
        isOpen={true}
        onClose={vi.fn()}
        onSuccess={vi.fn()}
      />,
    );

    await waitFor(() => {
      expect(screen.getByTestId('select-item')).toHaveValue('item-uuid-1');
    });

    fireEvent.change(screen.getByTestId('input-wo-code'), {
      target: { value: 'OT-INT-01' },
    });
    fireEvent.change(screen.getByTestId('input-wo-description'), {
      target: { value: 'Reposición interna de stock' },
    });
    fireEvent.change(screen.getByTestId('input-wo-requested-qty'), {
      target: { value: '25' },
    });

    // Under CUSTOMER origin, omitting customer shows validation error
    fireEvent.submit(
      screen.getByTestId('input-wo-code').closest('form') as HTMLFormElement,
    );
    expect(screen.getByTestId('create-wo-error')).toHaveTextContent(
      'Para órdenes de cliente, debe seleccionar un cliente.',
    );
    expect(createWoSpy).not.toHaveBeenCalled();

    // Switching to INTERNAL clears customer and allows submit with customerId: null
    fireEvent.change(screen.getByTestId('select-customer'), {
      target: { value: 'cust-uuid-1' },
    });
    fireEvent.change(screen.getByTestId('select-origin'), {
      target: { value: 'INTERNAL' },
    });
    expect(
      (screen.getByTestId('select-customer') as HTMLSelectElement).value,
    ).toBe('');

    fireEvent.click(screen.getByTestId('submit-create-wo'));
    await waitFor(() => {
      expect(createWoSpy).toHaveBeenCalledWith(
        expect.objectContaining({
          origin: 'INTERNAL',
          customerId: null,
          code: 'OT-INT-01',
        }),
      );
    });
  });

  it('14, 15, 16. Edit WorkOrder uses requiredDate and does NOT contain targetDeliveryDate or notes', async () => {
    const updateWoSpy = vi
      .spyOn(productionApi, 'updateWorkOrder')
      .mockResolvedValue(baseWorkOrder);

    render(
      <EditWorkOrderModal
        isOpen={true}
        onClose={vi.fn()}
        workOrder={baseWorkOrder}
        onSuccess={vi.fn()}
      />,
    );

    expect(screen.getByTestId('input-edit-required-date')).toBeInTheDocument();
    // Verify no prohibited fields in DOM
    expect(screen.queryByTestId('input-edit-notes')).not.toBeInTheDocument();
    expect(
      screen.queryByTestId('input-edit-target-delivery-date'),
    ).not.toBeInTheDocument();

    fireEvent.change(screen.getByTestId('input-edit-required-date'), {
      target: { value: '2026-11-15' },
    });
    fireEvent.change(screen.getByTestId('input-edit-customer-ref'), {
      target: { value: 'OC-NUEVA-77' },
    });

    fireEvent.click(screen.getByTestId('submit-edit-wo'));

    await waitFor(() => {
      expect(updateWoSpy).toHaveBeenCalled();
    });

    const calledPayload = updateWoSpy.mock.calls[0][1] as Record<
      string,
      unknown
    >;
    expect(calledPayload.requiredDate).toBe('2026-11-15');
    expect(calledPayload.customerReference).toBe('OC-NUEVA-77');

    expect(calledPayload).not.toHaveProperty('notes');
    expect(calledPayload).not.toHaveProperty('targetDeliveryDate');
  });

  it('17, 18, 19. Create HP displays balance helper and warns when plannedQty exceeds available balance', async () => {
    const createHpSpy = vi
      .spyOn(productionApi, 'createHp')
      .mockResolvedValue(baseHp);

    render(
      <CreateHpModal
        isOpen={true}
        onClose={vi.fn()}
        workOrder={{ ...baseWorkOrder, requestedQty: 40, unitOfMeasure: 'UND' }}
        existingHps={[{ ...baseHp, plannedQty: 25, unitOfMeasure: 'UND' }]} // Allocated: 25, Available: 15
        onSuccess={vi.fn()}
      />,
    );

    // Verify balance helper numbers
    const helper = screen.getByTestId('hp-balance-helper');
    expect(helper).toHaveTextContent(/Solicitado:.*40 UND/);
    expect(helper).toHaveTextContent(/Asignado:.*25 UND/);
    expect(helper).toHaveTextContent(/Disponible:.*15 UND/);

    // Exceed quantity
    fireEvent.change(screen.getByTestId('input-hp-planned-qty'), {
      target: { value: '20' },
    });

    // Warning is rendered in DOM
    expect(screen.getByTestId('quantity-exceeded-warning')).toBeInTheDocument();

    // Adjust to valid quantity
    fireEvent.change(screen.getByTestId('input-hp-planned-qty'), {
      target: { value: '15' },
    });
    expect(
      screen.queryByTestId('quantity-exceeded-warning'),
    ).not.toBeInTheDocument();

    fireEvent.click(screen.getByTestId('submit-create-hp'));

    await waitFor(() => {
      expect(createHpSpy).toHaveBeenCalledWith(
        'wo-uuid-1',
        expect.objectContaining({
          plannedQty: 15,
          unitOfMeasure: 'UND',
        }),
      );
    });
  });

  it('20 & 21. Priority change request uses HP_PRIORIZAR contract and does NOT send actor', async () => {
    const changePrioritySpy = vi
      .spyOn(productionApi, 'changeHpPriority')
      .mockResolvedValue({
        ...baseHp,
        priority: 'URGENT',
        priorityReason: 'Urgente por paro de línea de ensamble',
      });

    render(
      <ChangePriorityModal
        isOpen={true}
        onClose={vi.fn()}
        hp={baseHp}
        onSuccess={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByTestId('select-new-priority'), {
      target: { value: 'URGENT' },
    });
    fireEvent.change(screen.getByTestId('input-priority-reason'), {
      target: { value: 'Urgente por paro de línea de ensamble' },
    });

    fireEvent.click(screen.getByTestId('submit-priority-change'));

    await waitFor(() => {
      expect(changePrioritySpy).toHaveBeenCalled();
    });

    const calledPayload = changePrioritySpy.mock
      .calls[0][1] as unknown as Record<string, unknown>;
    expect(calledPayload.priority).toBe('URGENT');
    expect(calledPayload.reason).toBe('Urgente por paro de línea de ensamble');

    // Prohibited: actor must NOT be sent (backend resolves from session)
    expect(calledPayload).not.toHaveProperty('actor');
    expect(calledPayload).not.toHaveProperty('priorityChangedBy');
  });

  it('22, 23, 24, 25. Create Operation dynamically loads capabilities, allows multiple selection, and uses dynamic UUIDs without hardcoding', async () => {
    const addOpSpy = vi.spyOn(productionApi, 'addOperation').mockResolvedValue({
      id: 'op-new',
      hpId: baseHp.id,
      sequenceNo: 10,
      code: 'OP-10',
      operationType: 'TORNEADO',
      description: 'Desbaste de diámetro exterior',
      estimatedDurationMinutes: 60,
      status: 'PENDING',
      cancellationReason: null,
      cancelledAt: null,
      requiredCapabilities: [mockCapabilities[0], mockCapabilities[1]],
      createdAt: '2026-09-18T10:00:00Z',
      updatedAt: '2026-09-18T10:00:00Z',
      version: 0,
    });

    render(
      <CreateOperationModal
        isOpen={true}
        onClose={vi.fn()}
        hp={baseHp}
        existingOperations={[]}
        onSuccess={vi.fn()}
      />,
    );

    // 23: Verify capabilities loaded from API
    await waitFor(() => {
      expect(screen.getByTestId('cap-chip-TORNO_CNC')).toBeInTheDocument();
      expect(screen.getByTestId('cap-chip-FRESADO_CNC')).toBeInTheDocument();
      expect(screen.getByTestId('cap-chip-RECTIFICADO')).toBeInTheDocument();
    });

    // 24: Multiple capability selection
    fireEvent.click(screen.getByTestId('cap-chip-TORNO_CNC'));
    fireEvent.click(screen.getByTestId('cap-chip-FRESADO_CNC'));

    fireEvent.change(screen.getByTestId('input-op-description'), {
      target: { value: 'Desbaste de diámetro exterior' },
    });

    fireEvent.click(screen.getByTestId('submit-create-op'));

    await waitFor(() => {
      expect(addOpSpy).toHaveBeenCalled();
    });

    const calledPayload = addOpSpy.mock.calls[0][1];
    // 25: Ensure the capability IDs sent are dynamic and match those from the mocked API
    expect(calledPayload.requiredCapabilityIds).toEqual([
      'cap-uuid-1',
      'cap-uuid-2',
    ]);
  });
});
