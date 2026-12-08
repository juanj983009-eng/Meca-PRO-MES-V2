package com.mecapro.mes.warehouse.application.command;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record IssueCommand(
        UUID companyId,
        UUID plantId,
        UUID sourceLocationId,
        UUID itemId,
        BigDecimal quantity,
        UUID lotId,
        String referenceType,
        UUID referenceId,
        String notes,
        UUID performedByUserId
) {
    public IssueCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(sourceLocationId, "sourceLocationId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        referenceType = (referenceType != null && !referenceType.isBlank()) ? referenceType.trim() : null;
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }
}
