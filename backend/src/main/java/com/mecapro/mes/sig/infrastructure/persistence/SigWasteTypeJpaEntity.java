package com.mecapro.mes.sig.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sig_waste_types", schema = "app")
public class SigWasteTypeJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "code", length = 32, nullable = false)
    private String code;

    @Column(name = "name", length = 150, nullable = false)
    private String name;

    @Column(name = "hazardous", nullable = false)
    private boolean hazardous;

    @Column(name = "unit_of_measure", length = 16, nullable = false)
    private String unitOfMeasure;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigWasteTypeJpaEntity() {
    }

    public SigWasteTypeJpaEntity(
            UUID id,
            UUID companyId,
            String code,
            String name,
            boolean hazardous,
            String unitOfMeasure,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.code = code;
        this.name = name;
        this.hazardous = hazardous;
        this.unitOfMeasure = unitOfMeasure;
        this.active = active;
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

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isHazardous() {
        return hazardous;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public boolean isActive() {
        return active;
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

    public void setCode(String code) {
        this.code = code;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setHazardous(boolean hazardous) {
        this.hazardous = hazardous;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
