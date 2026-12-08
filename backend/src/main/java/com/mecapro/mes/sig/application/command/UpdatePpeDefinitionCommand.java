package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record UpdatePpeDefinitionCommand(
        UUID id,
        Integer replacementDays,
        boolean requiresReturn,
        boolean active,
        String purpose,
        String characteristics,
        String usageRecommendations
) {
    public UpdatePpeDefinitionCommand(
            UUID id,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active
    ) {
        this(id, replacementDays, requiresReturn, active, null, null, null);
    }

    public UpdatePpeDefinitionCommand {
        Objects.requireNonNull(id, "id must not be null");
        if (replacementDays != null && replacementDays <= 0) {
            throw new IllegalArgumentException("replacementDays must be greater than zero");
        }
    }
}
