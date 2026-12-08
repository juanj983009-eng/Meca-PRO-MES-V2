package com.mecapro.mes.warehouse.application.dto;

import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;

import java.time.Instant;
import java.util.UUID;

public record WarehouseDetail(
        UUID id,
        UUID plantId,
        String code,
        String name,
        WarehouseType warehouseType,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static WarehouseDetail fromEntity(Warehouse warehouse) {
        return new WarehouseDetail(
                warehouse.getId(),
                warehouse.getPlantId(),
                warehouse.getCode(),
                warehouse.getName(),
                warehouse.getWarehouseType(),
                warehouse.isActive(),
                warehouse.getCreatedAt(),
                warehouse.getUpdatedAt()
        );
    }
}
