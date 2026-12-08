package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.InventoryMovementLineDetail;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementLineResponse(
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
    public static InventoryMovementLineResponse from(InventoryMovementLineDetail d) {
        return new InventoryMovementLineResponse(
                d.id(),
                d.movementId(),
                d.lineNumber(),
                d.itemId(),
                d.itemCode(),
                d.itemName(),
                d.lotId(),
                d.lotNumber(),
                d.fromLocationId(),
                d.fromLocationCode(),
                d.toLocationId(),
                d.toLocationCode(),
                d.quantity(),
                d.createdAt()
        );
    }
}
