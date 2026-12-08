package com.mecapro.mes.planning.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record RescheduleOperationRequest(
        @NotNull(message = "targetWorkstationId is required")
        UUID targetWorkstationId,

        @NotNull(message = "targetShiftId is required")
        UUID targetShiftId,

        @NotNull(message = "targetScheduledDate is required")
        LocalDate targetScheduledDate,

        @Positive(message = "targetQueuePosition must be positive")
        Integer targetQueuePosition,

        @NotBlank(message = "reason must not be blank")
        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {}
