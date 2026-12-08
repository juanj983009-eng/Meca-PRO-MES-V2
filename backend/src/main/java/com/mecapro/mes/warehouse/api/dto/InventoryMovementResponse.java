package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.InventoryMovementDetail;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.MovementStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryMovementResponse(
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
        List<InventoryMovementLineResponse> lines
) {
    public static InventoryMovementResponse from(InventoryMovementDetail d) {
        return new InventoryMovementResponse(
                d.id(),
                d.companyId(),
                d.plantId(),
                d.movementNumber(),
                d.movementType(),
                d.status(),
                d.referenceType(),
                d.referenceId(),
                d.reason(),
                d.performedByUserId(),
                d.occurredAt(),
                d.createdAt(),
                d.lines() != null ? d.lines().stream().map(InventoryMovementLineResponse::from).toList() : List.of()
        );
    }
}
