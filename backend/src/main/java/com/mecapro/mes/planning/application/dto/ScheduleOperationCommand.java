package com.mecapro.mes.planning.application.dto;

import java.time.LocalDate;
import java.util.UUID;

public record ScheduleOperationCommand(
        UUID operationId,
        UUID workstationId,
        UUID shiftId,
        LocalDate scheduledDate,
        Integer requestedQueuePosition,
        UUID actorUserId
) {}
