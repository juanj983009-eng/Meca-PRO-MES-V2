package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.HpPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeHpPriorityRequest(
        @NotNull(message = "priority is required")
        HpPriority priority,

        @NotBlank(message = "reason is required")
        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {}
