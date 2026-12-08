package com.mecapro.mes.warehouse.application.dto;

import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.MovementStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryMovementDetail(
        UUID id,
        UUID companyId,
        UUID plantId,
        String movementNumber,
        InventoryMovementType movementType,
        MovementStatus status,
        String referenceType,
        UUID referenceId,
        String reason,
        UUID performedByUserId,
        Instant occurredAt,
        Instant createdAt,
        List<InventoryMovementLineDetail> lines
) {
    public InventoryMovementDetail {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
