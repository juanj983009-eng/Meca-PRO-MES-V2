import { apiClient } from './client';
import { ApiError } from './types';
import type {
  CompleteInspectionRequest,
  CreateNonConformityRequest,
  DispositionRequest,
  HpQualitySummary,
  NonConformityDetail,
  QualityInspectionDetail,
  QualityInspectionHistoryItem,
  QualityQueueItem,
  QualityReleaseDetail,
  ReleaseInspectionRequest,
  StartInspectionRequest,
} from '../features/quality/quality.types';

export const qualityApi = {
  getQueue: (plantId?: string): Promise<QualityQueueItem[]> => {
    const query = plantId ? `?plantId=${encodeURIComponent(plantId)}` : '';
    return apiClient.get<QualityQueueItem[]>(`/api/v1/quality/queue${query}`);
  },

  getInspection: (id: string): Promise<QualityInspectionDetail> => {
    return apiClient.get<QualityInspectionDetail>(
      `/api/v1/quality/inspections/${encodeURIComponent(id)}`,
    );
  },

  getSummary: (hpId: string): Promise<HpQualitySummary> => {
    return apiClient.get<HpQualitySummary>(
      `/api/v1/quality/hps/${encodeURIComponent(hpId)}/summary`,
    );
  },

  getActiveInspection: async (
    hpId: string,
  ): Promise<QualityInspectionDetail | null> => {
    try {
      return await apiClient.get<QualityInspectionDetail>(
        `/api/v1/quality/hps/${encodeURIComponent(hpId)}/active-inspection`,
      );
    } catch (err: unknown) {
      if (err instanceof ApiError && err.status === 404) {
        return null;
      }
      throw err;
    }
  },

  getHistory: (hpId: string): Promise<QualityInspectionHistoryItem[]> => {
    return apiClient.get<QualityInspectionHistoryItem[]>(
      `/api/v1/quality/hps/${encodeURIComponent(hpId)}/inspections`,
    );
  },

  getNonConformities: (
    inspectionId: string,
  ): Promise<NonConformityDetail[]> => {
    return apiClient.get<NonConformityDetail[]>(
      `/api/v1/quality/inspections/${encodeURIComponent(inspectionId)}/non-conformities`,
    );
  },

  getNonConformity: (id: string): Promise<NonConformityDetail> => {
    return apiClient.get<NonConformityDetail>(
      `/api/v1/quality/non-conformities/${encodeURIComponent(id)}`,
    );
  },

  startInspection: (
    request: StartInspectionRequest,
  ): Promise<QualityInspectionDetail> => {
    return apiClient.post<QualityInspectionDetail>(
      '/api/v1/quality/inspections',
      request,
    );
  },

  completeInspection: (
    id: string,
    request: CompleteInspectionRequest,
  ): Promise<QualityInspectionDetail> => {
    return apiClient.post<QualityInspectionDetail>(
      `/api/v1/quality/inspections/${encodeURIComponent(id)}/complete`,
      request,
    );
  },

  releaseInspection: (
    id: string,
    request?: ReleaseInspectionRequest,
  ): Promise<QualityReleaseDetail> => {
    return apiClient.post<QualityReleaseDetail>(
      `/api/v1/quality/inspections/${encodeURIComponent(id)}/release`,
      request ?? {},
    );
  },

  createNonConformity: (
    inspectionId: string,
    request: CreateNonConformityRequest,
  ): Promise<NonConformityDetail> => {
    return apiClient.post<NonConformityDetail>(
      `/api/v1/quality/inspections/${encodeURIComponent(inspectionId)}/non-conformities`,
      request,
    );
  },

  disposeNonConformity: (
    id: string,
    request: DispositionRequest,
  ): Promise<NonConformityDetail> => {
    return apiClient.post<NonConformityDetail>(
      `/api/v1/quality/non-conformities/${encodeURIComponent(id)}/disposition`,
      request,
    );
  },
};
