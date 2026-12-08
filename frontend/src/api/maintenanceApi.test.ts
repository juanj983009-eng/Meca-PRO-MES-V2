import { describe, it, expect, beforeEach, vi } from 'vitest';
import { maintenanceApi } from './maintenanceApi';
import { apiClient } from './client';
import type {
  AssignTechnicianRequest,
  CancelFailureReportRequest,
  FinishInterventionRequest,
  ReleaseMachineRequest,
  ReportFailureRequest,
  StartInterventionRequest,
} from './types';

describe('maintenanceApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('listFailureReports without filter calls /api/v1/maintenance/failure-reports', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await maintenanceApi.listFailureReports();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/maintenance/failure-reports');
  });

  it('listFailureReports with filter builds query string', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await maintenanceApi.listFailureReports({
      companyId: 'comp-1',
      plantId: 'plant-1',
      status: 'REPORTED',
      severity: 'HIGH',
    });
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports?companyId=comp-1&plantId=plant-1&status=REPORTED&severity=HIGH',
    );
  });

  it('getFailureReportDetail calls /api/v1/maintenance/failure-reports/{id}', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({});
    await maintenanceApi.getFailureReportDetail('rep-1');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1',
    );
  });

  it('reportFailure posts to /api/v1/maintenance/failure-reports', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'rep-1' });
    const payload: ReportFailureRequest = {
      machineId: 'mach-1',
      plantId: 'plant-1',
      symptomDescription: 'Vibración anormal en husillo',
      category: 'MECANICA',
      severity: 'HIGH',
      requiresMachineBlocking: true,
    };
    await maintenanceApi.reportFailure(payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports',
      payload,
    );
  });

  it('acknowledgeReport posts to /api/v1/maintenance/failure-reports/{id}/acknowledge', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    await maintenanceApi.acknowledgeReport('rep-1');
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/acknowledge',
    );
  });

  it('assignTechnician posts to /api/v1/maintenance/failure-reports/{id}/assign', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    const payload: AssignTechnicianRequest = { technicianWorkerId: 'w-1' };
    await maintenanceApi.assignTechnician('rep-1', payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/assign',
      payload,
    );
  });

  it('startIntervention posts to /api/v1/maintenance/failure-reports/{id}/interventions', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    const payload: StartInterventionRequest = {
      technicianWorkerId: 'w-1',
      observations: 'LOTO aplicado',
    };
    await maintenanceApi.startIntervention('rep-1', payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/interventions',
      payload,
    );
  });

  it('finishIntervention posts to /api/v1/maintenance/interventions/{id}/finish', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    const payload: FinishInterventionRequest = {
      result: 'SUCCESSFUL',
      diagnosis: 'Rodamiento desgastado',
      actionsPerformed: 'Reemplazo de rodamiento',
    };
    await maintenanceApi.finishIntervention('int-1', payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/interventions/int-1/finish',
      payload,
    );
  });

  it('releaseMachine posts to /api/v1/maintenance/failure-reports/{id}/release', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    const payload: ReleaseMachineRequest = {
      verificationNotes: 'Pruebas en vacío conformes y guardas cerradas',
    };
    await maintenanceApi.releaseMachine('rep-1', payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/release',
      payload,
    );
  });

  it('closeReport posts to /api/v1/maintenance/failure-reports/{id}/close', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    await maintenanceApi.closeReport('rep-1');
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/close',
    );
  });

  it('cancelReport posts to /api/v1/maintenance/failure-reports/{id}/cancel', async () => {
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({});
    const payload: CancelFailureReportRequest = {
      cancellationReason: 'Reporte duplicado',
    };
    await maintenanceApi.cancelReport('rep-1', payload);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/failure-reports/rep-1/cancel',
      payload,
    );
  });

  it('getMachineHistory calls /api/v1/maintenance/machines/{machineId}/history', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({});
    await maintenanceApi.getMachineHistory('mach-1');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/machines/mach-1/history',
    );
  });

  it('listTechnicians calls /api/v1/maintenance/technicians with scope query params', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await maintenanceApi.listTechnicians({
      companyId: 'cmp-1',
      plantId: 'pl-1',
      areaId: 'ar-1',
    });
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/maintenance/technicians?companyId=cmp-1&plantId=pl-1&areaId=ar-1',
    );
  });
});
