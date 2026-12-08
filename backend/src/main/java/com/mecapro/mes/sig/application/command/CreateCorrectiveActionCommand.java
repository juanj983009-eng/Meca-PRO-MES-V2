package com.mecapro.mes.sig.application.command;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record CreateCorrectiveActionCommand(
        UUID eventId,
        String description,
        UUID responsibleWorkerId,
        UUID assignedByUserId,
        LocalDate dueDate
) {
    public CreateCorrectiveActionCommand {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(assignedByUserId, "assignedByUserId must not be null");
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
        description = description.trim();
    }
}
