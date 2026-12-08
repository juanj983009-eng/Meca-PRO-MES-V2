import { describe, it, expect, beforeEach, vi } from 'vitest';
import { sigApi } from './sigApi';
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
  RecordWasteRequest,
  ReplacePpeRequest,
  UpdatePpeDefinitionRequest,
  UpdateWasteTypeRequest,
  VerifySigCorrectiveActionRequest,
} from './types';

describe('sigApi client', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  // ==========================================================================
  // 1. Events
  // ==========================================================================
  describe('Events', () => {
    it('getEvents without filter calls /api/v1/sig/events', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getEvents();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/events');
    });

    it('getEvents with filter calls /api/v1/sig/events with query string', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getEvents({
        companyId: 'comp-1',
        plantId: 'plant-1',
        type: 'INCIDENT',
        severity: 'HIGH',
        status: 'REPORTED',
      });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/events?companyId=comp-1&plantId=plant-1&type=INCIDENT&severity=HIGH&status=REPORTED',
      );
    });

    it('getEvent calls /api/v1/sig/events/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'ev-1' });
      await sigApi.getEvent('ev-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/events/ev-1');
    });

    it('createEvent posts to /api/v1/sig/events', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ev-1' });
      const payload: CreateSigEventRequest = {
        companyId: 'comp-1',
        plantId: 'plant-1',
        type: 'INCIDENT',
        severity: 'MEDIUM',
        title: 'Derrame menor de refrigerante',
        description: 'Fuga en el torno CNC #2',
        occurredAt: '2026-10-22T08:30:00Z',
      };
      await sigApi.createEvent(payload);
      expect(postSpy).toHaveBeenCalledWith('/api/v1/sig/events', payload);
    });

    it('startInvestigation posts to /api/v1/sig/events/{id}/investigation', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ev-1' });
      await sigApi.startInvestigation('ev-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/events/ev-1/investigation',
      );
    });

    it('requireActions posts to /api/v1/sig/events/{id}/require-actions', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ev-1' });
      await sigApi.requireActions('ev-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/events/ev-1/require-actions',
      );
    });

    it('closeEvent posts to /api/v1/sig/events/{id}/close', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ev-1' });
      await sigApi.closeEvent('ev-1');
      expect(postSpy).toHaveBeenCalledWith('/api/v1/sig/events/ev-1/close');
    });

    it('dismissEvent posts to /api/v1/sig/events/{id}/dismiss', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ev-1' });
      const payload: DismissSigEventRequest = {
        reason:
          'Falsa alarma generada durante mantenimiento preventivo planificado',
      };
      await sigApi.dismissEvent('ev-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/events/ev-1/dismiss',
        payload,
      );
    });
  });

  // ==========================================================================
  // 2. Corrective Actions
  // ==========================================================================
  describe('Corrective Actions', () => {
    it('getActions without eventId returns empty array', async () => {
      const res = await sigApi.getActions();
      expect(res).toEqual([]);
    });

    it('getActions with eventId calls /api/v1/sig/events/{eventId}/actions', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getActions('ev-123');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/events/ev-123/actions');
    });

    it('getActionsByEvent calls /api/v1/sig/events/{eventId}/actions', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getActionsByEvent('ev-123');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/events/ev-123/actions');
    });

    it('getAction calls /api/v1/sig/actions/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'act-1' });
      await sigApi.getAction('act-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/actions/act-1');
    });

    it('createAction posts to /api/v1/sig/events/{eventId}/actions', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'act-1' });
      const payload: CreateSigCorrectiveActionRequest = {
        description: 'Sustituir manguera de alimentación',
        responsibleWorkerId: 'worker-1',
        dueDate: '2026-10-30',
      };
      await sigApi.createAction('ev-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/events/ev-1/actions',
        payload,
      );
    });

    it('startAction posts to /api/v1/sig/actions/{id}/start', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'act-1' });
      await sigApi.startAction('act-1');
      expect(postSpy).toHaveBeenCalledWith('/api/v1/sig/actions/act-1/start');
    });

    it('completeAction posts to /api/v1/sig/actions/{id}/complete', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'act-1' });
      await sigApi.completeAction('act-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/actions/act-1/complete',
      );
    });

    it('verifyAction posts to /api/v1/sig/actions/{id}/verify', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'act-1' });
      const payload: VerifySigCorrectiveActionRequest = {
        verificationNotes: 'Se inspeccionó la instalación y no presenta fugas',
      };
      await sigApi.verifyAction('act-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/actions/act-1/verify',
        payload,
      );
    });

    it('cancelAction posts to /api/v1/sig/actions/{id}/cancel', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'act-1' });
      const payload: CancelSigCorrectiveActionRequest = {
        reason: 'Equipo reemplazado por nueva unidad',
      };
      await sigApi.cancelAction('act-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/actions/act-1/cancel',
        payload,
      );
    });
  });

  // ==========================================================================
  // 3. IPERC
  // ==========================================================================
  describe('Risk Assessment (IPERC)', () => {
    it('getRiskAssessments without filter calls /api/v1/sig/risk-assessments', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getRiskAssessments();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/risk-assessments');
    });

    it('getRiskAssessments with filter calls /api/v1/sig/risk-assessments with query params', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getRiskAssessments({
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
      });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments?companyId=comp-1&plantId=plant-1&areaId=area-1',
      );
    });

    it('getRiskAssessment calls /api/v1/sig/risk-assessments/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'iperc-1' });
      await sigApi.getRiskAssessment('iperc-1');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1',
      );
    });

    it('getActiveAssessment calls /api/v1/sig/risk-assessments/active', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'iperc-1' });
      await sigApi.getActiveAssessment(
        'comp-1',
        'plant-1',
        'IPERC-001',
        'area-1',
      );
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/active?companyId=comp-1&plantId=plant-1&areaId=area-1&code=IPERC-001',
      );
    });

    it('createRiskAssessment posts to /api/v1/sig/risk-assessments', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'iperc-1' });
      const payload: CreateRiskAssessmentRequest = {
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
        code: 'IPERC-001',
        name: 'Matriz IPERC Mecanizado',
      };
      await sigApi.createRiskAssessment(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments',
        payload,
      );
    });

    it('getAssessmentItems calls /api/v1/sig/risk-assessments/{id}/items', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getAssessmentItems('iperc-1');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1/items',
      );
    });

    it('addItem posts to /api/v1/sig/risk-assessments/{id}/items', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'item-1' });
      const payload: AddRiskAssessmentItemRequest = {
        processName: 'Torneado',
        activity: 'Mecanizado de ejes',
        routine: true,
        hazard: 'Virutas incandescentes',
        risk: 'Quemaduras y proyección a la vista',
        existingControls: 'Lentes de seguridad',
        proposedControls: 'Guarda protectora acrílica',
        probability: 3,
        severity: 4,
      };
      await sigApi.addItem('iperc-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1/items',
        payload,
      );
    });

    it('createRevision posts to /api/v1/sig/risk-assessments/{id}/revision', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'iperc-rev-2' });
      await sigApi.createRevision('iperc-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1/revision',
      );
    });

    it('activateRiskAssessment posts to /api/v1/sig/risk-assessments/{id}/activate', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'iperc-1' });
      const payload: ActivateRiskAssessmentRequest = {
        effectiveFrom: '2026-10-23',
      };
      await sigApi.activateRiskAssessment('iperc-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1/activate',
        payload,
      );
    });

    it('archiveRiskAssessment posts to /api/v1/sig/risk-assessments/{id}/archive', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'iperc-1' });
      await sigApi.archiveRiskAssessment('iperc-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/risk-assessments/iperc-1/archive',
      );
    });
  });

  // ==========================================================================
  // 4. PPE
  // ==========================================================================
  describe('PPE Management', () => {
    it('getPpeDefinitions calls /api/v1/sig/ppe-definitions', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getPpeDefinitions('comp-1');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-definitions?companyId=comp-1',
      );
    });

    it('getPpeDefinition calls /api/v1/sig/ppe-definitions/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'def-1' });
      await sigApi.getPpeDefinition('def-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/ppe-definitions/def-1');
    });

    it('createPpeDefinition posts to /api/v1/sig/ppe-definitions', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'ppe-def-1' });
      const payload: CreatePpeDefinitionRequest = {
        companyId: 'comp-1',
        itemId: 'item-100',
        replacementDays: 180,
        requiresReturn: true,
        active: true,
      };
      await sigApi.createPpeDefinition(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-definitions',
        payload,
      );
    });

    it('updatePpeDefinition puts to /api/v1/sig/ppe-definitions/{id}', async () => {
      const putSpy = vi
        .spyOn(apiClient, 'put')
        .mockResolvedValue({ id: 'ppe-def-1' });
      const payload: UpdatePpeDefinitionRequest = {
        replacementDays: 90,
        requiresReturn: false,
        active: true,
      };
      await sigApi.updatePpeDefinition('ppe-def-1', payload);
      expect(putSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-definitions/ppe-def-1',
        payload,
      );
    });

    it('getPpeAssignments calls /api/v1/sig/ppe-assignments', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getPpeAssignments('comp-1', 'worker-5');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-assignments?companyId=comp-1&workerId=worker-5',
      );
    });

    it('getPpeAssignment calls /api/v1/sig/ppe-assignments/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'asgn-1' });
      await sigApi.getPpeAssignment('asgn-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/ppe-assignments/asgn-1');
    });

    it('deliverPpe posts to /api/v1/sig/ppe-assignments/deliver', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'asgn-1' });
      const payload: DeliverPpeRequest = {
        companyId: 'comp-1',
        workerId: 'worker-1',
        ppeDefinitionId: 'def-1',
        sourceLocationId: 'loc-1',
        quantity: 1,
        expiresAt: '2027-04-20',
        notes: 'Entrega inicial de casco',
      };
      await sigApi.deliverPpe(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-assignments/deliver',
        payload,
      );
    });

    it('returnPpe posts to /api/v1/sig/ppe-assignments/{id}/return', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'asgn-1' });
      await sigApi.returnPpe('asgn-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-assignments/asgn-1/return',
      );
    });

    it('replacePpe posts to /api/v1/sig/ppe-assignments/{id}/replace', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'asgn-2' });
      const payload: ReplacePpeRequest = {
        sourceLocationId: 'loc-1',
        quantity: 1,
        expiresAt: '2027-10-20',
        notes: 'Reemplazo por desgaste',
      };
      await sigApi.replacePpe('asgn-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/ppe-assignments/asgn-1/replace',
        payload,
      );
    });
  });

  // ==========================================================================
  // 5. Waste
  // ==========================================================================
  describe('Waste Management', () => {
    it('getWasteTypes calls /api/v1/sig/waste-types', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getWasteTypes('comp-1');
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-types?companyId=comp-1',
      );
    });

    it('getWasteType calls /api/v1/sig/waste-types/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'wt-1' });
      await sigApi.getWasteType('wt-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/waste-types/wt-1');
    });

    it('createWasteType posts to /api/v1/sig/waste-types', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'wt-1' });
      const payload: CreateWasteTypeRequest = {
        companyId: 'comp-1',
        code: 'RES-ACEITE',
        name: 'Aceite usado',
        hazardous: true,
        unitOfMeasure: 'LITROS',
        active: true,
      };
      await sigApi.createWasteType(payload);
      expect(postSpy).toHaveBeenCalledWith('/api/v1/sig/waste-types', payload);
    });

    it('updateWasteType puts to /api/v1/sig/waste-types/{id}', async () => {
      const putSpy = vi
        .spyOn(apiClient, 'put')
        .mockResolvedValue({ id: 'wt-1' });
      const payload: UpdateWasteTypeRequest = {
        name: 'Aceite dieléctrico residual',
        hazardous: true,
        active: false,
      };
      await sigApi.updateWasteType('wt-1', payload);
      expect(putSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-types/wt-1',
        payload,
      );
    });

    it('getWasteRecords without filter calls /api/v1/sig/waste-records', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getWasteRecords();
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/waste-records');
    });

    it('getWasteRecords with filter calls /api/v1/sig/waste-records with query string', async () => {
      const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue([]);
      await sigApi.getWasteRecords({
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
        status: 'GENERATED',
      });
      expect(getSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-records?companyId=comp-1&plantId=plant-1&areaId=area-1&status=GENERATED',
      );
    });

    it('getWasteRecord calls /api/v1/sig/waste-records/{id}', async () => {
      const getSpy = vi
        .spyOn(apiClient, 'get')
        .mockResolvedValue({ id: 'wr-1' });
      await sigApi.getWasteRecord('wr-1');
      expect(getSpy).toHaveBeenCalledWith('/api/v1/sig/waste-records/wr-1');
    });

    it('recordWaste posts to /api/v1/sig/waste-records', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'wr-1' });
      const payload: RecordWasteRequest = {
        companyId: 'comp-1',
        plantId: 'plant-1',
        areaId: 'area-1',
        wasteTypeId: 'wt-1',
        quantity: 25.5,
        notes: 'Generado en cambio de refrigerante de fresadora',
      };
      await sigApi.recordWaste(payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-records',
        payload,
      );
    });

    it('disposeWaste posts to /api/v1/sig/waste-records/{id}/dispose', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'wr-1' });
      await sigApi.disposeWaste('wr-1');
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-records/wr-1/dispose',
      );
    });

    it('cancelWaste posts to /api/v1/sig/waste-records/{id}/cancel', async () => {
      const postSpy = vi
        .spyOn(apiClient, 'post')
        .mockResolvedValue({ id: 'wr-1' });
      const payload: CancelWasteRecordRequest = {
        reason: 'Error en pesaje inicial de cilindro',
      };
      await sigApi.cancelWaste('wr-1', payload);
      expect(postSpy).toHaveBeenCalledWith(
        '/api/v1/sig/waste-records/wr-1/cancel',
        payload,
      );
    });
  });
});
