package com.mecapro.mes.quality.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record CompleteInspectionRequest(
        @NotNull(message = "inspectedQty must not be null")
        @Positive(message = "inspectedQty must be greater than zero")
        BigDecimal inspectedQty,
        @NotNull(message = "conformingQty must not be null")
        @PositiveOrZero(message = "conformingQty must be greater than or equal to zero")
        BigDecimal conformingQty,
        @NotNull(message = "nonconformingQty must not be null")
        @PositiveOrZero(message = "nonconformingQty must be greater than or equal to zero")
        BigDecimal nonconformingQty,
        String observations,
        List<@Valid MeasurementRequest> measurements
) {}
