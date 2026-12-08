package com.mecapro.mes.planning.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.UUID;

public record ScheduleOperationRequest(
        @NotNull(message = "workstationId is required")
        UUID workstationId,

        @NotNull(message = "shiftId is required")
        UUID shiftId,

        @NotNull(message = "scheduledDate is required")
        LocalDate scheduledDate,

        @Positive(message = "queuePosition must be positive")
        Integer queuePosition
) {}
