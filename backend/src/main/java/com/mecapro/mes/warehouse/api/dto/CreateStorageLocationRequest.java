package com.mecapro.mes.warehouse.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateStorageLocationRequest(
        @NotNull UUID warehouseId,
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 150) String name,
        Boolean active
) {}
