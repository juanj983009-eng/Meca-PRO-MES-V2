package com.mecapro.mes.warehouse.domain;

import com.mecapro.mes.warehouse.domain.exception.InvalidMovementException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import org.hibernate.Hibernate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "inventory_movements", schema = "app")
public class InventoryMovement {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "plant_id", nullable = false)
    private UUID plantId;

    @Column(name = "movement_number", length = 32, nullable = false)
    private String movementNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", length = 32, nullable = false)
    private InventoryMovementType movementType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private MovementStatus status = MovementStatus.POSTED;

    @Column(name = "reference_type", length = 32)
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "performed_by_user_id", nullable = false)
    private UUID performedByUserId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InventoryMovement() {
    }

    public InventoryMovement(UUID id, UUID companyId, UUID plantId, String movementNumber,
                             InventoryMovementType movementType, MovementStatus status,
                             String referenceType, UUID referenceId, String reason,
                             UUID performedByUserId, Instant occurredAt, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = Objects.requireNonNull(plantId, "plantId must not be null");
        if (movementNumber == null || movementNumber.isBlank()) {
            throw new IllegalArgumentException("movementNumber must not be blank");
        }
        this.movementNumber = movementNumber.trim();
        this.movementType = Objects.requireNonNull(movementType, "movementType must not be null");
        this.status = status != null ? status : MovementStatus.POSTED;
        this.referenceType = (referenceType != null && !referenceType.isBlank()) ? referenceType.trim() : null;
        this.referenceId = referenceId;

        if (movementType == InventoryMovementType.ADJUSTMENT_IN || movementType == InventoryMovementType.ADJUSTMENT_OUT) {
            if (reason == null || reason.trim().length() < 10) {
                throw new InvalidMovementException(
                        "Adjustment movement requires a reason with at least 10 characters"
                );
            }
        }
        this.reason = (reason != null && !reason.isBlank()) ? reason.trim() : null;
        this.performedByUserId = Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public void validateLineLocations(UUID fromLocationId, UUID toLocationId) {
        movementType.validateLocations(fromLocationId, toLocationId);
    }

    public InventoryMovementLine createLine(
            UUID lineId,
            int lineNumber,
            UUID itemId,
            UUID lotId,
            UUID fromLocationId,
            UUID toLocationId,
            BigDecimal quantity,
            Instant lineCreatedAt) {
        validateLineLocations(fromLocationId, toLocationId);
        return new InventoryMovementLine(
                lineId,
                this.id,
                lineNumber,
                itemId,
                lotId,
                fromLocationId,
                toLocationId,
                quantity,
                lineCreatedAt != null ? lineCreatedAt : Instant.now()
        );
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

    public String getMovementNumber() {
        return movementNumber;
    }

    public InventoryMovementType getMovementType() {
        return movementType;
    }

    public MovementStatus getStatus() {
        return status;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public String getReason() {
        return reason;
    }

    public UUID getPerformedByUserId() {
        return performedByUserId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        InventoryMovement that = (InventoryMovement) o;
        return getId() != null && Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
