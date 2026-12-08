package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidWasteOperationException;
import com.mecapro.mes.sig.domain.exception.InvalidWasteQuantityException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing an operational weighing and disposal record of industrial waste.
 * Invariants:
 * - quantity must be strictly greater than zero.
 * - Initial status is GENERATED.
 * - Transitions:
 *   * GENERATED -> DISPOSED (requires disposedByUserId and disposedAt). Terminal.
 *   * GENERATED -> CANCELLED (requires cancellationReason, cancelledByUserId and cancelledAt). Terminal.
 * - Physical deletion prohibited in normal operations (ADR-003).
 */
public class SigWasteRecord {

    private final UUID id;
    private final UUID companyId;
    private final UUID plantId;
    private final UUID areaId;
    private final UUID wasteTypeId;
    private final BigDecimal quantity;
    private final Instant recordedAt;
    private final UUID recordedByUserId;
    private Instant disposedAt;
    private UUID disposedByUserId;
    private String cancellationReason;
    private Instant cancelledAt;
    private UUID cancelledByUserId;
    private String notes;
    private SigWasteStatus status;

    public SigWasteRecord(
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
            SigWasteStatus status
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = Objects.requireNonNull(plantId, "plantId must not be null");
        this.areaId = areaId;
        this.wasteTypeId = Objects.requireNonNull(wasteTypeId, "wasteTypeId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidWasteQuantityException("quantity must be strictly greater than zero. Given: " + quantity);
        }
        this.quantity = quantity;
        this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        this.recordedByUserId = Objects.requireNonNull(recordedByUserId, "recordedByUserId must not be null");
        this.disposedAt = disposedAt;
        this.disposedByUserId = disposedByUserId;
        this.cancellationReason = cancellationReason;
        this.cancelledAt = cancelledAt;
        this.cancelledByUserId = cancelledByUserId;
        this.notes = notes;
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public static SigWasteRecord create(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID wasteTypeId,
            BigDecimal quantity,
            Instant recordedAt,
            UUID recordedByUserId,
            String notes
    ) {
        return new SigWasteRecord(
                id, companyId, plantId, areaId, wasteTypeId, quantity,
                recordedAt, recordedByUserId, null, null, null, null, null,
                notes, SigWasteStatus.GENERATED
        );
    }

    public void recordDisposal(UUID disposedByUserId, Instant disposedAt) {
        if (status != SigWasteStatus.GENERATED) {
            throw new InvalidWasteOperationException("Cannot dispose waste record in status: " + status);
        }
        this.disposedByUserId = Objects.requireNonNull(disposedByUserId, "disposedByUserId must not be null");
        this.disposedAt = Objects.requireNonNull(disposedAt, "disposedAt must not be null");
        this.status = SigWasteStatus.DISPOSED;
    }

    public void cancel(UUID cancelledByUserId, Instant cancelledAt, String cancellationReason) {
        if (status != SigWasteStatus.GENERATED) {
            throw new InvalidWasteOperationException("Cannot cancel waste record in status: " + status);
        }
        this.cancelledByUserId = Objects.requireNonNull(cancelledByUserId, "cancelledByUserId must not be null");
        this.cancelledAt = Objects.requireNonNull(cancelledAt, "cancelledAt must not be null");
        if (cancellationReason == null || cancellationReason.trim().isEmpty()) {
            throw new IllegalArgumentException("cancellationReason must not be blank");
        }
        this.cancellationReason = cancellationReason.trim();
        this.status = SigWasteStatus.CANCELLED;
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

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public SigWasteStatus getStatus() {
        return status;
    }
}
