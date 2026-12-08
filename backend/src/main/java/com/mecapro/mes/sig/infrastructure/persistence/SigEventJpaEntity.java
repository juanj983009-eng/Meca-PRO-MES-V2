package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;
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
@Table(name = "sig_events", schema = "app")
public class SigEventJpaEntity {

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

    @Column(name = "machine_id")
    private UUID machineId;

    @Column(name = "affected_worker_id")
    private UUID affectedWorkerId;

    @Column(name = "reported_by_user_id", nullable = false)
    private UUID reportedByUserId;

    @Column(name = "investigated_by_user_id")
    private UUID investigatedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 32, nullable = false)
    private SigEventType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", length = 16, nullable = false)
    private SigSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private SigEventStatus status;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "reported_at", nullable = false)
    private Instant reportedAt;

    @Column(name = "title", length = 150, nullable = false)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "immediate_action", columnDefinition = "TEXT")
    private String immediateAction;

    @Column(name = "investigation_notes", columnDefinition = "TEXT")
    private String investigationNotes;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigEventJpaEntity() {
    }

    public SigEventJpaEntity(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID affectedWorkerId,
            UUID reportedByUserId,
            UUID investigatedByUserId,
            SigEventType type,
            SigSeverity severity,
            SigEventStatus status,
            Instant occurredAt,
            Instant reportedAt,
            String title,
            String description,
            String immediateAction,
            String investigationNotes,
            Instant closedAt,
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
        this.affectedWorkerId = affectedWorkerId;
        this.reportedByUserId = reportedByUserId;
        this.investigatedByUserId = investigatedByUserId;
        this.type = type;
        this.severity = severity;
        this.status = status;
        this.occurredAt = occurredAt;
        this.reportedAt = reportedAt;
        this.title = title;
        this.description = description;
        this.immediateAction = immediateAction;
        this.investigationNotes = investigationNotes;
        this.closedAt = closedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getPlantId() {
        return plantId;
    }

    public UUID getAreaId() {
        return areaId;
    }

    public UUID getWorkstationId() {
        return workstationId;
    }

    public UUID getMachineId() {
        return machineId;
    }

    public UUID getAffectedWorkerId() {
        return affectedWorkerId;
    }

    public UUID getReportedByUserId() {
        return reportedByUserId;
    }

    public UUID getInvestigatedByUserId() {
        return investigatedByUserId;
    }

    public SigEventType getType() {
        return type;
    }

    public SigSeverity getSeverity() {
        return severity;
    }

    public SigEventStatus getStatus() {
        return status;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getReportedAt() {
        return reportedAt;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getImmediateAction() {
        return immediateAction;
    }

    public String getInvestigationNotes() {
        return investigationNotes;
    }

    public Instant getClosedAt() {
        return closedAt;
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

    public void setAreaId(UUID areaId) {
        this.areaId = areaId;
    }

    public void setWorkstationId(UUID workstationId) {
        this.workstationId = workstationId;
    }

    public void setMachineId(UUID machineId) {
        this.machineId = machineId;
    }

    public void setAffectedWorkerId(UUID affectedWorkerId) {
        this.affectedWorkerId = affectedWorkerId;
    }

    public void setInvestigatedByUserId(UUID investigatedByUserId) {
        this.investigatedByUserId = investigatedByUserId;
    }

    public void setStatus(SigEventStatus status) {
        this.status = status;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setImmediateAction(String immediateAction) {
        this.immediateAction = immediateAction;
    }

    public void setInvestigationNotes(String investigationNotes) {
        this.investigationNotes = investigationNotes;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
