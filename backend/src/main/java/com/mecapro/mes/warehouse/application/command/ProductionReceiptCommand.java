package com.mecapro.mes.warehouse.application.command;

import java.util.Objects;
import java.util.UUID;

public record ProductionReceiptCommand(
        UUID qualityReleaseId,
        UUID destinationLocationId,
        String notes,
        UUID performedByUserId
) {
    public ProductionReceiptCommand {
        Objects.requireNonNull(qualityReleaseId, "qualityReleaseId must not be null");
        Objects.requireNonNull(destinationLocationId, "destinationLocationId must not be null");
        Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }
}
