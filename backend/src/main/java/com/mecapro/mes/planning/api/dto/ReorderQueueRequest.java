package com.mecapro.mes.planning.api.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReorderQueueRequest(
        @NotNull(message = "scheduledDate is required")
        LocalDate scheduledDate,

        @NotNull(message = "shiftId is required")
        UUID shiftId,

        @NotNull(message = "orderedScheduleIds is required")
        List<UUID> orderedScheduleIds
) {}
