package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeDefinition;
import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Explicit bidirectional mapper between pure domain entities and JPA persistence entities.
 * Preserves domain purity without requiring JPA annotations in the domain model.
 */
@Component
public class SigPersistenceMapper {

    // -------------------------------------------------------------------------
    // 1. SigEvent
    // -------------------------------------------------------------------------
    public SigEventJpaEntity toJpaEntity(SigEvent domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigEventJpaEntity toJpaEntity(SigEvent domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigEventJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getWorkstationId(),
                domain.getMachineId(),
                domain.getAffectedWorkerId(),
                domain.getReportedByUserId(),
                domain.getInvestigatedByUserId(),
                domain.getType(),
                domain.getSeverity(),
                domain.getStatus(),
                domain.getOccurredAt(),
                domain.getReportedAt(),
                domain.getTitle(),
                domain.getDescription(),
                domain.getImmediateAction(),
                domain.getInvestigationNotes(),
                domain.getClosedAt(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigEvent toDomain(SigEventJpaEntity jpa) {
        return SigEvent.reconstitute(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getPlantId(),
                jpa.getAreaId(),
                jpa.getWorkstationId(),
                jpa.getMachineId(),
                jpa.getAffectedWorkerId(),
                jpa.getReportedByUserId(),
                jpa.getInvestigatedByUserId(),
                jpa.getType(),
                jpa.getSeverity(),
                jpa.getStatus(),
                jpa.getOccurredAt(),
                jpa.getReportedAt(),
                jpa.getTitle(),
                jpa.getDescription(),
                jpa.getImmediateAction(),
                jpa.getInvestigationNotes(),
                jpa.getClosedAt()
        );
    }

    // -------------------------------------------------------------------------
    // 2. SigCorrectiveAction
    // -------------------------------------------------------------------------
    public SigCorrectiveActionJpaEntity toJpaEntity(SigCorrectiveAction domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigCorrectiveActionJpaEntity toJpaEntity(SigCorrectiveAction domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigCorrectiveActionJpaEntity(
                domain.getId(),
                domain.getEventId(),
                domain.getDescription(),
                domain.getResponsibleWorkerId(),
                domain.getAssignedByUserId(),
                domain.getDueDate(),
                domain.getStatus(),
                domain.getCompletedAt(),
                domain.getVerifiedAt(),
                domain.getVerifiedByUserId(),
                domain.getVerificationNotes(),
                domain.getCancellationReason(),
                domain.getCancelledAt(),
                domain.getCancelledByUserId(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigCorrectiveAction toDomain(SigCorrectiveActionJpaEntity jpa) {
        return SigCorrectiveAction.reconstitute(
                jpa.getId(),
                jpa.getEventId(),
                jpa.getDescription(),
                jpa.getResponsibleWorkerId(),
                jpa.getAssignedByUserId(),
                jpa.getDueDate(),
                jpa.getStatus(),
                jpa.getCompletedAt(),
                jpa.getVerifiedAt(),
                jpa.getVerifiedByUserId(),
                jpa.getVerificationNotes(),
                jpa.getCancellationReason(),
                jpa.getCancelledAt(),
                jpa.getCancelledByUserId()
        );
    }

    // -------------------------------------------------------------------------
    // 3. SigRiskAssessment
    // -------------------------------------------------------------------------
    public SigRiskAssessmentJpaEntity toJpaEntity(SigRiskAssessment domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigRiskAssessmentJpaEntity toJpaEntity(SigRiskAssessment domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigRiskAssessmentJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getCode(),
                domain.getName(),
                domain.getRevisionNumber(),
                domain.getStatus(),
                domain.getEffectiveFrom(),
                domain.getApprovedByUserId(),
                domain.getActivatedAt(),
                domain.getCreatedByUserId(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigRiskAssessment toDomain(SigRiskAssessmentJpaEntity jpa) {
        return SigRiskAssessment.reconstitute(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getPlantId(),
                jpa.getAreaId(),
                jpa.getCode(),
                jpa.getName(),
                jpa.getRevisionNumber(),
                jpa.getStatus(),
                jpa.getEffectiveFrom(),
                jpa.getApprovedByUserId(),
                jpa.getActivatedAt(),
                jpa.getCreatedByUserId()
        );
    }

    // -------------------------------------------------------------------------
    // 4. SigRiskAssessmentItem
    // -------------------------------------------------------------------------
    public SigRiskAssessmentItemJpaEntity toJpaEntity(SigRiskAssessmentItem domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigRiskAssessmentItemJpaEntity toJpaEntity(SigRiskAssessmentItem domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigRiskAssessmentItemJpaEntity(
                domain.getId(),
                domain.getAssessmentId(),
                domain.getSequenceNo(),
                domain.getProcessName(),
                domain.getActivity(),
                domain.isRoutine(),
                domain.getHazard(),
                domain.getRisk(),
                domain.getExistingControls(),
                domain.getProposedControls(),
                domain.getProbability(),
                domain.getSeverity(),
                domain.getRiskScore(),
                domain.getRiskLevel(),
                domain.getResponsibleUserId(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigRiskAssessmentItem toDomain(SigRiskAssessmentItemJpaEntity jpa) {
        return new SigRiskAssessmentItem(
                jpa.getId(),
                jpa.getAssessmentId(),
                jpa.getSequenceNo(),
                jpa.getProcessName(),
                jpa.getActivity(),
                jpa.isRoutine(),
                jpa.getHazard(),
                jpa.getRisk(),
                jpa.getExistingControls(),
                jpa.getProposedControls(),
                jpa.getProbability(),
                jpa.getSeverity(),
                jpa.getResponsibleUserId()
        );
    }

    // -------------------------------------------------------------------------
    // 5. SigPpeDefinition
    // -------------------------------------------------------------------------
    public SigPpeDefinitionJpaEntity toJpaEntity(SigPpeDefinition domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigPpeDefinitionJpaEntity toJpaEntity(SigPpeDefinition domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        SigPpeDefinitionJpaEntity entity = new SigPpeDefinitionJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getItemId(),
                domain.getReplacementDays(),
                domain.isRequiresReturn(),
                domain.isActive(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
        entity.setPurpose(domain.getPurpose());
        entity.setCharacteristics(domain.getCharacteristics());
        entity.setUsageRecommendations(domain.getUsageRecommendations());
        return entity;
    }

    public SigPpeDefinition toDomain(SigPpeDefinitionJpaEntity jpa) {
        return new SigPpeDefinition(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getItemId(),
                jpa.getReplacementDays(),
                jpa.isRequiresReturn(),
                jpa.isActive(),
                jpa.getPurpose(),
                jpa.getCharacteristics(),
                jpa.getUsageRecommendations()
        );
    }

    // -------------------------------------------------------------------------
    // 6. SigPpeAssignment
    // -------------------------------------------------------------------------
    public SigPpeAssignmentJpaEntity toJpaEntity(SigPpeAssignment domain, UUID ppeDefinitionId) {
        return toJpaEntity(domain, ppeDefinitionId, null, null, null);
    }

    public SigPpeAssignmentJpaEntity toJpaEntity(SigPpeAssignment domain, UUID ppeDefinitionId, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigPpeAssignmentJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getWorkerId(),
                ppeDefinitionId,
                domain.getItemId(),
                domain.getWarehouseMovementId(),
                BigDecimal.valueOf(domain.getQuantity()),
                domain.getDeliveredAt(),
                domain.getExpiresAt(),
                domain.getDeliveredByUserId(),
                domain.getStatus(),
                domain.getNotes(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigPpeAssignment toDomain(SigPpeAssignmentJpaEntity jpa) {
        return new SigPpeAssignment(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getWorkerId(),
                jpa.getItemId(),
                jpa.getQuantity().intValue(),
                jpa.getDeliveredAt(),
                jpa.getExpiresAt(),
                jpa.getDeliveredByUserId(),
                jpa.getWarehouseMovementId(),
                jpa.getNotes(),
                jpa.getStatus()
        );
    }

    // -------------------------------------------------------------------------
    // 7. SigWasteType
    // -------------------------------------------------------------------------
    public SigWasteTypeJpaEntity toJpaEntity(SigWasteType domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigWasteTypeJpaEntity toJpaEntity(SigWasteType domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigWasteTypeJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getCode(),
                domain.getName(),
                domain.isHazardous(),
                domain.getUnitOfMeasure(),
                domain.isActive(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigWasteType toDomain(SigWasteTypeJpaEntity jpa) {
        return new SigWasteType(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getCode(),
                jpa.getName(),
                jpa.isHazardous(),
                jpa.getUnitOfMeasure(),
                jpa.isActive()
        );
    }

    // -------------------------------------------------------------------------
    // 8. SigWasteRecord
    // -------------------------------------------------------------------------
    public SigWasteRecordJpaEntity toJpaEntity(SigWasteRecord domain) {
        return toJpaEntity(domain, null, null, null);
    }

    public SigWasteRecordJpaEntity toJpaEntity(SigWasteRecord domain, Instant createdAt, Instant updatedAt, Long version) {
        Instant now = Instant.now();
        return new SigWasteRecordJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getWasteTypeId(),
                domain.getQuantity(),
                domain.getRecordedAt(),
                domain.getRecordedByUserId(),
                domain.getDisposedAt(),
                domain.getDisposedByUserId(),
                domain.getCancellationReason(),
                domain.getCancelledAt(),
                domain.getCancelledByUserId(),
                domain.getNotes(),
                domain.getStatus(),
                createdAt != null ? createdAt : now,
                updatedAt != null ? updatedAt : now,
                version
        );
    }

    public SigWasteRecord toDomain(SigWasteRecordJpaEntity jpa) {
        return new SigWasteRecord(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getPlantId(),
                jpa.getAreaId(),
                jpa.getWasteTypeId(),
                jpa.getQuantity(),
                jpa.getRecordedAt(),
                jpa.getRecordedByUserId(),
                jpa.getDisposedAt(),
                jpa.getDisposedByUserId(),
                jpa.getCancellationReason(),
                jpa.getCancelledAt(),
                jpa.getCancelledByUserId(),
                jpa.getNotes(),
                jpa.getStatus()
        );
    }
}
