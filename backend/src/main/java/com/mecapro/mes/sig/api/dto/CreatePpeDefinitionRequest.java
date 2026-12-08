package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreatePpeDefinitionRequest(
        @NotNull UUID companyId,
        @NotNull UUID itemId,
        @Positive Integer replacementDays,
        @NotNull Boolean requiresReturn,
        @NotNull Boolean active,
        @Size(max = 2000) String purpose,
        @Size(max = 2000) String characteristics,
        @Size(max = 2000) String usageRecommendations
) {}
