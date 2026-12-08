package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record CreateOperationRequest(
        @NotNull(message = "sequenceNo is required")
        @Positive(message = "sequenceNo must be greater than zero")
        Integer sequenceNo,

        @NotBlank(message = "code is required")
        @Size(max = 32, message = "code must not exceed 32 characters")
        String code,

        @NotBlank(message = "operationType is required")
        @Size(max = 32, message = "operationType must not exceed 32 characters")
        String operationType,

        @NotBlank(message = "description is required")
        @Size(max = 255, message = "description must not exceed 255 characters")
        String description,

        @Positive(message = "estimatedDurationMinutes must be greater than zero")
        Integer estimatedDurationMinutes,

        Set<UUID> requiredCapabilityIds
) {}
