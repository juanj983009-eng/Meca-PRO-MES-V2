package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "sig_risk_assessments", schema = "app")
public class SigRiskAssessmentJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "plant_id", nullable = false)
    private UUID plantId;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(name = "code", length = 32, nullable = false)
    private String code;

    @Column(name = "name", length = 150, nullable = false)
    private String name;

    @Column(name = "revision_number", nullable = false)
    private int revisionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private SigRiskAssessmentStatus status;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "approved_by_user_id")
    private UUID approvedByUserId;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "created_by_user_id", nullable = false)
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigRiskAssessmentJpaEntity() {
    }

    public SigRiskAssessmentJpaEntity(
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
            UUID createdByUserId,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.plantId = plantId;
        this.areaId = areaId;
        this.code = code;
        this.name = name;
        this.revisionNumber = revisionNumber;
        this.status = status;
        this.effectiveFrom = effectiveFrom;
        this.approvedByUserId = approvedByUserId;
        this.activatedAt = activatedAt;
        this.createdByUserId = createdByUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setAreaId(UUID areaId) {
        this.areaId = areaId;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setRevisionNumber(int revisionNumber) {
        this.revisionNumber = revisionNumber;
    }

    public void setStatus(SigRiskAssessmentStatus status) {
        this.status = status;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }


    public void setApprovedByUserId(UUID approvedByUserId) {
        this.approvedByUserId = approvedByUserId;
    }

    public void setActivatedAt(Instant activatedAt) {
        this.activatedAt = activatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
