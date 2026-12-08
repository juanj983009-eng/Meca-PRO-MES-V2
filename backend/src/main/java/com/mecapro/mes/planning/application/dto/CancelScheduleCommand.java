package com.mecapro.mes.planning.application.dto;

import java.util.UUID;

public record CancelScheduleCommand(
        UUID scheduleId,
        String reason,
        UUID actorUserId
) {}
