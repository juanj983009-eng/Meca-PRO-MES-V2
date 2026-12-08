package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record UpdateOperationRequest(
        @Size(max = 255, message = "description must not exceed 255 characters")
        String description,

        @Positive(message = "estimatedDurationMinutes must be greater than zero")
        Integer estimatedDurationMinutes,

        Set<UUID> requiredCapabilityIds
) {}
