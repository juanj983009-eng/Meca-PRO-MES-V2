package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import com.mecapro.mes.sig.domain.exception.PendingCorrectiveActionsException;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;

public class SigEvent {

    private final UUID id;
    private final UUID companyId;
    private final UUID plantId;
    private UUID areaId;
    private UUID workstationId;
    private UUID machineId;
    private UUID affectedWorkerId;
    private final UUID reportedByUserId;
    private UUID investigatedByUserId;

    private SigEventType type;
    private SigSeverity severity;
    private SigEventStatus status;

    private Instant occurredAt;
    private Instant reportedAt;

    private String title;
    private String description;
    private String immediateAction;
    private String investigationNotes;
    private Instant closedAt;

    protected SigEvent(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID affectedWorkerId,
            UUID reportedByUserId,
            SigEventType type,
            SigSeverity severity,
            SigEventStatus status,
            Instant occurredAt,
            Instant reportedAt,
            String title,
            String description,
            String immediateAction
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = Objects.requireNonNull(plantId, "plantId must not be null");
        this.areaId = areaId;
        this.workstationId = workstationId;
        this.machineId = machineId;
        this.affectedWorkerId = affectedWorkerId;
        this.reportedByUserId = Objects.requireNonNull(reportedByUserId, "reportedByUserId must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.severity = Objects.requireNonNull(severity, "severity must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.reportedAt = Objects.requireNonNull(reportedAt, "reportedAt must not be null");

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        this.title = title.trim();

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        this.description = description.trim();
        this.immediateAction = (immediateAction != null && !immediateAction.isBlank()) ? immediateAction.trim() : null;
    }

    public static SigEvent create(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID affectedWorkerId,
            UUID reportedByUserId,
            SigEventType type,
            SigSeverity severity,
            Instant occurredAt,
            Instant reportedAt,
            String title,
            String description,
            String immediateAction
    ) {
        return new SigEvent(
                id, companyId, plantId, areaId, workstationId, machineId, affectedWorkerId,
                reportedByUserId, type, severity, SigEventStatus.REPORTED,
                occurredAt, reportedAt, title, description, immediateAction
        );
    }

    public static SigEvent reconstitute(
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
            Instant closedAt
    ) {
        if (status == SigEventStatus.REPORTED && closedAt != null) {
            throw new IllegalArgumentException("REPORTED event cannot have closedAt timestamp");
        }
        if ((status == SigEventStatus.UNDER_INVESTIGATION || status == SigEventStatus.ACTIONS_PENDING) && investigatedByUserId == null) {
            throw new IllegalArgumentException("Investigated event must have investigatedByUserId");
        }
        if (status == SigEventStatus.CLOSED && closedAt == null) {
            throw new IllegalArgumentException("CLOSED event must have closedAt timestamp");
        }
        if (status == SigEventStatus.DISMISSED) {
            if (closedAt == null) {
                throw new IllegalArgumentException("DISMISSED event must have closedAt timestamp");
            }
            if (investigationNotes == null || investigationNotes.isBlank()) {
                throw new IllegalArgumentException("DISMISSED event must have investigationNotes documenting dismissal reason");
            }
        }
        SigEvent event = new SigEvent(
                id, companyId, plantId, areaId, workstationId, machineId, affectedWorkerId,
                reportedByUserId, type, severity, status,
                occurredAt, reportedAt, title, description, immediateAction
        );
        event.investigatedByUserId = investigatedByUserId;
        event.investigationNotes = (investigationNotes != null && !investigationNotes.isBlank()) ? investigationNotes.trim() : null;
        event.closedAt = closedAt;
        return event;
    }

    public void startInvestigation(UUID investigatedByUserId) {
        if (status != SigEventStatus.REPORTED) {
            throw new InvalidSigStateTransitionException("Cannot start investigation for event in status: " + status);
        }
        this.investigatedByUserId = Objects.requireNonNull(investigatedByUserId, "investigatedByUserId must not be null");
        this.status = SigEventStatus.UNDER_INVESTIGATION;
    }

    public void requireActions() {
        if (status != SigEventStatus.UNDER_INVESTIGATION) {
            throw new InvalidSigStateTransitionException("Cannot require actions for event in status: " + status);
        }
        this.status = SigEventStatus.ACTIONS_PENDING;
    }

    public void close(Collection<SigCorrectiveAction> actions, Instant closedAt) {
        if (status != SigEventStatus.UNDER_INVESTIGATION && status != SigEventStatus.ACTIONS_PENDING) {
            throw new InvalidSigStateTransitionException("Cannot close event from status: " + status);
        }

        if (actions != null && !actions.isEmpty()) {
            boolean hasUnresolved = actions.stream().anyMatch(action -> !action.isResolved());
            if (hasUnresolved) {
                throw new PendingCorrectiveActionsException("Event cannot be closed with unresolved or unverified actions.");
            }
        }

        this.closedAt = Objects.requireNonNull(closedAt, "closedAt must not be null");
        this.status = SigEventStatus.CLOSED;
    }

    public void dismiss(String dismissalReason, Instant dismissedAt) {
        if (status != SigEventStatus.REPORTED && status != SigEventStatus.UNDER_INVESTIGATION) {
            throw new InvalidSigStateTransitionException("Cannot dismiss event from status: " + status);
        }
        if (dismissalReason == null || dismissalReason.isBlank()) {
            throw new IllegalArgumentException("dismissalReason must not be blank");
        }
        this.investigationNotes = dismissalReason.trim();
        this.closedAt = Objects.requireNonNull(dismissedAt, "dismissedAt must not be null");
        this.status = SigEventStatus.DISMISSED;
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

    public void setAreaId(UUID areaId) {
        this.areaId = areaId;
    }

    public UUID getWorkstationId() {
        return workstationId;
    }

    public void setWorkstationId(UUID workstationId) {
        this.workstationId = workstationId;
    }

    public UUID getMachineId() {
        return machineId;
    }

    public void setMachineId(UUID machineId) {
        this.machineId = machineId;
    }

    public UUID getAffectedWorkerId() {
        return affectedWorkerId;
    }

    public void setAffectedWorkerId(UUID affectedWorkerId) {
        this.affectedWorkerId = affectedWorkerId;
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

    public void setType(SigEventType type) {
        this.type = Objects.requireNonNull(type, "type must not be null");
    }

    public SigSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(SigSeverity severity) {
        this.severity = Objects.requireNonNull(severity, "severity must not be null");
    }

    public SigEventStatus getStatus() {
        return status;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public Instant getReportedAt() {
        return reportedAt;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        this.title = title.trim();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        this.description = description.trim();
    }

    public String getImmediateAction() {
        return immediateAction;
    }

    public void setImmediateAction(String immediateAction) {
        this.immediateAction = (immediateAction != null && !immediateAction.isBlank()) ? immediateAction.trim() : null;
    }

    public String getInvestigationNotes() {
        return investigationNotes;
    }

    public void setInvestigationNotes(String investigationNotes) {
        this.investigationNotes = investigationNotes;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
