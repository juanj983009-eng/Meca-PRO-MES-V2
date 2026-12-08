package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class MachineRelease {

    private final UUID id;
    private final UUID failureReportId;
    private final UUID machineId;
    private final UUID releasedByUserId;
    private final Instant releasedAt;
    private final String verificationNotes;
    private final String observations;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final long version;

    private MachineRelease(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID releasedByUserId,
            Instant releasedAt,
            String verificationNotes,
            String observations,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.failureReportId = Objects.requireNonNull(failureReportId, "failureReportId must not be null");
        this.machineId = Objects.requireNonNull(machineId, "machineId must not be null");
        this.releasedByUserId = Objects.requireNonNull(releasedByUserId, "releasedByUserId must not be null");
        this.releasedAt = Objects.requireNonNull(releasedAt, "releasedAt must not be null");
        this.verificationNotes = MaintenanceDomainPreconditions.requireTrimmedBetween(
                verificationNotes, "verificationNotes", 10, 1000
        );
        this.observations = MaintenanceDomainPreconditions.normalizeOptionalMax(observations, "observations", 500);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.version = version;
    }

    public static MachineRelease create(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID releasedByUserId,
            Instant releasedAt,
            String verificationNotes,
            String observations,
            FailureReportStatus failureReportStatus
    ) {
        Objects.requireNonNull(failureReportStatus, "failureReportStatus must not be null");
        if (failureReportStatus != FailureReportStatus.RESOLVED) {
            throw new InvalidMaintenanceStateException(
                    "MachineRelease can only be issued when FailureReport is RESOLVED, current: " + failureReportStatus
            );
        }
        return new MachineRelease(
                id,
                failureReportId,
                machineId,
                releasedByUserId,
                releasedAt,
                verificationNotes,
                observations,
                releasedAt,
                releasedAt,
                0L
        );
    }

    public static MachineRelease rehydrate(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID releasedByUserId,
            Instant releasedAt,
            String verificationNotes,
            String observations,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new MachineRelease(
                id, failureReportId, machineId, releasedByUserId, releasedAt,
                verificationNotes, observations, createdAt, updatedAt, version
        );
    }

    public UUID getId() { return id; }
    public UUID getFailureReportId() { return failureReportId; }
    public UUID getMachineId() { return machineId; }
    public UUID getReleasedByUserId() { return releasedByUserId; }
    public Instant getReleasedAt() { return releasedAt; }
    public String getVerificationNotes() { return verificationNotes; }
    public String getObservations() { return observations; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MachineRelease that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
