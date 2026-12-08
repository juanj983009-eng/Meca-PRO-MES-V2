package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.maintenance.domain.InterventionResult;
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
@Table(name = "maintenance_interventions", schema = "app")
public class MaintenanceInterventionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "failure_report_id", nullable = false)
    private UUID failureReportId;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "technician_worker_id", nullable = false)
    private UUID technicianWorkerId;

    @Column(name = "technician_user_id", nullable = false)
    private UUID technicianUserId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "diagnosis", length = 1000)
    private String diagnosis;

    @Column(name = "actions_performed", length = 1000)
    private String actionsPerformed;

    @Column(name = "observations", length = 500)
    private String observations;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", length = 30, nullable = false)
    private InterventionResult result;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected MaintenanceInterventionJpaEntity() {
    }

    public MaintenanceInterventionJpaEntity(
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
            Long version
    ) {
        this.id = id;
        this.failureReportId = failureReportId;
        this.machineId = machineId;
        this.technicianWorkerId = technicianWorkerId;
        this.technicianUserId = technicianUserId;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.diagnosis = diagnosis;
        this.actionsPerformed = actionsPerformed;
        this.observations = observations;
        this.result = result;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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
    public Long getVersion() { return version; }
}
