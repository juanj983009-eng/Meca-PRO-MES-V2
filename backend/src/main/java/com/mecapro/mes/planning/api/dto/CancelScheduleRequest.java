package com.mecapro.mes.planning.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelScheduleRequest(
        @NotBlank(message = "reason must not be blank")
        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {}
