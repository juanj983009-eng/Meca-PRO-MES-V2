package com.mecapro.mes.warehouse.application.command;

import com.mecapro.mes.warehouse.domain.InventoryMovementType;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record AdjustmentCommand(
        UUID companyId,
        UUID plantId,
        UUID locationId,
        UUID itemId,
        BigDecimal quantity,
        InventoryMovementType movementType,
        UUID lotId,
        String reason,
        String referenceType,
        UUID referenceId,
        UUID performedByUserId
) {
    public AdjustmentCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(locationId, "locationId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(movementType, "movementType must not be null");
        if (movementType != InventoryMovementType.ADJUSTMENT_IN && movementType != InventoryMovementType.ADJUSTMENT_OUT) {
            throw new IllegalArgumentException("Adjustment movementType must be ADJUSTMENT_IN or ADJUSTMENT_OUT");
        }
        if (reason == null || reason.trim().length() < 10) {
            throw new IllegalArgumentException("Adjustment reason must have at least 10 characters");
        }
        reason = reason.trim();
        Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        referenceType = (referenceType != null && !referenceType.isBlank()) ? referenceType.trim() : null;
    }
}
