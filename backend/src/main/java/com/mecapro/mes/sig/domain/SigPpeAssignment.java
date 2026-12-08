package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing the assignment and personal custody of a PPE by a worker.
 * Invariants:
 * - Evidence of actual physical delivery: warehouseMovementId is strictly NOT NULL (ADR-004).
 * - quantity must be greater than zero.
 * - Initial status is ACTIVE.
 * - EXPIRED is evaluated dynamically via {@link #effectiveStatus(LocalDate)}, not persisted.
 * - Valid state transitions: ACTIVE -> RETURNED, ACTIVE -> REPLACED. Terminal once returned or replaced.
 */
public class SigPpeAssignment {

    private final UUID id;
    private final UUID companyId;
    private final UUID workerId;
    private final UUID itemId;
    private final int quantity;
    private final Instant deliveredAt;
    private LocalDate expiresAt;
    private final UUID deliveredByUserId;
    private final UUID warehouseMovementId;
    private String notes;
    private SigPpeAssignmentStatus status;

    public SigPpeAssignment(
            UUID id,
            UUID companyId,
            UUID workerId,
            UUID itemId,
            int quantity,
            Instant deliveredAt,
            LocalDate expiresAt,
            UUID deliveredByUserId,
            UUID warehouseMovementId,
            String notes,
            SigPpeAssignmentStatus status
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.workerId = Objects.requireNonNull(workerId, "workerId must not be null");
        this.itemId = Objects.requireNonNull(itemId, "itemId must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than zero. Given: " + quantity);
        }
        this.quantity = quantity;
        this.deliveredAt = Objects.requireNonNull(deliveredAt, "deliveredAt must not be null");
        this.expiresAt = expiresAt;
        this.deliveredByUserId = Objects.requireNonNull(deliveredByUserId, "deliveredByUserId must not be null");
        this.warehouseMovementId = Objects.requireNonNull(warehouseMovementId, "warehouseMovementId must not be null");
        this.notes = notes;
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public static SigPpeAssignment create(
            UUID id,
            UUID companyId,
            UUID workerId,
            UUID itemId,
            int quantity,
            Instant deliveredAt,
            LocalDate expiresAt,
            UUID deliveredByUserId,
            UUID warehouseMovementId,
            String notes
    ) {
        return new SigPpeAssignment(
                id, companyId, workerId, itemId, quantity,
                deliveredAt, expiresAt, deliveredByUserId, warehouseMovementId,
                notes, SigPpeAssignmentStatus.ACTIVE
        );
    }

    public SigPpeEffectiveStatus effectiveStatus(LocalDate today) {
        Objects.requireNonNull(today, "today must not be null");
        return switch (status) {
            case RETURNED -> SigPpeEffectiveStatus.RETURNED;
            case REPLACED -> SigPpeEffectiveStatus.REPLACED;
            case ACTIVE -> (expiresAt != null && expiresAt.isBefore(today))
                    ? SigPpeEffectiveStatus.EXPIRED
                    : SigPpeEffectiveStatus.ACTIVE;
        };
    }

    public void markReturned() {
        if (status != SigPpeAssignmentStatus.ACTIVE) {
            throw new InvalidSigStateTransitionException("Cannot return PPE assignment with status: " + status);
        }
        this.status = SigPpeAssignmentStatus.RETURNED;
    }

    public void markReplaced() {
        if (status != SigPpeAssignmentStatus.ACTIVE) {
            throw new InvalidSigStateTransitionException("Cannot replace PPE assignment with status: " + status);
        }
        this.status = SigPpeAssignmentStatus.REPLACED;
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

    public UUID getItemId() {
        return itemId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public LocalDate getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDate expiresAt) {
        this.expiresAt = expiresAt;
    }

    public UUID getDeliveredByUserId() {
        return deliveredByUserId;
    }

    public UUID getWarehouseMovementId() {
        return warehouseMovementId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public SigPpeAssignmentStatus getStatus() {
        return status;
    }
}
