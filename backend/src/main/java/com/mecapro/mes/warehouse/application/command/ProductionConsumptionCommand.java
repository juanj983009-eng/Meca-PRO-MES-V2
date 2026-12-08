package com.mecapro.mes.warehouse.application.command;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record ProductionConsumptionCommand(
        UUID hpId,
        UUID sourceLocationId,
        UUID itemId,
        BigDecimal quantity,
        UUID lotId,
        String notes,
        UUID performedByUserId
) {
    public ProductionConsumptionCommand {
        Objects.requireNonNull(hpId, "hpId must not be null");
        Objects.requireNonNull(sourceLocationId, "sourceLocationId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }
}
