package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "sig_ppe_assignments", schema = "app")
public class SigPpeAssignmentJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "worker_id", nullable = false)
    private UUID workerId;

    @Column(name = "ppe_definition_id", nullable = false)
    private UUID ppeDefinitionId;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "warehouse_movement_id", nullable = false)
    private UUID warehouseMovementId;

    @Column(name = "quantity", precision = 14, scale = 3, nullable = false)
    private BigDecimal quantity;

    @Column(name = "delivered_at", nullable = false)
    private Instant deliveredAt;

    @Column(name = "expires_at")
    private LocalDate expiresAt;

    @Column(name = "delivered_by_user_id", nullable = false)
    private UUID deliveredByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private SigPpeAssignmentStatus status;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigPpeAssignmentJpaEntity() {
    }

    public SigPpeAssignmentJpaEntity(
            UUID id,
            UUID companyId,
            UUID workerId,
            UUID ppeDefinitionId,
            UUID itemId,
            UUID warehouseMovementId,
            BigDecimal quantity,
            Instant deliveredAt,
            LocalDate expiresAt,
            UUID deliveredByUserId,
            SigPpeAssignmentStatus status,
            String notes,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.workerId = workerId;
        this.ppeDefinitionId = ppeDefinitionId;
        this.itemId = itemId;
        this.warehouseMovementId = warehouseMovementId;
        this.quantity = quantity;
        this.deliveredAt = deliveredAt;
        this.expiresAt = expiresAt;
        this.deliveredByUserId = deliveredByUserId;
        this.status = status;
        this.notes = notes;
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

    public UUID getWorkerId() {
        return workerId;
    }

    public UUID getPpeDefinitionId() {
        return ppeDefinitionId;
    }

    public UUID getItemId() {
        return itemId;
    }

    public UUID getWarehouseMovementId() {
        return warehouseMovementId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public LocalDate getExpiresAt() {
        return expiresAt;
    }

    public UUID getDeliveredByUserId() {
        return deliveredByUserId;
    }

    public SigPpeAssignmentStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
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

    public void setExpiresAt(LocalDate expiresAt) {
        this.expiresAt = expiresAt;
    }

    public void setStatus(SigPpeAssignmentStatus status) {
        this.status = status;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
