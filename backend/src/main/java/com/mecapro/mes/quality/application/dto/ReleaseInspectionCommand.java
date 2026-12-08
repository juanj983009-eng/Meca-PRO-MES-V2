package com.mecapro.mes.quality.application.dto;

import java.time.Instant;
import java.util.UUID;

public record ReleaseInspectionCommand(
        UUID inspectionId,
        UUID actorUserId,
        String notes,
        Instant releasedAt
) {
    public ReleaseInspectionCommand(UUID inspectionId, UUID actorUserId, String notes) {
        this(inspectionId, actorUserId, notes, null);
    }
}
