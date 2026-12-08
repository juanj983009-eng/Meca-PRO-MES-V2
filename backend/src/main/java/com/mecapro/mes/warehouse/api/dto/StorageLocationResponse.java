package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.StorageLocationDetail;

import java.time.Instant;
import java.util.UUID;

public record StorageLocationResponse(
        UUID id,
        UUID warehouseId,
        String code,
        String name,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static StorageLocationResponse from(StorageLocationDetail d) {
        return new StorageLocationResponse(
                d.id(),
                d.warehouseId(),
                d.code(),
                d.name(),
                d.active(),
                d.createdAt(),
                d.updatedAt()
        );
    }
}
