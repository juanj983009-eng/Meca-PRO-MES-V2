package com.mecapro.mes.resources.domain;

import com.mecapro.mes.organization.domain.Workstation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "machine_assignments", schema = "app")
public class MachineAssignment {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id", nullable = false)
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workstation_id", nullable = false)
    private Workstation workstation;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_to")
    private Instant validTo;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "assigned_by", length = 100, nullable = false)
    private String assignedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MachineAssignment() {
    }

    public MachineAssignment(UUID id, Machine machine, Workstation workstation,
                             Instant validFrom, Instant validTo, String reason,
                             String assignedBy, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.machine = Objects.requireNonNull(machine, "machine must not be null");
        this.workstation = Objects.requireNonNull(workstation, "workstation must not be null");
        this.validFrom = Objects.requireNonNull(validFrom, "validFrom must not be null");
        if (validTo != null && validTo.isBefore(validFrom)) {
            throw new IllegalArgumentException("validTo cannot be before validFrom");
        }
        this.validTo = validTo;
        this.reason = reason;
        this.assignedBy = Objects.requireNonNull(assignedBy, "assignedBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static MachineAssignment create(Machine machine, Workstation workstation,
                                           String reason, String assignedBy, Instant at) {
        return new MachineAssignment(
            UUID.randomUUID(),
            machine,
            workstation,
            at,
            null,
            reason,
            assignedBy,
            at
        );
    }

    public void close(Instant closedAt) {
        if (closedAt == null) {
            throw new IllegalArgumentException("closedAt must not be null");
        }
        if (closedAt.isBefore(this.validFrom)) {
            throw new IllegalArgumentException("validTo cannot be before validFrom");
        }
        this.validTo = closedAt;
    }

    public boolean isActive() {
        return this.validTo == null;
    }

    public UUID getId() {
        return id;
    }

    public Machine getMachine() {
        return machine;
    }

    public Workstation getWorkstation() {
        return workstation;
    }

    public Instant getValidFrom() {
        return validFrom;
    }

    public Instant getValidTo() {
        return validTo;
    }

    public String getReason() {
        return reason;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MachineAssignment that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
