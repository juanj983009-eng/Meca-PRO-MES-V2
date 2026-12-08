package com.mecapro.mes.sig.application.command;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record DeliverPpeCommand(
        UUID companyId,
        UUID plantId,
        UUID workerId,
        UUID ppeDefinitionId,
        UUID sourceLocationId,
        UUID lotId,
        int quantity,
        UUID deliveredByUserId,
        LocalDate expiresAt,
        String notes
) {
    public DeliverPpeCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(workerId, "workerId must not be null");
        Objects.requireNonNull(ppeDefinitionId, "ppeDefinitionId must not be null");
        Objects.requireNonNull(sourceLocationId, "sourceLocationId must not be null");
        Objects.requireNonNull(deliveredByUserId, "deliveredByUserId must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than zero");
        }
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }
}
