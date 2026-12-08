package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.UUID;

public record DeliverPpeRequest(
        @NotNull UUID companyId,
        @NotNull UUID workerId,
        @NotNull UUID ppeDefinitionId,
        @NotNull UUID sourceLocationId,
        UUID lotId,
        @NotNull @Positive Integer quantity,
        LocalDate expiresAt,
        String notes
) {}
