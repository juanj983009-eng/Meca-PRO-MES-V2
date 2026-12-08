package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.domain.WarehouseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateWarehouseRequest(
        @NotNull UUID plantId,
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 150) String name,
        WarehouseType warehouseType,
        Boolean active
) {}
