package com.mecapro.mes.warehouse.application.dto;

import com.mecapro.mes.warehouse.domain.StorageLocation;

import java.time.Instant;
import java.util.UUID;

public record StorageLocationDetail(
        UUID id,
        UUID warehouseId,
        String code,
        String name,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static StorageLocationDetail fromEntity(StorageLocation location) {
        return new StorageLocationDetail(
                location.getId(),
                location.getWarehouseId(),
                location.getCode(),
                location.getName(),
                location.isActive(),
                location.getCreatedAt(),
                location.getUpdatedAt()
        );
    }
}
