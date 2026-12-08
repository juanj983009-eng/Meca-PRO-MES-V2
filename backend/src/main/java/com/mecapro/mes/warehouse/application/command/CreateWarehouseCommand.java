package com.mecapro.mes.warehouse.application.command;

import com.mecapro.mes.warehouse.domain.WarehouseType;

import java.util.Objects;
import java.util.UUID;

public record CreateWarehouseCommand(
        UUID plantId,
        String code,
        String name,
        WarehouseType warehouseType,
        Boolean active
) {
    public CreateWarehouseCommand {
        Objects.requireNonNull(plantId, "plantId must not be null");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }
}
