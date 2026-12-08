package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record AddRiskAssessmentItemRequest(
        @NotBlank @Size(max = 100) String processName,
        @NotBlank @Size(max = 200) String activity,
        @NotNull Boolean routine,
        @NotBlank String hazard,
        @NotBlank String risk,
        @NotBlank String existingControls,
        String proposedControls,
        @NotNull @Min(1) @Max(5) Integer probability,
        @NotNull @Min(1) @Max(5) Integer severity,
        UUID responsibleUserId
) {}
