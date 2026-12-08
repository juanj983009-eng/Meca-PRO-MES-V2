package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class FailureReport {

    private final UUID id;
    private final UUID companyId;
    private final UUID plantId;
    private final UUID areaId;
    private final UUID workstationId;
    private final UUID machineId;
    private final UUID operationExecutionId;
    private final UUID downtimeEventId;

    private final String code;
    private final String symptomDescription;
    private final FailureCategory category;
    private final FailureSeverity severity;

    private FailureReportStatus status;
    private boolean requiresMachineBlocking;

    private final Instant reportedAt;
    private final UUID reportedByUserId;
    private final UUID reportedByWorkerId;

    private Instant acknowledgedAt;
    private UUID acknowledgedByUserId;

    private UUID assignedToWorkerId;
    private Instant assignedAt;
    private UUID assignedByUserId;

    private Instant resolvedAt;
    private UUID resolvedByUserId;

    private Instant closedAt;
    private UUID closedByUserId;

    private String cancellationReason;
    private Instant cancelledAt;
    private UUID cancelledByUserId;

    private final Instant createdAt;
    private Instant updatedAt;
    private long version;

    private FailureReport(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID operationExecutionId,
            UUID downtimeEventId,
            String code,
            String symptomDescription,
            FailureCategory category,
            FailureSeverity severity,
            FailureReportStatus status,
            boolean requiresMachineBlocking,
            Instant reportedAt,
            UUID reportedByUserId,
            UUID reportedByWorkerId,
            Instant acknowledgedAt,
            UUID acknowledgedByUserId,
            UUID assignedToWorkerId,
            Instant assignedAt,
            UUID assignedByUserId,
            Instant resolvedAt,
            UUID resolvedByUserId,
            Instant closedAt,
            UUID closedByUserId,
            String cancellationReason,
            Instant cancelledAt,
            UUID cancelledByUserId,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = Objects.requireNonNull(plantId, "plantId must not be null");
        this.areaId = areaId;
        this.workstationId = workstationId;
        this.machineId = Objects.requireNonNull(machineId, "machineId must not be null");
        this.operationExecutionId = operationExecutionId;
        this.downtimeEventId = downtimeEventId;
        if (operationExecutionId == null && downtimeEventId != null) {
            throw new IllegalArgumentException("downtimeEventId must be null when operationExecutionId is null");
        }
        if (operationExecutionId != null && requiresMachineBlocking && downtimeEventId == null) {
            throw new IllegalArgumentException(
                    "downtimeEventId is required for a blocking failure during an active OperationExecution"
            );
        }
        this.code = MaintenanceDomainPreconditions.requireNonBlankMax(code, "code", 32);
        this.symptomDescription = MaintenanceDomainPreconditions.requireNonBlankMax(
                symptomDescription, "symptomDescription", 500
        );
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.severity = Objects.requireNonNull(severity, "severity must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.requiresMachineBlocking = requiresMachineBlocking;
        this.reportedAt = Objects.requireNonNull(reportedAt, "reportedAt must not be null");
        this.reportedByUserId = Objects.requireNonNull(reportedByUserId, "reportedByUserId must not be null");
        this.reportedByWorkerId = reportedByWorkerId;
        this.acknowledgedAt = acknowledgedAt;
        this.acknowledgedByUserId = acknowledgedByUserId;
        this.assignedToWorkerId = assignedToWorkerId;
        this.assignedAt = assignedAt;
        this.assignedByUserId = assignedByUserId;
        this.resolvedAt = resolvedAt;
        this.resolvedByUserId = resolvedByUserId;
        this.closedAt = closedAt;
        this.closedByUserId = closedByUserId;
        this.cancellationReason = cancellationReason;
        this.cancelledAt = cancelledAt;
        this.cancelledByUserId = cancelledByUserId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.version = version;
    }

    public static FailureReport report(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID operationExecutionId,
            UUID downtimeEventId,
            String code,
            String symptomDescription,
            FailureCategory category,
            FailureSeverity severity,
            boolean requiresMachineBlocking,
            Instant reportedAt,
            UUID reportedByUserId,
            UUID reportedByWorkerId
    ) {
        return new FailureReport(
                id,
                companyId,
                plantId,
                areaId,
                workstationId,
                machineId,
                operationExecutionId,
                downtimeEventId,
                code,
                symptomDescription,
                category,
                severity,
                FailureReportStatus.REPORTED,
                requiresMachineBlocking,
                reportedAt,
                reportedByUserId,
                reportedByWorkerId,
                null, null,
                null, null, null,
                null, null,
                null, null,
                null, null, null,
                reportedAt,
                reportedAt,
                0L
        );
    }

    public static FailureReport rehydrate(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID operationExecutionId,
            UUID downtimeEventId,
            String code,
            String symptomDescription,
            FailureCategory category,
            FailureSeverity severity,
            FailureReportStatus status,
            boolean requiresMachineBlocking,
            Instant reportedAt,
            UUID reportedByUserId,
            UUID reportedByWorkerId,
            Instant acknowledgedAt,
            UUID acknowledgedByUserId,
            UUID assignedToWorkerId,
            Instant assignedAt,
            UUID assignedByUserId,
            Instant resolvedAt,
            UUID resolvedByUserId,
            Instant closedAt,
            UUID closedByUserId,
            String cancellationReason,
            Instant cancelledAt,
            UUID cancelledByUserId,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new FailureReport(
                id, companyId, plantId, areaId, workstationId, machineId,
                operationExecutionId, downtimeEventId, code, symptomDescription,
                category, severity, status, requiresMachineBlocking,
                reportedAt, reportedByUserId, reportedByWorkerId,
                acknowledgedAt, acknowledgedByUserId,
                assignedToWorkerId, assignedAt, assignedByUserId,
                resolvedAt, resolvedByUserId,
                closedAt, closedByUserId,
                cancellationReason, cancelledAt, cancelledByUserId,
                createdAt, updatedAt, version
        );
    }

    public void acknowledge(UUID userId, Instant at) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.REPORTED) {
            throw new InvalidMaintenanceStateException(
                    "FailureReport can only be acknowledged from REPORTED status, current: " + this.status
            );
        }
        this.status = FailureReportStatus.ACKNOWLEDGED;
        this.acknowledgedAt = at;
        this.acknowledgedByUserId = userId;
        this.updatedAt = at;
    }

    public void assignTechnician(UUID technicianWorkerId, UUID assignedByUserId, Instant at) {
        Objects.requireNonNull(technicianWorkerId, "technicianWorkerId must not be null");
        Objects.requireNonNull(assignedByUserId, "assignedByUserId must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.REPORTED && this.status != FailureReportStatus.ACKNOWLEDGED) {
            throw new InvalidMaintenanceStateException(
                    "FailureReport can only be assigned from REPORTED or ACKNOWLEDGED status, current: " + this.status
            );
        }
        this.status = FailureReportStatus.ASSIGNED;
        this.assignedToWorkerId = technicianWorkerId;
        this.assignedAt = at;
        this.assignedByUserId = assignedByUserId;
        this.updatedAt = at;
    }

    public void startIntervention(Instant at) {
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.ACKNOWLEDGED
                && this.status != FailureReportStatus.ASSIGNED
                && this.status != FailureReportStatus.IN_PROGRESS) {
            throw new InvalidMaintenanceStateException(
                    "Cannot start intervention from FailureReport status: " + this.status
            );
        }
        this.status = FailureReportStatus.IN_PROGRESS;
        this.updatedAt = at;
    }

    public void finishIntervention(InterventionResult result, UUID userId, Instant at) {
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.IN_PROGRESS) {
            throw new InvalidMaintenanceStateException(
                    "Cannot finish intervention when FailureReport status is " + this.status
            );
        }
        if (result == InterventionResult.IN_PROGRESS) {
            throw new IllegalArgumentException("Intervention finish result cannot be IN_PROGRESS");
        }
        if (result == InterventionResult.SUCCESSFUL) {
            this.status = FailureReportStatus.RESOLVED;
            this.resolvedAt = at;
            this.resolvedByUserId = userId;
        } else {
            this.status = FailureReportStatus.ASSIGNED;
        }
        this.updatedAt = at;
    }

    public void close(UUID userId, Instant at, boolean hasMachineRelease) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.RESOLVED) {
            throw new InvalidMaintenanceStateException(
                    "FailureReport can only be closed from RESOLVED status, current: " + this.status
            );
        }
        if (!hasMachineRelease) {
            throw new InvalidMaintenanceStateException(
                    "FailureReport cannot be closed without an authorized MachineRelease"
            );
        }
        this.status = FailureReportStatus.CLOSED;
        this.closedAt = at;
        this.closedByUserId = userId;
        this.updatedAt = at;
    }

    public void cancel(String reason, UUID userId, Instant at) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (this.status != FailureReportStatus.REPORTED
                && this.status != FailureReportStatus.ACKNOWLEDGED
                && this.status != FailureReportStatus.ASSIGNED) {
            throw new InvalidMaintenanceStateException(
                    "FailureReport cannot be cancelled once work has started or completed, current: " + this.status
            );
        }
        this.cancellationReason = MaintenanceDomainPreconditions.requireTrimmedBetween(
                reason, "cancellationReason", 5, 500
        );
        this.status = FailureReportStatus.CANCELLED;
        this.cancelledAt = at;
        this.cancelledByUserId = userId;
        this.updatedAt = at;
    }

    public void escalateToBlocking(Instant at) {
        Objects.requireNonNull(at, "at must not be null");
        if (this.status == FailureReportStatus.RESOLVED
                || this.status == FailureReportStatus.CLOSED
                || this.status == FailureReportStatus.CANCELLED) {
            throw new InvalidMaintenanceStateException(
                    "Cannot escalate FailureReport to blocking in status: " + this.status
            );
        }
        this.requiresMachineBlocking = true;
        this.updatedAt = at;
    }

    public boolean isBlockingActive() {
        return this.requiresMachineBlocking
                && this.status != FailureReportStatus.RESOLVED
                && this.status != FailureReportStatus.CLOSED
                && this.status != FailureReportStatus.CANCELLED;
    }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public UUID getPlantId() { return plantId; }
    public UUID getAreaId() { return areaId; }
    public UUID getWorkstationId() { return workstationId; }
    public UUID getMachineId() { return machineId; }
    public UUID getOperationExecutionId() { return operationExecutionId; }
    public UUID getDowntimeEventId() { return downtimeEventId; }
    public String getCode() { return code; }
    public String getSymptomDescription() { return symptomDescription; }
    public FailureCategory getCategory() { return category; }
    public FailureSeverity getSeverity() { return severity; }
    public FailureReportStatus getStatus() { return status; }
    public boolean isRequiresMachineBlocking() { return requiresMachineBlocking; }
    public Instant getReportedAt() { return reportedAt; }
    public UUID getReportedByUserId() { return reportedByUserId; }
    public UUID getReportedByWorkerId() { return reportedByWorkerId; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public UUID getAcknowledgedByUserId() { return acknowledgedByUserId; }
    public UUID getAssignedToWorkerId() { return assignedToWorkerId; }
    public Instant getAssignedAt() { return assignedAt; }
    public UUID getAssignedByUserId() { return assignedByUserId; }
    public Instant getResolvedAt() { return resolvedAt; }
    public UUID getResolvedByUserId() { return resolvedByUserId; }
    public Instant getClosedAt() { return closedAt; }
    public UUID getClosedByUserId() { return closedByUserId; }
    public String getCancellationReason() { return cancellationReason; }
    public Instant getCancelledAt() { return cancelledAt; }
    public UUID getCancelledByUserId() { return cancelledByUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FailureReport that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
