package com.mecapro.mes.warehouse.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record AdjustmentRequest(
        @NotNull @Pattern(regexp = "ADJUSTMENT_IN|ADJUSTMENT_OUT", message = "adjustmentType must be ADJUSTMENT_IN or ADJUSTMENT_OUT")
        String adjustmentType,

        @NotNull UUID itemId,
        @NotNull UUID locationId,
        UUID lotId,
        @NotNull @Positive BigDecimal quantity,
        @NotBlank @Size(min = 10, max = 255, message = "reason must be at least 10 characters long") String reason,
        @Size(max = 500) String notes
) {}
