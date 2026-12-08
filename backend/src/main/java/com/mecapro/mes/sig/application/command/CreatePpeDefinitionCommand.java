package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record CreatePpeDefinitionCommand(
        UUID companyId,
        UUID itemId,
        Integer replacementDays,
        boolean requiresReturn,
        boolean active,
        String purpose,
        String characteristics,
        String usageRecommendations
) {
    public CreatePpeDefinitionCommand(
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active
    ) {
        this(companyId, itemId, replacementDays, requiresReturn, active, null, null, null);
    }

    public CreatePpeDefinitionCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");
        if (replacementDays != null && replacementDays <= 0) {
            throw new IllegalArgumentException("replacementDays must be greater than zero");
        }
    }
}
