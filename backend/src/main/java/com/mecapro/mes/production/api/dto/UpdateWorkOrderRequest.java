package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateWorkOrderRequest(
        @Size(max = 64, message = "customerReference must not exceed 64 characters")
        String customerReference,

        String description,

        LocalDate requiredDate
) {}
