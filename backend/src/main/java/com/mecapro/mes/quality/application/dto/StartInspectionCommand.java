package com.mecapro.mes.quality.application.dto;

import java.time.Instant;
import java.util.UUID;

public record StartInspectionCommand(
        UUID hpId,
        UUID actorUserId,
        String observations,
        Instant startedAt
) {
    public StartInspectionCommand(UUID hpId, UUID actorUserId) {
        this(hpId, actorUserId, null, null);
    }
}
