import { describe, it, expect, beforeEach, vi } from 'vitest';
import { productionApi } from './productionApi';
import { apiClient } from './client';
import type {
  CreateHpRequest,
  CreateOperationRequest,
  CreateWorkOrderRequest,
} from './types';

describe('productionApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('correctly constructs query parameters for getWorkOrders', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);

    await productionApi.getWorkOrders({
      plantId: 'plant-123',
      status: 'DRAFT',
    });
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/work-orders?plantId=plant-123&status=DRAFT',
    );

    await productionApi.getWorkOrders();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/work-orders');
  });

  it('calls POST /api/v1/work-orders when creating an order', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'wo-1' });
    const req: CreateWorkOrderRequest = {
      plantId: 'plant-1',
      itemId: 'item-100',
      code: 'OT-100',
      origin: 'INTERNAL',
      description: 'Test',
      requestedQty: 10,
      unitOfMeasure: 'UND',
    };

    await productionApi.createWorkOrder(req);
    expect(postSpy).toHaveBeenCalledWith('/api/v1/work-orders', req);
  });

  it('calls POST /api/v1/work-orders/{id}/confirm when confirming', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'wo-1' });

    await productionApi.confirmWorkOrder('wo-1');
    expect(postSpy).toHaveBeenCalledWith('/api/v1/work-orders/wo-1/confirm');
  });

  it('calls POST /api/v1/work-orders/{id}/cancel when cancelling', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'wo-1' });

    await productionApi.cancelWorkOrder('wo-1', {
      reason: 'Cancellation reason',
    });
    expect(postSpy).toHaveBeenCalledWith('/api/v1/work-orders/wo-1/cancel', {
      reason: 'Cancellation reason',
    });
  });

  it('calls GET and POST for HPs under work orders', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'hp-1' });

    await productionApi.getHpsByWorkOrder('wo-1');
    expect(getSpy).toHaveBeenCalledWith('/api/v1/work-orders/wo-1/hps');

    const hpReq: CreateHpRequest = {
      code: 'HP-01',
      sequenceInOrder: 1,
      plannedQty: 10,
      unitOfMeasure: 'UND',
    };
    await productionApi.createHp('wo-1', hpReq);
    expect(postSpy).toHaveBeenCalledWith('/api/v1/work-orders/wo-1/hps', hpReq);
  });

  it('calls POST /api/v1/hps/{id}/priority for changing priority', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'hp-1' });

    await productionApi.changeHpPriority('hp-1', {
      priority: 'URGENT',
      reason: 'Urgent demand',
    });
    expect(postSpy).toHaveBeenCalledWith('/api/v1/hps/hp-1/priority', {
      priority: 'URGENT',
      reason: 'Urgent demand',
    });
  });

  it('calls GET and POST for Operations under HPs', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'op-1' });

    await productionApi.getOperationsByHp('hp-1');
    expect(getSpy).toHaveBeenCalledWith('/api/v1/hps/hp-1/operations');

    const opReq: CreateOperationRequest = {
      sequenceNo: 10,
      code: 'OP-10',
      operationType: 'CORTE',
      description: 'Corte de material',
    };
    await productionApi.addOperation('hp-1', opReq);
    expect(postSpy).toHaveBeenCalledWith('/api/v1/hps/hp-1/operations', opReq);
  });

  it('calls GET /api/v1/capabilities for fetching capability catalog', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);

    await productionApi.getCapabilities();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/capabilities');
  });
});
