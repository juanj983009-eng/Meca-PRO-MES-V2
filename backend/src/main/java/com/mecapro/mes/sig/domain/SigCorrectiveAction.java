package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public class SigCorrectiveAction {

    private final UUID id;
    private final UUID eventId;
    private String description;
    private UUID responsibleWorkerId;
    private final UUID assignedByUserId;
    private UUID verifiedByUserId;
    private LocalDate dueDate;
    private SigCorrectiveActionStatus status;
    private Instant completedAt;
    private Instant verifiedAt;
    private String verificationNotes;
    private String cancellationReason;
    private Instant cancelledAt;
    private UUID cancelledByUserId;

    protected SigCorrectiveAction(
            UUID id,
            UUID eventId,
            String description,
            UUID responsibleWorkerId,
            UUID assignedByUserId,
            LocalDate dueDate,
            SigCorrectiveActionStatus status
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.eventId = Objects.requireNonNull(eventId, "eventId must not be null");
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        this.description = description.trim();
        this.responsibleWorkerId = responsibleWorkerId;
        this.assignedByUserId = Objects.requireNonNull(assignedByUserId, "assignedByUserId must not be null");
        this.dueDate = dueDate;
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public static SigCorrectiveAction create(
            UUID id,
            UUID eventId,
            String description,
            UUID responsibleWorkerId,
            UUID assignedByUserId,
            LocalDate dueDate
    ) {
        return new SigCorrectiveAction(
                id, eventId, description, responsibleWorkerId, assignedByUserId, dueDate, SigCorrectiveActionStatus.PENDING
        );
    }

    public static SigCorrectiveAction reconstitute(
            UUID id,
            UUID eventId,
            String description,
            UUID responsibleWorkerId,
            UUID assignedByUserId,
            LocalDate dueDate,
            SigCorrectiveActionStatus status,
            Instant completedAt,
            Instant verifiedAt,
            UUID verifiedByUserId,
            String verificationNotes,
            String cancellationReason,
            Instant cancelledAt,
            UUID cancelledByUserId
    ) {
        if (status == SigCorrectiveActionStatus.COMPLETED && completedAt == null) {
            throw new IllegalArgumentException("COMPLETED action must have completedAt timestamp");
        }
        if (status == SigCorrectiveActionStatus.VERIFIED) {
            if (verifiedAt == null || verifiedByUserId == null) {
                throw new IllegalArgumentException("VERIFIED action must have verifiedAt and verifiedByUserId");
            }
        }
        if (status == SigCorrectiveActionStatus.CANCELLED) {
            if (cancellationReason == null || cancellationReason.isBlank() || cancelledAt == null || cancelledByUserId == null) {
                throw new IllegalArgumentException("CANCELLED action must have cancellationReason, cancelledAt, and cancelledByUserId");
            }
        }
        SigCorrectiveAction action = new SigCorrectiveAction(
                id, eventId, description, responsibleWorkerId, assignedByUserId, dueDate, status
        );
        action.completedAt = completedAt;
        action.verifiedAt = verifiedAt;
        action.verifiedByUserId = verifiedByUserId;
        action.verificationNotes = (verificationNotes != null && !verificationNotes.isBlank()) ? verificationNotes.trim() : null;
        action.cancellationReason = (cancellationReason != null && !cancellationReason.isBlank()) ? cancellationReason.trim() : null;
        action.cancelledAt = cancelledAt;
        action.cancelledByUserId = cancelledByUserId;
        return action;
    }

    public void start() {
        if (status != SigCorrectiveActionStatus.PENDING) {
            throw new InvalidSigStateTransitionException("Cannot start action from status: " + status);
        }
        this.status = SigCorrectiveActionStatus.IN_PROGRESS;
    }

    public void complete(Instant completedAt) {
        if (status != SigCorrectiveActionStatus.IN_PROGRESS) {
            throw new InvalidSigStateTransitionException("Cannot complete action from status: " + status);
        }
        this.completedAt = Objects.requireNonNull(completedAt, "completedAt must not be null");
        this.status = SigCorrectiveActionStatus.COMPLETED;
    }

    public void verify(UUID verifiedByUserId, Instant verifiedAt, String verificationNotes) {
        if (status != SigCorrectiveActionStatus.COMPLETED) {
            throw new InvalidSigStateTransitionException("Cannot verify action from status: " + status);
        }
        this.verifiedByUserId = Objects.requireNonNull(verifiedByUserId, "verifiedByUserId must not be null");
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "verifiedAt must not be null");
        this.verificationNotes = (verificationNotes != null && !verificationNotes.isBlank()) ? verificationNotes.trim() : null;
        this.status = SigCorrectiveActionStatus.VERIFIED;
    }

    public void rejectVerification(String notes) {
        if (status != SigCorrectiveActionStatus.COMPLETED) {
            throw new InvalidSigStateTransitionException("Cannot reject verification for action in status: " + status);
        }
        this.verificationNotes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
        this.status = SigCorrectiveActionStatus.IN_PROGRESS;
    }

    public void cancel(String reason, UUID cancelledByUserId, Instant cancelledAt) {
        if (status == SigCorrectiveActionStatus.VERIFIED || status == SigCorrectiveActionStatus.CANCELLED) {
            throw new InvalidSigStateTransitionException("Cannot cancel terminal action in status: " + status);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("cancellationReason must not be blank");
        }
        this.cancellationReason = reason.trim();
        this.cancelledByUserId = Objects.requireNonNull(cancelledByUserId, "cancelledByUserId must not be null");
        this.cancelledAt = Objects.requireNonNull(cancelledAt, "cancelledAt must not be null");
        this.status = SigCorrectiveActionStatus.CANCELLED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        this.description = description.trim();
    }

    public UUID getResponsibleWorkerId() {
        return responsibleWorkerId;
    }

    public void setResponsibleWorkerId(UUID responsibleWorkerId) {
        this.responsibleWorkerId = responsibleWorkerId;
    }

    public UUID getAssignedByUserId() {
        return assignedByUserId;
    }

    public UUID getVerifiedByUserId() {
        return verifiedByUserId;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public SigCorrectiveActionStatus getStatus() {
        return status;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public String getVerificationNotes() {
        return verificationNotes;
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

    public boolean isResolved() {
        return status == SigCorrectiveActionStatus.VERIFIED || status == SigCorrectiveActionStatus.CANCELLED;
    }
}
