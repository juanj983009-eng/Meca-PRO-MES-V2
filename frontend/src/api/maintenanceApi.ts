import { apiClient } from './client';
import type {
  AssignTechnicianRequest,
  CancelFailureReportRequest,
  FailureReport,
  FailureReportDetail,
  FinishInterventionRequest,
  ListFailureReportsFilter,
  MachineMaintenanceHistory,
  MachineRelease,
  MaintenanceIntervention,
  MaintenanceTechnician,
  ListMaintenanceTechniciansFilter,
  ReleaseMachineRequest,
  ReportFailureRequest,
  StartInterventionRequest,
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

export const maintenanceApi = {
  listFailureReports: (
    filter?: ListFailureReportsFilter,
  ): Promise<FailureReport[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<FailureReport[]>(
      `/api/v1/maintenance/failure-reports${q}`,
    );
  },

  listTechnicians: (
    filter?: ListMaintenanceTechniciansFilter,
  ): Promise<MaintenanceTechnician[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<MaintenanceTechnician[]>(
      `/api/v1/maintenance/technicians${q}`,
    );
  },

  getFailureReportDetail: (id: string): Promise<FailureReportDetail> => {
    return apiClient.get<FailureReportDetail>(
      `/api/v1/maintenance/failure-reports/${id}`,
    );
  },

  reportFailure: (data: ReportFailureRequest): Promise<FailureReport> => {
    return apiClient.post<FailureReport>(
      '/api/v1/maintenance/failure-reports',
      data,
    );
  },

  acknowledgeReport: (id: string): Promise<FailureReport> => {
    return apiClient.post<FailureReport>(
      `/api/v1/maintenance/failure-reports/${id}/acknowledge`,
    );
  },

  assignTechnician: (
    id: string,
    data: AssignTechnicianRequest,
  ): Promise<FailureReport> => {
    return apiClient.post<FailureReport>(
      `/api/v1/maintenance/failure-reports/${id}/assign`,
      data,
    );
  },

  startIntervention: (
    failureReportId: string,
    data: StartInterventionRequest,
  ): Promise<MaintenanceIntervention> => {
    return apiClient.post<MaintenanceIntervention>(
      `/api/v1/maintenance/failure-reports/${failureReportId}/interventions`,
      data,
    );
  },

  finishIntervention: (
    interventionId: string,
    data: FinishInterventionRequest,
  ): Promise<MaintenanceIntervention> => {
    return apiClient.post<MaintenanceIntervention>(
      `/api/v1/maintenance/interventions/${interventionId}/finish`,
      data,
    );
  },

  releaseMachine: (
    failureReportId: string,
    data: ReleaseMachineRequest,
  ): Promise<MachineRelease> => {
    return apiClient.post<MachineRelease>(
      `/api/v1/maintenance/failure-reports/${failureReportId}/release`,
      data,
    );
  },

  closeReport: (id: string): Promise<FailureReport> => {
    return apiClient.post<FailureReport>(
      `/api/v1/maintenance/failure-reports/${id}/close`,
    );
  },

  cancelReport: (
    id: string,
    data: CancelFailureReportRequest,
  ): Promise<FailureReport> => {
    return apiClient.post<FailureReport>(
      `/api/v1/maintenance/failure-reports/${id}/cancel`,
      data,
    );
  },

  getMachineHistory: (
    machineId: string,
  ): Promise<MachineMaintenanceHistory> => {
    return apiClient.get<MachineMaintenanceHistory>(
      `/api/v1/maintenance/machines/${machineId}/history`,
    );
  },
};
