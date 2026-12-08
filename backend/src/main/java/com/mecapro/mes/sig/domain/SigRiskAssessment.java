package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.ImmutableRiskAssessmentException;
import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public class SigRiskAssessment {

    private final UUID id;
    private final UUID companyId;
    private final UUID plantId;
    private UUID areaId;
    private String code;
    private String name;
    private final int revisionNumber;
    private SigRiskAssessmentStatus status;
    private LocalDate effectiveFrom;
    private UUID approvedByUserId;
    private Instant activatedAt;
    private final UUID createdByUserId;

    protected SigRiskAssessment(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            String code,
            String name,
            int revisionNumber,
            SigRiskAssessmentStatus status,
            UUID createdByUserId
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = Objects.requireNonNull(plantId, "plantId must not be null");
        this.areaId = areaId;

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        this.code = code.trim();

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        this.name = name.trim();

        if (revisionNumber < 1) {
            throw new IllegalArgumentException("revisionNumber must be at least 1. Given: " + revisionNumber);
        }
        this.revisionNumber = revisionNumber;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdByUserId = Objects.requireNonNull(createdByUserId, "createdByUserId must not be null");
    }

    public static SigRiskAssessment create(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            String code,
            String name,
            int revisionNumber,
            UUID createdByUserId
    ) {
        return new SigRiskAssessment(
                id, companyId, plantId, areaId, code, name, revisionNumber, SigRiskAssessmentStatus.DRAFT, createdByUserId
        );
    }

    public static SigRiskAssessment reconstitute(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            String code,
            String name,
            int revisionNumber,
            SigRiskAssessmentStatus status,
            LocalDate effectiveFrom,
            UUID approvedByUserId,
            Instant activatedAt,
            UUID createdByUserId
    ) {
        SigRiskAssessment assessment = new SigRiskAssessment(
                id, companyId, plantId, areaId, code, name, revisionNumber, status, createdByUserId
        );
        if (status == SigRiskAssessmentStatus.ACTIVE || status == SigRiskAssessmentStatus.SUPERSEDED || status == SigRiskAssessmentStatus.ARCHIVED) {
            Objects.requireNonNull(approvedByUserId, "approvedByUserId must not be null for activated assessment");
            Objects.requireNonNull(effectiveFrom, "effectiveFrom must not be null for activated assessment");
            Objects.requireNonNull(activatedAt, "activatedAt must not be null for activated assessment");
        } else if (status == SigRiskAssessmentStatus.DRAFT) {
            if (approvedByUserId != null || activatedAt != null) {
                throw new IllegalArgumentException("DRAFT assessment cannot have approval or activation metadata");
            }
        }
        assessment.effectiveFrom = effectiveFrom;
        assessment.approvedByUserId = approvedByUserId;
        assessment.activatedAt = activatedAt;
        return assessment;
    }

    public void activate(UUID approvedByUserId, LocalDate effectiveFrom, Instant activatedAt) {
        if (status != SigRiskAssessmentStatus.DRAFT) {
            throw new InvalidSigStateTransitionException("Cannot activate assessment from status: " + status);
        }
        this.approvedByUserId = Objects.requireNonNull(approvedByUserId, "approvedByUserId must not be null");
        this.effectiveFrom = Objects.requireNonNull(effectiveFrom, "effectiveFrom must not be null");
        this.activatedAt = Objects.requireNonNull(activatedAt, "activatedAt must not be null");
        this.status = SigRiskAssessmentStatus.ACTIVE;
    }

    public void supersede() {
        if (status != SigRiskAssessmentStatus.ACTIVE) {
            throw new InvalidSigStateTransitionException("Cannot supersede assessment from status: " + status);
        }
        this.status = SigRiskAssessmentStatus.SUPERSEDED;
    }

    public void archive() {
        if (status != SigRiskAssessmentStatus.SUPERSEDED && status != SigRiskAssessmentStatus.ACTIVE) {
            throw new InvalidSigStateTransitionException("Cannot archive assessment from status: " + status);
        }
        this.status = SigRiskAssessmentStatus.ARCHIVED;
    }

    private void checkMutable() {
        if (status == SigRiskAssessmentStatus.ACTIVE) {
            throw new ImmutableRiskAssessmentException("ACTIVE assessment is immutable. Create a new revision instead.");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getPlantId() {
        return plantId;
    }

    public UUID getAreaId() {
        return areaId;
    }

    public void setAreaId(UUID areaId) {
        checkMutable();
        this.areaId = areaId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        checkMutable();
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        this.code = code.trim();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        checkMutable();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        this.name = name.trim();
    }

    public int getRevisionNumber() {
        return revisionNumber;
    }

    public SigRiskAssessmentStatus getStatus() {
        return status;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }


    public UUID getApprovedByUserId() {
        return approvedByUserId;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }
}
