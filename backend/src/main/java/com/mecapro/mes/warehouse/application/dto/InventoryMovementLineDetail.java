package com.mecapro.mes.warehouse.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementLineDetail(
        UUID id,
        UUID movementId,
        int lineNumber,
        UUID itemId,
        String itemCode,
        String itemName,
        UUID lotId,
        String lotNumber,
        UUID fromLocationId,
        String fromLocationCode,
        UUID toLocationId,
        String toLocationCode,
        BigDecimal quantity,
        Instant createdAt
) {
}
