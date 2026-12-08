package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.WarehouseDetail;
import com.mecapro.mes.warehouse.domain.WarehouseType;

import java.time.Instant;
import java.util.UUID;

public record WarehouseResponse(
        UUID id,
        UUID plantId,
        String code,
        String name,
        WarehouseType warehouseType,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static WarehouseResponse from(WarehouseDetail d) {
        return new WarehouseResponse(
                d.id(),
                d.plantId(),
                d.code(),
                d.name(),
                d.warehouseType(),
                d.active(),
                d.createdAt(),
                d.updatedAt()
        );
    }
}
