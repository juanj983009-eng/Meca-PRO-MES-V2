import { apiClient } from './client';
import type {
  ActivateRiskAssessmentRequest,
  AddRiskAssessmentItemRequest,
  CancelSigCorrectiveActionRequest,
  CancelWasteRecordRequest,
  CreatePpeDefinitionRequest,
  CreateRiskAssessmentRequest,
  CreateSigCorrectiveActionRequest,
  CreateSigEventRequest,
  CreateWasteTypeRequest,
  DeliverPpeRequest,
  DismissSigEventRequest,
  ListRiskAssessmentsFilter,
  ListSigEventsFilter,
  ListWasteRecordsFilter,
  RecordWasteRequest,
  ReplacePpeRequest,
  SigCorrectiveAction,
  SigEvent,
  SigPpeAssignment,
  SigPpeDefinition,
  SigRiskAssessment,
  SigRiskAssessmentItem,
  SigWasteRecord,
  SigWasteType,
  UpdatePpeDefinitionRequest,
  UpdateWasteTypeRequest,
  VerifySigCorrectiveActionRequest,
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

export const sigApi = {
  // ==========================================
  // 1. Events
  // ==========================================
  getEvents: (filter?: ListSigEventsFilter): Promise<SigEvent[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<SigEvent[]>(`/api/v1/sig/events${q}`);
  },

  getEvent: (id: string): Promise<SigEvent> => {
    return apiClient.get<SigEvent>(`/api/v1/sig/events/${id}`);
  },

  createEvent: (data: CreateSigEventRequest): Promise<SigEvent> => {
    return apiClient.post<SigEvent>('/api/v1/sig/events', data);
  },

  startInvestigation: (id: string): Promise<SigEvent> => {
    return apiClient.post<SigEvent>(`/api/v1/sig/events/${id}/investigation`);
  },

  requireActions: (id: string): Promise<SigEvent> => {
    return apiClient.post<SigEvent>(`/api/v1/sig/events/${id}/require-actions`);
  },

  dismissEvent: (
    id: string,
    data: DismissSigEventRequest,
  ): Promise<SigEvent> => {
    return apiClient.post<SigEvent>(`/api/v1/sig/events/${id}/dismiss`, data);
  },

  closeEvent: (id: string): Promise<SigEvent> => {
    return apiClient.post<SigEvent>(`/api/v1/sig/events/${id}/close`);
  },

  // ==========================================
  // 2. Corrective Actions
  // ==========================================
  getActions: (eventId?: string): Promise<SigCorrectiveAction[]> => {
    if (eventId) {
      return apiClient.get<SigCorrectiveAction[]>(
        `/api/v1/sig/events/${eventId}/actions`,
      );
    }
    return Promise.resolve([]);
  },

  getActionsByEvent: (eventId: string): Promise<SigCorrectiveAction[]> => {
    return apiClient.get<SigCorrectiveAction[]>(
      `/api/v1/sig/events/${eventId}/actions`,
    );
  },

  getAction: (id: string): Promise<SigCorrectiveAction> => {
    return apiClient.get<SigCorrectiveAction>(`/api/v1/sig/actions/${id}`);
  },

  createAction: (
    eventId: string,
    data: CreateSigCorrectiveActionRequest,
  ): Promise<SigCorrectiveAction> => {
    return apiClient.post<SigCorrectiveAction>(
      `/api/v1/sig/events/${eventId}/actions`,
      data,
    );
  },

  startAction: (id: string): Promise<SigCorrectiveAction> => {
    return apiClient.post<SigCorrectiveAction>(
      `/api/v1/sig/actions/${id}/start`,
    );
  },

  completeAction: (id: string): Promise<SigCorrectiveAction> => {
    return apiClient.post<SigCorrectiveAction>(
      `/api/v1/sig/actions/${id}/complete`,
    );
  },

  verifyAction: (
    id: string,
    data: VerifySigCorrectiveActionRequest,
  ): Promise<SigCorrectiveAction> => {
    return apiClient.post<SigCorrectiveAction>(
      `/api/v1/sig/actions/${id}/verify`,
      data,
    );
  },

  cancelAction: (
    id: string,
    data: CancelSigCorrectiveActionRequest,
  ): Promise<SigCorrectiveAction> => {
    return apiClient.post<SigCorrectiveAction>(
      `/api/v1/sig/actions/${id}/cancel`,
      data,
    );
  },

  // ==========================================
  // 3. Risk Assessments (IPERC)
  // ==========================================
  getRiskAssessments: (
    filter?: ListRiskAssessmentsFilter,
  ): Promise<SigRiskAssessment[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<SigRiskAssessment[]>(
      `/api/v1/sig/risk-assessments${q}`,
    );
  },

  getRiskAssessment: (id: string): Promise<SigRiskAssessment> => {
    return apiClient.get<SigRiskAssessment>(
      `/api/v1/sig/risk-assessments/${id}`,
    );
  },

  getActiveAssessment: (
    companyId: string,
    plantId: string,
    code: string,
    areaId?: string,
  ): Promise<SigRiskAssessment | null> => {
    const q = buildQuery({ companyId, plantId, areaId, code });
    return apiClient.get<SigRiskAssessment>(
      `/api/v1/sig/risk-assessments/active${q}`,
    );
  },

  createRiskAssessment: (
    data: CreateRiskAssessmentRequest,
  ): Promise<SigRiskAssessment> => {
    return apiClient.post<SigRiskAssessment>(
      '/api/v1/sig/risk-assessments',
      data,
    );
  },

  getAssessmentItems: (id: string): Promise<SigRiskAssessmentItem[]> => {
    return apiClient.get<SigRiskAssessmentItem[]>(
      `/api/v1/sig/risk-assessments/${id}/items`,
    );
  },

  getItems: (id: string): Promise<SigRiskAssessmentItem[]> => {
    return sigApi.getAssessmentItems(id);
  },

  addAssessmentItem: (
    id: string,
    data: AddRiskAssessmentItemRequest,
  ): Promise<SigRiskAssessmentItem> => {
    return apiClient.post<SigRiskAssessmentItem>(
      `/api/v1/sig/risk-assessments/${id}/items`,
      data,
    );
  },

  addItem: (
    id: string,
    data: AddRiskAssessmentItemRequest,
  ): Promise<SigRiskAssessmentItem> => {
    return sigApi.addAssessmentItem(id, data);
  },

  createRevision: (id: string): Promise<SigRiskAssessment> => {
    return apiClient.post<SigRiskAssessment>(
      `/api/v1/sig/risk-assessments/${id}/revision`,
    );
  },

  activateAssessment: (
    id: string,
    data: ActivateRiskAssessmentRequest,
  ): Promise<SigRiskAssessment> => {
    return sigApi.activateRiskAssessment(id, data);
  },

  activateRiskAssessment: (
    id: string,
    data: ActivateRiskAssessmentRequest,
  ): Promise<SigRiskAssessment> => {
    return apiClient.post<SigRiskAssessment>(
      `/api/v1/sig/risk-assessments/${id}/activate`,
      data,
    );
  },

  archiveAssessment: (id: string): Promise<SigRiskAssessment> => {
    return sigApi.archiveRiskAssessment(id);
  },

  archiveRiskAssessment: (id: string): Promise<SigRiskAssessment> => {
    return apiClient.post<SigRiskAssessment>(
      `/api/v1/sig/risk-assessments/${id}/archive`,
    );
  },

  // ==========================================
  // 4. PPE (Equipos de Protección Personal)
  // ==========================================
  getPpeDefinitions: (companyId?: string): Promise<SigPpeDefinition[]> => {
    const q = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    return apiClient.get<SigPpeDefinition[]>(`/api/v1/sig/ppe-definitions${q}`);
  },

  getPpeDefinition: (id: string): Promise<SigPpeDefinition> => {
    return apiClient.get<SigPpeDefinition>(`/api/v1/sig/ppe-definitions/${id}`);
  },

  createPpeDefinition: (
    data: CreatePpeDefinitionRequest,
  ): Promise<SigPpeDefinition> => {
    return apiClient.post<SigPpeDefinition>(
      '/api/v1/sig/ppe-definitions',
      data,
    );
  },

  updatePpeDefinition: (
    id: string,
    data: UpdatePpeDefinitionRequest,
  ): Promise<SigPpeDefinition> => {
    return apiClient.put<SigPpeDefinition>(
      `/api/v1/sig/ppe-definitions/${id}`,
      data,
    );
  },

  uploadPpeDefinitionImage: (
    id: string,
    file: File,
  ): Promise<SigPpeDefinition> => {
    const formData = new FormData();
    formData.append('file', file);
    return apiClient.post<SigPpeDefinition>(
      `/api/v1/sig/ppe-definitions/${id}/image`,
      formData,
    );
  },

  deletePpeDefinitionImage: (id: string): Promise<SigPpeDefinition> => {
    return apiClient.delete<SigPpeDefinition>(
      `/api/v1/sig/ppe-definitions/${id}/image`,
    );
  },

  getPpeAssignments: (
    companyId?: string,
    workerId?: string,
  ): Promise<SigPpeAssignment[]> => {
    const q = buildQuery({ companyId, workerId });
    return apiClient.get<SigPpeAssignment[]>(`/api/v1/sig/ppe-assignments${q}`);
  },

  getPpeAssignment: (id: string): Promise<SigPpeAssignment> => {
    return apiClient.get<SigPpeAssignment>(`/api/v1/sig/ppe-assignments/${id}`);
  },

  deliverPpe: (data: DeliverPpeRequest): Promise<SigPpeAssignment> => {
    return apiClient.post<SigPpeAssignment>(
      '/api/v1/sig/ppe-assignments/deliver',
      data,
    );
  },

  returnPpe: (id: string): Promise<SigPpeAssignment> => {
    return apiClient.post<SigPpeAssignment>(
      `/api/v1/sig/ppe-assignments/${id}/return`,
    );
  },

  replacePpe: (
    id: string,
    data: ReplacePpeRequest,
  ): Promise<SigPpeAssignment> => {
    return apiClient.post<SigPpeAssignment>(
      `/api/v1/sig/ppe-assignments/${id}/replace`,
      data,
    );
  },

  // ==========================================
  // 5. Waste Management (Residuos)
  // ==========================================
  getWasteTypes: (companyId?: string): Promise<SigWasteType[]> => {
    const q = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    return apiClient.get<SigWasteType[]>(`/api/v1/sig/waste-types${q}`);
  },

  getWasteType: (id: string): Promise<SigWasteType> => {
    return apiClient.get<SigWasteType>(`/api/v1/sig/waste-types/${id}`);
  },

  createWasteType: (data: CreateWasteTypeRequest): Promise<SigWasteType> => {
    return apiClient.post<SigWasteType>('/api/v1/sig/waste-types', data);
  },

  updateWasteType: (
    id: string,
    data: UpdateWasteTypeRequest,
  ): Promise<SigWasteType> => {
    return apiClient.put<SigWasteType>(`/api/v1/sig/waste-types/${id}`, data);
  },

  getWasteRecords: (
    filter?: ListWasteRecordsFilter,
  ): Promise<SigWasteRecord[]> => {
    const q = filter ? buildQuery(filter as Record<string, unknown>) : '';
    return apiClient.get<SigWasteRecord[]>(`/api/v1/sig/waste-records${q}`);
  },

  getWasteRecord: (id: string): Promise<SigWasteRecord> => {
    return apiClient.get<SigWasteRecord>(`/api/v1/sig/waste-records/${id}`);
  },

  recordWaste: (data: RecordWasteRequest): Promise<SigWasteRecord> => {
    return apiClient.post<SigWasteRecord>('/api/v1/sig/waste-records', data);
  },

  disposeWaste: (id: string): Promise<SigWasteRecord> => {
    return apiClient.post<SigWasteRecord>(
      `/api/v1/sig/waste-records/${id}/dispose`,
    );
  },

  cancelWaste: (
    id: string,
    data: CancelWasteRecordRequest,
  ): Promise<SigWasteRecord> => {
    return apiClient.post<SigWasteRecord>(
      `/api/v1/sig/waste-records/${id}/cancel`,
      data,
    );
  },
};
