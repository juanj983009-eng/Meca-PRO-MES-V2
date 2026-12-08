package com.mecapro.mes.maintenance.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "maintenance_machine_releases", schema = "app")
public class MachineReleaseJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "failure_report_id", nullable = false, unique = true)
    private UUID failureReportId;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "released_by_user_id", nullable = false)
    private UUID releasedByUserId;

    @Column(name = "released_at", nullable = false)
    private Instant releasedAt;

    @Column(name = "verification_notes", length = 1000, nullable = false)
    private String verificationNotes;

    @Column(name = "observations", length = 500)
    private String observations;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected MachineReleaseJpaEntity() {
    }

    public MachineReleaseJpaEntity(
            UUID id,
            UUID failureReportId,
            UUID machineId,
            UUID releasedByUserId,
            Instant releasedAt,
            String verificationNotes,
            String observations,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.failureReportId = failureReportId;
        this.machineId = machineId;
        this.releasedByUserId = releasedByUserId;
        this.releasedAt = releasedAt;
        this.verificationNotes = verificationNotes;
        this.observations = observations;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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
    public Long getVersion() { return version; }
}
