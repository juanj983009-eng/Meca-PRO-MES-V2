package com.mecapro.mes.quality.api.dto;

import com.mecapro.mes.quality.domain.MeasurementType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record MeasurementRequest(
        @NotBlank(message = "characteristic must not be blank")
        String characteristic,
        @NotNull(message = "measurementType must not be null")
        MeasurementType measurementType,
        BigDecimal nominalValue,
        BigDecimal toleranceMin,
        BigDecimal toleranceMax,
        BigDecimal measuredValue,
        String observedValue,
        @NotNull(message = "conforming must not be null")
        Boolean conforming,
        String notes
) {}
