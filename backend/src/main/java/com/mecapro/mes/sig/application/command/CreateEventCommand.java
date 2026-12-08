package com.mecapro.mes.sig.application.command;

import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record CreateEventCommand(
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
        String title,
        String description,
        String immediateAction
) {
    public CreateEventCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(reportedByUserId, "reportedByUserId must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        title = title.trim();
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        description = description.trim();
        immediateAction = (immediateAction != null && !immediateAction.isBlank()) ? immediateAction.trim() : null;
    }
}
