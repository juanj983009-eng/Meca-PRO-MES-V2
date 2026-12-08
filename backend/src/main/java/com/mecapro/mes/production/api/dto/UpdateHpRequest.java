package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateHpRequest(
        @Positive(message = "plannedQty must be greater than zero")
        BigDecimal plannedQty,

        @Size(max = 255, message = "description must not exceed 255 characters")
        String description
) {}
