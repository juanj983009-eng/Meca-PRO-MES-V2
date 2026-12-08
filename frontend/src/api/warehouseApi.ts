import { apiClient } from './client';
import type {
  AdjustmentRequest,
  CreateItemRequest,
  CreateStorageLocationRequest,
  CreateWarehouseRequest,
  InventoryMovement,
  IssueRequest,
  Item,
  ListItemsFilter,
  ListLocationsFilter,
  ListMovementsFilter,
  ListStockFilter,
  ListWarehousesFilter,
  Lot,
  PendingProductionRelease,
  ProductionConsumptionRequest,
  ProductionReceiptRequest,
  ReceiptRequest,
  StockBalance,
  StorageLocation,
  TransferRequest,
  UpdateItemRequest,
  Warehouse,
} from './types';

function buildQuery(params: Record<string, unknown>): string {
  const searchParams = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      searchParams.append(key, String(value));
    }
  }
  const str = searchParams.toString();
  return str ? `?${str}` : '';
}

export const warehouseApi = {
  // Items
  getItems: (filter?: ListItemsFilter): Promise<Item[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<Item[]>(`/api/v1/warehouse/items${q}`);
  },

  getItem: (id: string): Promise<Item> => {
    return apiClient.get<Item>(`/api/v1/warehouse/items/${id}`);
  },

  createItem: (data: CreateItemRequest): Promise<Item> => {
    return apiClient.post<Item>('/api/v1/warehouse/items', data);
  },

  updateItem: (id: string, data: UpdateItemRequest): Promise<Item> => {
    return apiClient.put<Item>(`/api/v1/warehouse/items/${id}`, data);
  },

  // Warehouses
  getWarehouses: (filter?: ListWarehousesFilter): Promise<Warehouse[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<Warehouse[]>(`/api/v1/warehouse/warehouses${q}`);
  },

  getWarehouse: (id: string): Promise<Warehouse> => {
    return apiClient.get<Warehouse>(`/api/v1/warehouse/warehouses/${id}`);
  },

  createWarehouse: (data: CreateWarehouseRequest): Promise<Warehouse> => {
    return apiClient.post<Warehouse>('/api/v1/warehouse/warehouses', data);
  },

  // Storage Locations (Canonical path: /locations)
  getLocations: (filter?: ListLocationsFilter): Promise<StorageLocation[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<StorageLocation[]>(`/api/v1/warehouse/locations${q}`);
  },

  getLocation: (id: string): Promise<StorageLocation> => {
    return apiClient.get<StorageLocation>(`/api/v1/warehouse/locations/${id}`);
  },

  createLocation: (
    data: CreateStorageLocationRequest,
  ): Promise<StorageLocation> => {
    return apiClient.post<StorageLocation>('/api/v1/warehouse/locations', data);
  },

  // Stock (Canonical path: /stock)
  getStock: (filter?: ListStockFilter): Promise<StockBalance[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<StockBalance[]>(`/api/v1/warehouse/stock${q}`);
  },

  // Lots
  getLots: (itemId?: string): Promise<Lot[]> => {
    const q = itemId ? buildQuery({ itemId }) : '';
    return apiClient.get<Lot[]>(`/api/v1/warehouse/lots${q}`);
  },

  getLot: (id: string): Promise<Lot> => {
    return apiClient.get<Lot>(`/api/v1/warehouse/lots/${id}`);
  },

  // Movements
  getMovements: (
    filter?: ListMovementsFilter,
  ): Promise<InventoryMovement[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<InventoryMovement[]>(
      `/api/v1/warehouse/movements${q}`,
    );
  },

  getMovement: (id: string): Promise<InventoryMovement> => {
    return apiClient.get<InventoryMovement>(
      `/api/v1/warehouse/movements/${id}`,
    );
  },

  // Movement Mutations
  receiveMaterials: (data: ReceiptRequest): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/receipts',
      data,
    );
  },

  issueStock: (data: IssueRequest): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/issues',
      data,
    );
  },

  transferStock: (data: TransferRequest): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/transfers',
      data,
    );
  },

  adjustStock: (data: AdjustmentRequest): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/adjustments',
      data,
    );
  },

  receiveProduction: (
    data: ProductionReceiptRequest,
  ): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/production-receipts',
      data,
    );
  },

  consumeForProduction: (
    data: ProductionConsumptionRequest,
  ): Promise<InventoryMovement> => {
    return apiClient.post<InventoryMovement>(
      '/api/v1/warehouse/movements/production-consumptions',
      data,
    );
  },

  // Pending Production Releases
  getPendingProductionReleases: (): Promise<PendingProductionRelease[]> => {
    return apiClient.get<PendingProductionRelease[]>(
      '/api/v1/warehouse/production-releases/pending',
    );
  },
};
