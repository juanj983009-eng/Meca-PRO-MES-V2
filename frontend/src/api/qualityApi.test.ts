import { describe, it, expect, beforeEach, vi } from 'vitest';
import { qualityApi } from './qualityApi';
import { apiClient } from './client';
import { ApiError } from './types';
import type {
  CompleteInspectionRequest,
  CreateNonConformityRequest,
  DispositionRequest,
  ReleaseInspectionRequest,
  StartInspectionRequest,
} from '../features/quality/quality.types';

describe('qualityApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('1. getQueue without plantId calls /api/v1/quality/queue', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await qualityApi.getQueue();
    expect(getSpy).toHaveBeenCalledWith('/api/v1/quality/queue');
  });

  it('2. getQueue with plantId appends query parameter', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await qualityApi.getQueue('plant-123');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/quality/queue?plantId=plant-123',
    );
  });

  it('3. getInspection calls /api/v1/quality/inspections/{id}', async () => {
    const getSpy = vi
      .spyOn(apiClient, 'get')
      .mockResolvedValue({ id: 'insp-1' });
    await qualityApi.getInspection('insp-1');
    expect(getSpy).toHaveBeenCalledWith('/api/v1/quality/inspections/insp-1');
  });

  it('4. getSummary calls /api/v1/quality/hps/{hpId}/summary', async () => {
    const getSpy = vi
      .spyOn(apiClient, 'get')
      .mockResolvedValue({ hpId: 'hp-1' });
    await qualityApi.getSummary('hp-1');
    expect(getSpy).toHaveBeenCalledWith('/api/v1/quality/hps/hp-1/summary');
  });

  it('5. getActiveInspection returns inspection when 200 OK', async () => {
    const getSpy = vi
      .spyOn(apiClient, 'get')
      .mockResolvedValue({ id: 'active-insp-1' });
    const result = await qualityApi.getActiveInspection('hp-1');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/quality/hps/hp-1/active-inspection',
    );
    expect(result).toEqual({ id: 'active-insp-1' });
  });

  it('6. getActiveInspection returns null when 404 RESOURCE_NOT_FOUND', async () => {
    vi.spyOn(apiClient, 'get').mockRejectedValue(
      new ApiError('Not found', 404, { code: 'RESOURCE_NOT_FOUND' }),
    );
    const result = await qualityApi.getActiveInspection('hp-1');
    expect(result).toBeNull();
  });

  it('7. getActiveInspection rethrows non-404 errors', async () => {
    vi.spyOn(apiClient, 'get').mockRejectedValue(
      new ApiError('Forbidden', 403, { code: 'ACCESS_DENIED' }),
    );
    await expect(qualityApi.getActiveInspection('hp-1')).rejects.toThrow(
      ApiError,
    );
  });

  it('8. getHistory calls /api/v1/quality/hps/{hpId}/inspections', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await qualityApi.getHistory('hp-1');
    expect(getSpy).toHaveBeenCalledWith('/api/v1/quality/hps/hp-1/inspections');
  });

  it('9. getNonConformities calls /api/v1/quality/inspections/{id}/non-conformities', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
    await qualityApi.getNonConformities('insp-1');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/quality/inspections/insp-1/non-conformities',
    );
  });

  it('10. getNonConformity calls /api/v1/quality/non-conformities/{id}', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({ id: 'nc-1' });
    await qualityApi.getNonConformity('nc-1');
    expect(getSpy).toHaveBeenCalledWith(
      '/api/v1/quality/non-conformities/nc-1',
    );
  });

  it('11. startInspection calls POST /api/v1/quality/inspections with { hpId } only', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'insp-1' });
    const req: StartInspectionRequest = { hpId: 'hp-123' };
    await qualityApi.startInspection(req);
    expect(postSpy).toHaveBeenCalledWith('/api/v1/quality/inspections', req);
  });

  it('12. completeInspection calls POST /api/v1/quality/inspections/{id}/complete', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'insp-1' });
    const req: CompleteInspectionRequest = {
      inspectedQty: 10,
      conformingQty: 8,
      nonconformingQty: 2,
      observations: 'OK',
      measurements: [],
    };
    await qualityApi.completeInspection('insp-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/inspections/insp-1/complete',
      req,
    );
  });

  it('13. releaseInspection calls POST /api/v1/quality/inspections/{id}/release with notes', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'rel-1' });
    const req: ReleaseInspectionRequest = { notes: 'Liberado' };
    await qualityApi.releaseInspection('insp-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/inspections/insp-1/release',
      req,
    );
  });

  it('14. releaseInspection defaults body to {} if not provided', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'rel-1' });
    await qualityApi.releaseInspection('insp-1');
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/inspections/insp-1/release',
      {},
    );
  });

  it('15. createNonConformity calls POST /api/v1/quality/inspections/{id}/non-conformities', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'nc-1' });
    const req: CreateNonConformityRequest = {
      affectedQty: 2,
      defectCode: 'DIMENSION_FUERA_TOLERANCIA',
      description: 'Fuera de rango',
    };
    await qualityApi.createNonConformity('insp-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/inspections/insp-1/non-conformities',
      req,
    );
  });

  it('16. disposeNonConformity calls POST /api/v1/quality/non-conformities/{id}/disposition with exact REWORK payload', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'nc-1' });
    const req: DispositionRequest = {
      disposition: 'REWORK',
      reworkDescription: 'Rectificar diámetro',
      estimatedMinutes: 30,
    };
    await qualityApi.disposeNonConformity('nc-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/non-conformities/nc-1/disposition',
      {
        disposition: 'REWORK',
        reworkDescription: 'Rectificar diámetro',
        estimatedMinutes: 30,
      },
    );
    const reqObj = req as unknown as Record<string, unknown>;
    expect(reqObj.dispositionType).toBeUndefined();
    expect(reqObj.reworkWorkstationId).toBeUndefined();
    expect(reqObj.scrapReasonCode).toBeUndefined();
  });

  it('17. disposeNonConformity calls POST /api/v1/quality/non-conformities/{id}/disposition with exact SCRAP payload', async () => {
    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValue({ id: 'nc-1' });
    const req: DispositionRequest = {
      disposition: 'SCRAP',
      scrapReasonCode: 'DEFECTO_IRRECUPERABLE',
      notes: 'Pieza rota en operación',
    };
    await qualityApi.disposeNonConformity('nc-1', req);
    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/quality/non-conformities/nc-1/disposition',
      {
        disposition: 'SCRAP',
        scrapReasonCode: 'DEFECTO_IRRECUPERABLE',
        notes: 'Pieza rota en operación',
      },
    );
    const reqObj = req as unknown as Record<string, unknown>;
    expect(reqObj.dispositionType).toBeUndefined();
    expect(reqObj.reworkWorkstationId).toBeUndefined();
    expect(reqObj.reworkDescription).toBeUndefined();
    expect(reqObj.estimatedMinutes).toBeUndefined();
  });
});
