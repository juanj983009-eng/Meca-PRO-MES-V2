package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.InterventionResult;

import java.util.UUID;

public final class MaintenanceCommands {

    private MaintenanceCommands() {
    }

    public record ReportFailureCommand(
            UUID machineId,
            UUID explicitPlantId,
            UUID operationExecutionId,
            UUID downtimeEventId,
            String symptomDescription,
            FailureCategory category,
            FailureSeverity severity,
            boolean requiresMachineBlocking,
            UUID reportedByUserId,
            UUID reportedByWorkerId
    ) {
    }

    public record AcknowledgeFailureCommand(
            UUID failureReportId,
            UUID acknowledgedByUserId
    ) {
    }

    public record AssignTechnicianCommand(
            UUID failureReportId,
            UUID technicianWorkerId,
            UUID assignedByUserId
    ) {
    }

    public record StartInterventionCommand(
            UUID failureReportId,
            UUID technicianWorkerId,
            UUID technicianUserId,
            String observations
    ) {
    }

    public record FinishInterventionCommand(
            UUID interventionId,
            InterventionResult result,
            String diagnosis,
            String actionsPerformed,
            String observations,
            UUID finishedByUserId
    ) {
    }

    public record ReleaseMachineCommand(
            UUID failureReportId,
            UUID releasedByUserId,
            String verificationNotes,
            String observations
    ) {
    }

    public record CloseFailureReportCommand(
            UUID failureReportId,
            UUID closedByUserId
    ) {
    }

    public record CancelFailureReportCommand(
            UUID failureReportId,
            String cancellationReason,
            UUID cancelledByUserId
    ) {
    }
}
