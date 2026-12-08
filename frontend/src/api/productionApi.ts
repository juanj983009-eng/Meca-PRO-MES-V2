import { apiClient } from './client';
import type {
  CapabilitySummaryDto,
  CancelHpRequest,
  CancelOperationRequest,
  CancelWorkOrderRequest,
  ChangeHpPriorityRequest,
  CreateCustomerRequest,
  CreateHpRequest,
  CreateOperationRequest,
  CreateWorkOrderRequest,
  CustomerDto,
  HpResponse,
  OperationResponse,
  UpdateCustomerRequest,
  UpdateHpRequest,
  UpdateOperationRequest,
  UpdateWorkOrderRequest,
  WorkOrderResponse,
  WorkOrderStatus,
} from './types';

export interface WorkOrderFilterParams {
  plantId?: string;
  status?: WorkOrderStatus;
}

function buildWorkOrderQuery(params?: WorkOrderFilterParams): string {
  if (!params) return '';
  const searchParams = new URLSearchParams();
  if (params.plantId) {
    searchParams.set('plantId', params.plantId);
  }
  if (params.status) {
    searchParams.set('status', params.status);
  }
  const query = searchParams.toString();
  return query ? `?${query}` : '';
}

export const productionApi = {
  // ----------------------------------------------------
  // WorkOrders
  // ----------------------------------------------------
  getWorkOrders: (
    params?: WorkOrderFilterParams,
  ): Promise<WorkOrderResponse[]> => {
    const query = buildWorkOrderQuery(params);
    return apiClient.get<WorkOrderResponse[]>(`/api/v1/work-orders${query}`);
  },

  getWorkOrder: (workOrderId: string): Promise<WorkOrderResponse> => {
    return apiClient.get<WorkOrderResponse>(
      `/api/v1/work-orders/${workOrderId}`,
    );
  },

  createWorkOrder: (
    data: CreateWorkOrderRequest,
  ): Promise<WorkOrderResponse> => {
    return apiClient.post<WorkOrderResponse>('/api/v1/work-orders', data);
  },

  updateWorkOrder: (
    workOrderId: string,
    data: UpdateWorkOrderRequest,
  ): Promise<WorkOrderResponse> => {
    return apiClient.patch<WorkOrderResponse>(
      `/api/v1/work-orders/${workOrderId}`,
      data,
    );
  },

  confirmWorkOrder: (workOrderId: string): Promise<WorkOrderResponse> => {
    return apiClient.post<WorkOrderResponse>(
      `/api/v1/work-orders/${workOrderId}/confirm`,
    );
  },

  cancelWorkOrder: (
    workOrderId: string,
    data: CancelWorkOrderRequest,
  ): Promise<WorkOrderResponse> => {
    return apiClient.post<WorkOrderResponse>(
      `/api/v1/work-orders/${workOrderId}/cancel`,
      data,
    );
  },

  // ----------------------------------------------------
  // HPs
  // ----------------------------------------------------
  getHpsByWorkOrder: (workOrderId: string): Promise<HpResponse[]> => {
    return apiClient.get<HpResponse[]>(
      `/api/v1/work-orders/${workOrderId}/hps`,
    );
  },

  getHp: (hpId: string): Promise<HpResponse> => {
    return apiClient.get<HpResponse>(`/api/v1/hps/${hpId}`);
  },

  createHp: (
    workOrderId: string,
    data: CreateHpRequest,
  ): Promise<HpResponse> => {
    return apiClient.post<HpResponse>(
      `/api/v1/work-orders/${workOrderId}/hps`,
      data,
    );
  },

  updateHp: (hpId: string, data: UpdateHpRequest): Promise<HpResponse> => {
    return apiClient.patch<HpResponse>(`/api/v1/hps/${hpId}`, data);
  },

  changeHpPriority: (
    hpId: string,
    data: ChangeHpPriorityRequest,
  ): Promise<HpResponse> => {
    return apiClient.post<HpResponse>(`/api/v1/hps/${hpId}/priority`, data);
  },

  cancelHp: (hpId: string, data: CancelHpRequest): Promise<HpResponse> => {
    return apiClient.post<HpResponse>(`/api/v1/hps/${hpId}/cancel`, data);
  },

  // ----------------------------------------------------
  // Operations
  // ----------------------------------------------------
  getOperationsByHp: (hpId: string): Promise<OperationResponse[]> => {
    return apiClient.get<OperationResponse[]>(`/api/v1/hps/${hpId}/operations`);
  },

  getOperation: (operationId: string): Promise<OperationResponse> => {
    return apiClient.get<OperationResponse>(
      `/api/v1/operations/${operationId}`,
    );
  },

  addOperation: (
    hpId: string,
    data: CreateOperationRequest,
  ): Promise<OperationResponse> => {
    return apiClient.post<OperationResponse>(
      `/api/v1/hps/${hpId}/operations`,
      data,
    );
  },

  updateOperation: (
    operationId: string,
    data: UpdateOperationRequest,
  ): Promise<OperationResponse> => {
    return apiClient.patch<OperationResponse>(
      `/api/v1/operations/${operationId}`,
      data,
    );
  },

  cancelOperation: (
    operationId: string,
    data: CancelOperationRequest,
  ): Promise<OperationResponse> => {
    return apiClient.post<OperationResponse>(
      `/api/v1/operations/${operationId}/cancel`,
      data,
    );
  },

  // ----------------------------------------------------
  // Capabilities
  // ----------------------------------------------------
  getCapabilities: (): Promise<CapabilitySummaryDto[]> => {
    return apiClient.get<CapabilitySummaryDto[]>('/api/v1/capabilities');
  },

  // ----------------------------------------------------
  // Customers
  // ----------------------------------------------------
  getCustomersByCompany: (companyId: string): Promise<CustomerDto[]> => {
    return apiClient.get<CustomerDto[]>(
      `/api/v1/companies/${companyId}/customers`,
    );
  },

  getCustomer: (customerId: string): Promise<CustomerDto> => {
    return apiClient.get<CustomerDto>(`/api/v1/customers/${customerId}`);
  },

  createCustomer: (
    companyId: string,
    data: CreateCustomerRequest,
  ): Promise<CustomerDto> => {
    return apiClient.post<CustomerDto>(
      `/api/v1/companies/${companyId}/customers`,
      data,
    );
  },

  updateCustomer: (
    customerId: string,
    data: UpdateCustomerRequest,
  ): Promise<CustomerDto> => {
    return apiClient.patch<CustomerDto>(
      `/api/v1/customers/${customerId}`,
      data,
    );
  },
};
