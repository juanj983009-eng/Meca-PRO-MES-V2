package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class MaintenanceIntervention {

    private final UUID id;
    private final UUID failureReportId;
    private final UUID machineId;
    private final UUID technicianWorkerId;
    private final UUID technicianUserId;

    private final Instant startedAt;
    private Instant endedAt;

    private String diagnosis;
    private String actionsPerformed;
    private String observations;
    private InterventionResult result;

    private final Instant createdAt;
    private Instant updatedAt;
    private long version;

    private MaintenanceIntervention(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID technicianWorkerId,
            UUID technicianUserId,
            Instant startedAt,
            Instant endedAt,
            String diagnosis,
            String actionsPerformed,
            String observations,
            InterventionResult result,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.failureReportId = Objects.requireNonNull(failureReportId, "failureReportId must not be null");
        this.machineId = Objects.requireNonNull(machineId, "machineId must not be null");
        this.technicianWorkerId = Objects.requireNonNull(technicianWorkerId, "technicianWorkerId must not be null");
        this.technicianUserId = Objects.requireNonNull(technicianUserId, "technicianUserId must not be null");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt must not be null");
        this.endedAt = endedAt;
        this.diagnosis = diagnosis;
        this.actionsPerformed = actionsPerformed;
        this.observations = observations;
        this.result = Objects.requireNonNull(result, "result must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.version = version;
    }

    public static MaintenanceIntervention start(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID technicianWorkerId,
            UUID technicianUserId,
            Instant startedAt,
            String observations
    ) {
        String normalizedObs = MaintenanceDomainPreconditions.normalizeOptionalMax(observations, "observations", 500);
        return new MaintenanceIntervention(
                id,
                failureReportId,
                machineId,
                technicianWorkerId,
                technicianUserId,
                startedAt,
                null,
                null,
                null,
                normalizedObs,
                InterventionResult.IN_PROGRESS,
                startedAt,
                startedAt,
                0L
        );
    }

    public static MaintenanceIntervention rehydrate(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID technicianWorkerId,
            UUID technicianUserId,
            Instant startedAt,
            Instant endedAt,
            String diagnosis,
            String actionsPerformed,
            String observations,
            InterventionResult result,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new MaintenanceIntervention(
                id, failureReportId, machineId, technicianWorkerId, technicianUserId,
                startedAt, endedAt, diagnosis, actionsPerformed, observations, result,
                createdAt, updatedAt, version
        );
    }

    public void finish(
            InterventionResult result,
            String diagnosis,
            String actionsPerformed,
            String observations,
            Instant endedAt
    ) {
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(endedAt, "endedAt must not be null");
        if (this.result != InterventionResult.IN_PROGRESS) {
            throw new InvalidMaintenanceStateException(
                    "Intervention is already finished with result: " + this.result
            );
        }
        if (result == InterventionResult.IN_PROGRESS) {
            throw new IllegalArgumentException("Finish result cannot be IN_PROGRESS");
        }
        if (endedAt.isBefore(this.startedAt)) {
            throw new IllegalArgumentException("endedAt cannot be before startedAt");
        }

        if (result == InterventionResult.SUCCESSFUL) {
            this.diagnosis = MaintenanceDomainPreconditions.requireNonBlankMax(diagnosis, "diagnosis", 1000);
            this.actionsPerformed = MaintenanceDomainPreconditions.requireNonBlankMax(
                    actionsPerformed, "actionsPerformed", 1000
            );
        } else {
            this.diagnosis = MaintenanceDomainPreconditions.normalizeOptionalMax(diagnosis, "diagnosis", 1000);
            this.actionsPerformed = MaintenanceDomainPreconditions.normalizeOptionalMax(
                    actionsPerformed, "actionsPerformed", 1000
            );
        }

        this.observations = MaintenanceDomainPreconditions.normalizeOptionalMax(observations, "observations", 500);
        this.endedAt = endedAt;
        this.result = result;
        this.updatedAt = endedAt;
    }

    public boolean isInProgress() {
        return this.result == InterventionResult.IN_PROGRESS;
    }

    public UUID getId() { return id; }
    public UUID getFailureReportId() { return failureReportId; }
    public UUID getMachineId() { return machineId; }
    public UUID getTechnicianWorkerId() { return technicianWorkerId; }
    public UUID getTechnicianUserId() { return technicianUserId; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getEndedAt() { return endedAt; }
    public String getDiagnosis() { return diagnosis; }
    public String getActionsPerformed() { return actionsPerformed; }
    public String getObservations() { return observations; }
    public InterventionResult getResult() { return result; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MaintenanceIntervention that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
