package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateRiskAssessmentRequest(
        @NotNull UUID companyId,
        @NotNull UUID plantId,
        UUID areaId,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 200) String name
) {}
