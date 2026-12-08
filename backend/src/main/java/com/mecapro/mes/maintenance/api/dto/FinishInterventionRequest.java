package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.domain.InterventionResult;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FinishInterventionRequest(
        @NotNull(message = "result is required")
        InterventionResult result,
        @Size(max = 1000, message = "diagnosis cannot exceed 1000 characters")
        String diagnosis,
        @Size(max = 1000, message = "actionsPerformed cannot exceed 1000 characters")
        String actionsPerformed,
        @Size(max = 500, message = "observations cannot exceed 500 characters")
        String observations
) {
}
