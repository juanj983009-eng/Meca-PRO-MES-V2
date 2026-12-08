import { describe, it, expect, beforeEach, vi } from 'vitest';
import { warehouseApi } from './warehouseApi';
import { apiClient } from './client';
import type {
  AdjustmentRequest,
  CreateItemRequest,
  CreateStorageLocationRequest,
  CreateWarehouseRequest,
  IssueRequest,
  ProductionConsumptionRequest,
  ProductionReceiptRequest,
  ReceiptRequest,
  TransferRequest,
  UpdateItemRequest,
} from './types';

describe('warehouseApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  describe('Items', () => {
    it('getItems without filter calls /api/v1/warehouse/items', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getItems();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/items');
    });

    it('getItems with filter calls /api/v1/warehouse/items with query params', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getItems({
        itemType: 'RAW_MATERIAL',
        active: true,
        search: 'CHAPA',
      });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/items?itemType=RAW_MATERIAL&active=true&search=CHAPA',
      );
    });

    it('getItem calls /api/v1/warehouse/items/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'item-1' });
      await warehouseApi.getItem('item-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/items/item-1');
    });

    it('createItem posts to /api/v1/warehouse/items', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'item-1' });
      const payload: CreateItemRequest = {
        code: 'ITM-001',
        name: 'Placa Acero',
        description: 'Placa 10mm',
        itemType: 'RAW_MATERIAL',
        unitOfMeasure: 'UN',
        lotTracked: true,
        minStock: 10,
        active: true,
      };
      await warehouseApi.createItem(payload);
      expect(postSpy).toHaveBeenCalledWith('/api/v1/warehouse/items', payload);
    });

    it('updateItem puts to /api/v1/warehouse/items/{id}', async () => {
      const putSpy = vi
        .spyOn(apiClient, 'put')
        .mockResolvedValue({ id: 'item-1' });
      const payload: UpdateItemRequest = {
        code: 'ITM-001',
        name: 'Placa Acero Modificada',
        description: 'Placa 12mm',
        itemType: 'RAW_MATERIAL',
        unitOfMeasure: 'UN',
        lotTracked: true,
        minStock: 15,
        active: false,
      };
      await warehouseApi.updateItem('item-1', payload);
      expect(putSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/items/item-1',
        payload,
      );
    });
  });

  describe('Warehouses', () => {
    it('getWarehouses without filter calls /api/v1/warehouse/warehouses', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getWarehouses();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/warehouses');
    });

    it('getWarehouses with filter calls /api/v1/warehouse/warehouses with query params', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getWarehouses({ plantId: 'p-1', active: true });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/warehouses?plantId=p-1&active=true',
      );
    });

    it('getWarehouse calls /api/v1/warehouse/warehouses/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'wh-1' });
      await warehouseApi.getWarehouse('wh-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/warehouses/wh-1');
    });

    it('createWarehouse posts to /api/v1/warehouse/warehouses', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'wh-1' });
      const payload: CreateWarehouseRequest = {
        plantId: 'p-1',
        code: 'ALM-01',
        name: 'Almacén Principal',
        warehouseType: 'GENERAL',
        active: true,
      };
      await warehouseApi.createWarehouse(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/warehouses',
        payload,
      );
    });
  });

  describe('Storage Locations (canonical /locations)', () => {
    it('getLocations without filter calls /api/v1/warehouse/locations', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getLocations();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/locations');
    });

    it('getLocations with filter calls /api/v1/warehouse/locations with query params', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getLocations({ warehouseId: 'wh-1', active: true });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/locations?warehouseId=wh-1&active=true',
      );
    });

    it('getLocation calls /api/v1/warehouse/locations/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'loc-1' });
      await warehouseApi.getLocation('loc-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/locations/loc-1');
    });

    it('createLocation posts to /api/v1/warehouse/locations', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'loc-1' });
      const payload: CreateStorageLocationRequest = {
        warehouseId: 'wh-1',
        code: 'LOC-A1',
        name: 'Estante A1',
        active: true,
      };
      await warehouseApi.createLocation(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/locations',
        payload,
      );
    });
  });

  describe('Stock (canonical /stock)', () => {
    it('getStock without filter calls /api/v1/warehouse/stock', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getStock();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/stock');
    });

    it('getStock with filter calls /api/v1/warehouse/stock with query params', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getStock({ plantId: 'p-1', lowStock: true });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/stock?plantId=p-1&lowStock=true',
      );
    });
  });

  describe('Lots', () => {
    it('getLots without itemId calls /api/v1/warehouse/lots', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getLots();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/lots');
    });

    it('getLots with itemId calls /api/v1/warehouse/lots?itemId={id}', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getLots('item-1');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/lots?itemId=item-1',
      );
    });

    it('getLot calls /api/v1/warehouse/lots/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'lot-1' });
      await warehouseApi.getLot('lot-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/lots/lot-1');
    });
  });

  describe('Movements & Mutations', () => {
    it('getMovements calls /api/v1/warehouse/movements with filters', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getMovements({
        plantId: 'p-1',
        movementType: 'RECEIPT',
      });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements?plantId=p-1&movementType=RECEIPT',
      );
    });

    it('getMovement calls /api/v1/warehouse/movements/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'mov-1' });
      await warehouseApi.getMovement('mov-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/warehouse/movements/mov-1');
    });

    it('receiveMaterials posts to /api/v1/warehouse/movements/receipts', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-1' });
      const payload: ReceiptRequest = {
        itemId: 'i-1',
        destinationLocationId: 'loc-1',
        quantity: 50,
        supplierLot: 'SUPP-99',
        notes: 'Receiving test',
      };
      await warehouseApi.receiveMaterials(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/receipts',
        payload,
      );
    });

    it('issueStock posts to /api/v1/warehouse/movements/issues', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-2' });
      const payload: IssueRequest = {
        itemId: 'i-1',
        sourceLocationId: 'loc-1',
        quantity: 20,
        lotId: 'lot-1',
        notes: 'Issue test',
      };
      await warehouseApi.issueStock(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/issues',
        payload,
      );
    });

    it('transferStock posts to /api/v1/warehouse/movements/transfers', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-3' });
      const payload: TransferRequest = {
        itemId: 'i-1',
        fromLocationId: 'loc-1',
        toLocationId: 'loc-2',
        quantity: 10,
        notes: 'Transfer test',
      };
      await warehouseApi.transferStock(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/transfers',
        payload,
      );
    });

    it('adjustStock posts to /api/v1/warehouse/movements/adjustments', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-4' });
      const payload: AdjustmentRequest = {
        adjustmentType: 'ADJUSTMENT_IN',
        itemId: 'i-1',
        locationId: 'loc-1',
        quantity: 5,
        reason: 'Recuento de inventario anual',
        notes: 'Found in shelf 2',
      };
      await warehouseApi.adjustStock(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/adjustments',
        payload,
      );
    });

    it('receiveProduction posts to /api/v1/warehouse/movements/production-receipts', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-5' });
      const payload: ProductionReceiptRequest = {
        qualityReleaseId: 'qr-1',
        destinationLocationId: 'loc-1',
        notes: 'Production receipt test',
      };
      await warehouseApi.receiveProduction(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/production-receipts',
        payload,
      );
    });

    it('consumeForProduction posts to /api/v1/warehouse/movements/production-consumptions', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'mov-6' });
      const payload: ProductionConsumptionRequest = {
        hpId: 'hp-1',
        itemId: 'i-1',
        sourceLocationId: 'loc-1',
        quantity: 4,
        notes: 'Consumption test',
      };
      await warehouseApi.consumeForProduction(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/movements/production-consumptions',
        payload,
      );
    });

    it('getPendingProductionReleases calls /api/v1/warehouse/production-releases/pending', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await warehouseApi.getPendingProductionReleases();
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/warehouse/production-releases/pending',
      );
    });
  });
});
