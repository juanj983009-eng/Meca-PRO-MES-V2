package com.mecapro.mes.planning.application.dto;

import java.time.LocalDate;
import java.util.UUID;

public record RescheduleOperationCommand(
        UUID activeScheduleId,
        UUID targetWorkstationId,
        UUID targetShiftId,
        LocalDate targetScheduledDate,
        Integer targetQueuePosition,
        String reason,
        UUID actorUserId
) {}
