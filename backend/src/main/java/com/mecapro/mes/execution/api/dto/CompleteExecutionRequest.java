package com.mecapro.mes.execution.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CompleteExecutionRequest(
        @NotNull(message = "processedQty is required")
        @DecimalMin(value = "0.001", inclusive = true, message = "processedQty must be greater than zero")
        BigDecimal processedQty
) {}
