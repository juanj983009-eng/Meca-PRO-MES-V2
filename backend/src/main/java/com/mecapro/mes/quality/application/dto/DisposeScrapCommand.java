package com.mecapro.mes.quality.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DisposeScrapCommand(
        UUID nonConformityId,
        String reasonCode,
        String notes,
        UUID actorUserId,
        Instant disposedAt
) {
    public DisposeScrapCommand(UUID nonConformityId, String reasonCode, String notes, UUID actorUserId) {
        this(nonConformityId, reasonCode, notes, actorUserId, null);
    }
}
