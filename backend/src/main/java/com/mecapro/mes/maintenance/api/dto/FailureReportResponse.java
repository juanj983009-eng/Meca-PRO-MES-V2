package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record FailureReportResponse(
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
        String reportedByWorkerDisplay,
        String assignedToWorkerDisplay
) {
    public static FailureReportResponse fromDomain(FailureReport report) {
        return fromDomain(report, Map.of());
    }

    public static FailureReportResponse fromDomain(FailureReport report, Map<UUID, String> workerDisplays) {
        return new FailureReportResponse(
                report.getId(),
                report.getCompanyId(),
                report.getPlantId(),
                report.getAreaId(),
                report.getWorkstationId(),
                report.getMachineId(),
                report.getOperationExecutionId(),
                report.getDowntimeEventId(),
                report.getCode(),
                report.getSymptomDescription(),
                report.getCategory(),
                report.getSeverity(),
                report.getStatus(),
                report.isRequiresMachineBlocking(),
                report.getReportedAt(),
                report.getReportedByUserId(),
                report.getReportedByWorkerId(),
                report.getAcknowledgedAt(),
                report.getAcknowledgedByUserId(),
                report.getAssignedToWorkerId(),
                report.getAssignedAt(),
                report.getAssignedByUserId(),
                report.getResolvedAt(),
                report.getResolvedByUserId(),
                report.getClosedAt(),
                report.getClosedByUserId(),
                report.getCancellationReason(),
                report.getCancelledAt(),
                report.getCancelledByUserId(),
                report.getReportedByWorkerId() != null ? workerDisplays.get(report.getReportedByWorkerId()) : null,
                report.getAssignedToWorkerId() != null ? workerDisplays.get(report.getAssignedToWorkerId()) : null
        );
    }
}
