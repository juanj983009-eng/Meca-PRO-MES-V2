package com.mecapro.mes.downtime.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record StartDowntimeRequest(
        @NotNull(message = "reasonId is required")
        UUID reasonId,

        @Size(max = 500, message = "note must not exceed 500 characters")
        String note
) {
}
