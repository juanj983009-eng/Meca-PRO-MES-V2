package com.mecapro.mes.downtime.domain;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.identity.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "downtime_events", schema = "app")
public class DowntimeEvent {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_execution_id", nullable = false)
    private OperationExecution operationExecution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reason_id", nullable = false)
    private DowntimeReason reason;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "note", length = 500)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "started_by_user_id", nullable = false)
    private User startedByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ended_by_user_id")
    private User endedByUser;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected DowntimeEvent() {
    }

    public DowntimeEvent(
            UUID id,
            OperationExecution operationExecution,
            DowntimeReason reason,
            Instant startedAt,
            String note,
            User startedByUser,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.operationExecution = Objects.requireNonNull(operationExecution, "operationExecution must not be null");
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt must not be null");
        if (note != null && note.length() > 500) {
            throw new IllegalArgumentException("note cannot exceed 500 characters");
        }
        this.note = note;
        this.startedByUser = Objects.requireNonNull(startedByUser, "startedByUser must not be null");
        this.endedAt = null;
        this.durationSeconds = null;
        this.endedByUser = null;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static DowntimeEvent start(
            UUID id,
            OperationExecution operationExecution,
            DowntimeReason reason,
            Instant startedAt,
            String note,
            User startedByUser
    ) {
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        return new DowntimeEvent(
                id,
                operationExecution,
                reason,
                startedAt,
                note,
                startedByUser,
                startedAt,
                startedAt
        );
    }

    public void end(Instant endedAt, User endedByUser) {
        if (this.endedAt != null) {
            throw new IllegalStateException("Downtime event is already closed");
        }
        Objects.requireNonNull(endedAt, "endedAt must not be null");
        Objects.requireNonNull(endedByUser, "endedByUser must not be null");
        if (endedAt.isBefore(this.startedAt)) {
            throw new IllegalArgumentException("endedAt cannot be earlier than startedAt");
        }
        this.endedAt = endedAt;
        this.endedByUser = endedByUser;
        this.durationSeconds = Duration.between(this.startedAt, endedAt).toSeconds();
        this.updatedAt = endedAt;
    }

    public boolean isActive() {
        return this.endedAt == null;
    }

    public boolean isClosed() {
        return this.endedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public OperationExecution getOperationExecution() {
        return operationExecution;
    }

    public DowntimeReason getReason() {
        return reason;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public Long getDurationSeconds() {
        return durationSeconds;
    }

    public String getNote() {
        return note;
    }

    public User getStartedByUser() {
        return startedByUser;
    }

    public User getEndedByUser() {
        return endedByUser;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DowntimeEvent that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
