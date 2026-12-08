package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.domain.ItemType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateItemRequest(
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 255) String description,
        @NotNull ItemType itemType,
        @NotBlank @Size(max = 16) String unitOfMeasure,
        boolean lotTracked,
        @PositiveOrZero BigDecimal minStock,
        @NotNull Boolean active
) {}
