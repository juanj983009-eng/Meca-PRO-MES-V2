package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.UUID;

public record CreateSigCorrectiveActionRequest(
        @NotBlank String description,
        UUID responsibleWorkerId,
        LocalDate dueDate
) {}
