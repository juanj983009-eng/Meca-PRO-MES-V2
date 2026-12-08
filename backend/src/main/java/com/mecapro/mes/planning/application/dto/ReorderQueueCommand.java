package com.mecapro.mes.planning.application.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReorderQueueCommand(
        UUID workstationId,
        LocalDate scheduledDate,
        UUID shiftId,
        List<UUID> orderedScheduleIds,
        UUID actorUserId
) {}
