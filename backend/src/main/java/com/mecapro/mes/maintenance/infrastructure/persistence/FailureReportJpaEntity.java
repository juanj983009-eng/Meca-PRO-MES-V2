package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "maintenance_failure_reports", schema = "app")
public class FailureReportJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "plant_id", nullable = false)
    private UUID plantId;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(name = "workstation_id")
    private UUID workstationId;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "operation_execution_id")
    private UUID operationExecutionId;

    @Column(name = "downtime_event_id")
    private UUID downtimeEventId;

    @Column(name = "code", length = 32, nullable = false, unique = true)
    private String code;

    @Column(name = "symptom_description", length = 500, nullable = false)
    private String symptomDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 32, nullable = false)
    private FailureCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", length = 20, nullable = false)
    private FailureSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30, nullable = false)
    private FailureReportStatus status;

    @Column(name = "requires_machine_blocking", nullable = false)
    private boolean requiresMachineBlocking;

    @Column(name = "reported_at", nullable = false)
    private Instant reportedAt;

    @Column(name = "reported_by_user_id", nullable = false)
    private UUID reportedByUserId;

    @Column(name = "reported_by_worker_id")
    private UUID reportedByWorkerId;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "acknowledged_by_user_id")
    private UUID acknowledgedByUserId;

    @Column(name = "assigned_to_worker_id")
    private UUID assignedToWorkerId;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "assigned_by_user_id")
    private UUID assignedByUserId;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolved_by_user_id")
    private UUID resolvedByUserId;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closed_by_user_id")
    private UUID closedByUserId;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by_user_id")
    private UUID cancelledByUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected FailureReportJpaEntity() {
    }

    public FailureReportJpaEntity(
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
            Long version
    ) {
        this.id = id;
        this.companyId = companyId;
        this.plantId = plantId;
        this.areaId = areaId;
        this.workstationId = workstationId;
        this.machineId = machineId;
        this.operationExecutionId = operationExecutionId;
        this.downtimeEventId = downtimeEventId;
        this.code = code;
        this.symptomDescription = symptomDescription;
        this.category = category;
        this.severity = severity;
        this.status = status;
        this.requiresMachineBlocking = requiresMachineBlocking;
        this.reportedAt = reportedAt;
        this.reportedByUserId = reportedByUserId;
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
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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
    public Long getVersion() { return version; }
}
