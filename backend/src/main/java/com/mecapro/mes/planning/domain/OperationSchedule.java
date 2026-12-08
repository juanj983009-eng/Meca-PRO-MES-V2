package com.mecapro.mes.planning.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.production.domain.Operation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "operation_schedules", schema = "app")
public class OperationSchedule {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workstation_id", nullable = false)
    private Workstation workstation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_schedule_id")
    private OperationSchedule previousSchedule;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "queue_position", nullable = false)
    private Integer queuePosition;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OperationScheduleStatus status = OperationScheduleStatus.SCHEDULED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scheduled_by_user_id", nullable = false)
    private User scheduledBy;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rescheduled_by_user_id")
    private User rescheduledBy;

    @Column(name = "rescheduled_at")
    private Instant rescheduledAt;

    @Column(name = "reschedule_reason", length = 255)
    private String rescheduleReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by_user_id")
    private User cancelledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OperationSchedule() {
    }

    public OperationSchedule(UUID id, Operation operation, Workstation workstation, Shift shift,
                             OperationSchedule previousSchedule, LocalDate scheduledDate,
                             Integer queuePosition, User scheduledBy, Instant scheduledAt,
                             Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.operation = Objects.requireNonNull(operation, "operation must not be null");
        this.workstation = Objects.requireNonNull(workstation, "workstation must not be null");
        this.shift = Objects.requireNonNull(shift, "shift must not be null");
        this.previousSchedule = previousSchedule;
        this.scheduledDate = Objects.requireNonNull(scheduledDate, "scheduledDate must not be null");
        this.queuePosition = Objects.requireNonNull(queuePosition, "queuePosition must not be null");
        this.status = OperationScheduleStatus.SCHEDULED;
        this.scheduledBy = Objects.requireNonNull(scheduledBy, "scheduledBy must not be null");
        this.scheduledAt = Objects.requireNonNull(scheduledAt, "scheduledAt must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public void markRescheduled(User rescheduledBy, Instant rescheduledAt, String rescheduleReason, Instant updatedAt) {
        this.status = OperationScheduleStatus.RESCHEDULED;
        this.rescheduledBy = Objects.requireNonNull(rescheduledBy, "rescheduledBy must not be null");
        this.rescheduledAt = Objects.requireNonNull(rescheduledAt, "rescheduledAt must not be null");
        this.rescheduleReason = Objects.requireNonNull(rescheduleReason, "rescheduleReason must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public void markCancelled(User cancelledBy, Instant cancelledAt, String cancellationReason, Instant updatedAt) {
        this.status = OperationScheduleStatus.CANCELLED;
        this.cancelledBy = Objects.requireNonNull(cancelledBy, "cancelledBy must not be null");
        this.cancelledAt = Objects.requireNonNull(cancelledAt, "cancelledAt must not be null");
        this.cancellationReason = Objects.requireNonNull(cancellationReason, "cancellationReason must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public void markStarted(Instant updatedAt) {
        if (this.status != OperationScheduleStatus.SCHEDULED) {
            throw new IllegalStateException("Cannot start schedule with status: " + this.status);
        }
        this.status = OperationScheduleStatus.STARTED;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public Operation getOperation() {
        return operation;
    }

    public Workstation getWorkstation() {
        return workstation;
    }

    public Shift getShift() {
        return shift;
    }

    public OperationSchedule getPreviousSchedule() {
        return previousSchedule;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public Integer getQueuePosition() {
        return queuePosition;
    }

    public void setQueuePosition(Integer queuePosition) {
        this.queuePosition = Objects.requireNonNull(queuePosition, "queuePosition must not be null");
    }

    public OperationScheduleStatus getStatus() {
        return status;
    }

    public User getScheduledBy() {
        return scheduledBy;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public User getRescheduledBy() {
        return rescheduledBy;
    }

    public Instant getRescheduledAt() {
        return rescheduledAt;
    }

    public String getRescheduleReason() {
        return rescheduleReason;
    }

    public User getCancelledBy() {
        return cancelledBy;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OperationSchedule that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
