package com.mecapro.mes.warehouse.application.command;

import java.util.Objects;
import java.util.UUID;

public record CreateStorageLocationCommand(
        UUID warehouseId,
        String code,
        String name,
        Boolean active
) {
    public CreateStorageLocationCommand {
        Objects.requireNonNull(warehouseId, "warehouseId must not be null");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }
}
