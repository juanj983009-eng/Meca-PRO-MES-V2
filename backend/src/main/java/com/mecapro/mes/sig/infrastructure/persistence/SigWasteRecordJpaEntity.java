package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigWasteStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sig_waste_records", schema = "app")
public class SigWasteRecordJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "plant_id", nullable = false)
    private UUID plantId;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(name = "waste_type_id", nullable = false)
    private UUID wasteTypeId;

    @Column(name = "quantity", precision = 14, scale = 3, nullable = false)
    private BigDecimal quantity;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "recorded_by_user_id", nullable = false)
    private UUID recordedByUserId;

    @Column(name = "disposed_at")
    private Instant disposedAt;

    @Column(name = "disposed_by_user_id")
    private UUID disposedByUserId;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by_user_id")
    private UUID cancelledByUserId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private SigWasteStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigWasteRecordJpaEntity() {
    }

    public SigWasteRecordJpaEntity(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID wasteTypeId,
            BigDecimal quantity,
            Instant recordedAt,
            UUID recordedByUserId,
            Instant disposedAt,
            UUID disposedByUserId,
            String cancellationReason,
            Instant cancelledAt,
            UUID cancelledByUserId,
            String notes,
            SigWasteStatus status,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.plantId = plantId;
        this.areaId = areaId;
        this.wasteTypeId = wasteTypeId;
        this.quantity = quantity;
        this.recordedAt = recordedAt;
        this.recordedByUserId = recordedByUserId;
        this.disposedAt = disposedAt;
        this.disposedByUserId = disposedByUserId;
        this.cancellationReason = cancellationReason;
        this.cancelledAt = cancelledAt;
        this.cancelledByUserId = cancelledByUserId;
        this.notes = notes;
        this.status = status;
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

    public UUID getWasteTypeId() {
        return wasteTypeId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public UUID getRecordedByUserId() {
        return recordedByUserId;
    }

    public Instant getDisposedAt() {
        return disposedAt;
    }

    public UUID getDisposedByUserId() {
        return disposedByUserId;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public UUID getCancelledByUserId() {
        return cancelledByUserId;
    }

    public String getNotes() {
        return notes;
    }

    public SigWasteStatus getStatus() {
        return status;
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

    public void setDisposedAt(Instant disposedAt) {
        this.disposedAt = disposedAt;
    }

    public void setDisposedByUserId(UUID disposedByUserId) {
        this.disposedByUserId = disposedByUserId;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public void setCancelledByUserId(UUID cancelledByUserId) {
        this.cancelledByUserId = cancelledByUserId;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public void setStatus(SigWasteStatus status) {
        this.status = status;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
