package com.mecapro.mes.sig.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sig_ppe_definitions", schema = "app")
public class SigPpeDefinitionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "replacement_days")
    private Integer replacementDays;

    @Column(name = "requires_return", nullable = false)
    private boolean requiresReturn;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "purpose", columnDefinition = "TEXT")
    private String purpose;

    @Column(name = "characteristics", columnDefinition = "TEXT")
    private String characteristics;

    @Column(name = "usage_recommendations", columnDefinition = "TEXT")
    private String usageRecommendations;

    @Column(name = "image_data")
    private byte[] imageData;

    @Column(name = "image_content_type", length = 64)
    private String imageContentType;

    @Column(name = "image_filename", length = 255)
    private String imageFilename;

    @Column(name = "image_updated_at")
    private Instant imageUpdatedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigPpeDefinitionJpaEntity() {
    }

    public SigPpeDefinitionJpaEntity(
            UUID id,
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.itemId = itemId;
        this.replacementDays = replacementDays;
        this.requiresReturn = requiresReturn;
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

    public UUID getItemId() {
        return itemId;
    }

    public Integer getReplacementDays() {
        return replacementDays;
    }

    public boolean isRequiresReturn() {
        return requiresReturn;
    }

    public boolean isActive() {
        return active;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getCharacteristics() {
        return characteristics;
    }

    public void setCharacteristics(String characteristics) {
        this.characteristics = characteristics;
    }

    public String getUsageRecommendations() {
        return usageRecommendations;
    }

    public void setUsageRecommendations(String usageRecommendations) {
        this.usageRecommendations = usageRecommendations;
    }

    public byte[] getImageData() {
        return imageData;
    }

    public void setImageData(byte[] imageData) {
        this.imageData = imageData;
    }

    public String getImageContentType() {
        return imageContentType;
    }

    public void setImageContentType(String imageContentType) {
        this.imageContentType = imageContentType;
    }

    public String getImageFilename() {
        return imageFilename;
    }

    public void setImageFilename(String imageFilename) {
        this.imageFilename = imageFilename;
    }

    public Instant getImageUpdatedAt() {
        return imageUpdatedAt;
    }

    public void setImageUpdatedAt(Instant imageUpdatedAt) {
        this.imageUpdatedAt = imageUpdatedAt;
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

    public void setReplacementDays(Integer replacementDays) {
        this.replacementDays = replacementDays;
    }

    public void setRequiresReturn(boolean requiresReturn) {
        this.requiresReturn = requiresReturn;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
