package com.mecapro.mes.quality.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DisposeReworkCommand(
        UUID nonConformityId,
        String reworkDescription,
        Integer estimatedMinutes,
        UUID actorUserId,
        Instant disposedAt
) {
    public DisposeReworkCommand(UUID nonConformityId, String reworkDescription, Integer estimatedMinutes, UUID actorUserId) {
        this(nonConformityId, reworkDescription, estimatedMinutes, actorUserId, null);
    }
}
