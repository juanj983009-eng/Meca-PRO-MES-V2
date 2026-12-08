package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.HpPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateHpRequest(
        @NotBlank(message = "code is required")
        @Size(max = 32, message = "code must not exceed 32 characters")
        String code,

        @NotNull(message = "sequenceInOrder is required")
        @Positive(message = "sequenceInOrder must be greater than zero")
        Integer sequenceInOrder,

        @NotNull(message = "plannedQty is required")
        @Positive(message = "plannedQty must be greater than zero")
        BigDecimal plannedQty,

        @NotBlank(message = "unitOfMeasure is required")
        @Size(max = 16, message = "unitOfMeasure must not exceed 16 characters")
        String unitOfMeasure,

        HpPriority priority,

        @Size(max = 255, message = "description must not exceed 255 characters")
        String description
) {}
