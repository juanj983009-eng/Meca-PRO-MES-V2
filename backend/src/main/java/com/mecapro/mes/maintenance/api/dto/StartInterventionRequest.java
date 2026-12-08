package com.mecapro.mes.maintenance.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record StartInterventionRequest(
        @NotNull(message = "technicianWorkerId is required")
        UUID technicianWorkerId,
        @Size(max = 500, message = "observations cannot exceed 500 characters")
        String observations
) {
}
