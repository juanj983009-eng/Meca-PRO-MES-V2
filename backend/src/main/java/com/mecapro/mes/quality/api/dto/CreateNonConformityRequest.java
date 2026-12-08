package com.mecapro.mes.quality.api.dto;

import com.mecapro.mes.quality.domain.DefectCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreateNonConformityRequest(
        @NotNull(message = "affectedQty must not be null")
        @Positive(message = "affectedQty must be greater than zero")
        BigDecimal affectedQty,
        @NotNull(message = "defectCode must not be null")
        DefectCode defectCode,
        @NotBlank(message = "description must not be blank")
        String description
) {}
