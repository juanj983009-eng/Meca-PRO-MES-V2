package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.WorkOrderOrigin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CreateWorkOrderRequest(
        @NotNull(message = "plantId is required")
        UUID plantId,

        UUID customerId,

        @NotBlank(message = "code is required")
        @Size(max = 32, message = "code must not exceed 32 characters")
        String code,

        @NotNull(message = "itemId is required")
        UUID itemId,

        @NotNull(message = "origin is required")
        WorkOrderOrigin origin,

        @Size(max = 64, message = "customerReference must not exceed 64 characters")
        String customerReference,

        @NotBlank(message = "description is required")
        String description,

        @NotNull(message = "requestedQty is required")
        @Positive(message = "requestedQty must be greater than zero")
        BigDecimal requestedQty,

        @NotBlank(message = "unitOfMeasure is required")
        @Size(max = 16, message = "unitOfMeasure must not exceed 16 characters")
        String unitOfMeasure,

        Instant receivedAt,

        LocalDate requiredDate
) {}
