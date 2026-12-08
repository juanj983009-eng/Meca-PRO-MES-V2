package com.mecapro.mes.audit.api.dto;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.domain.AuditLog;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditLogDto(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID actorUserId,
        String actorUsername,
        AuditAction action,
        String entityType,
        UUID entityId,
        String summary,
        Map<String, Object> metadata,
        Instant occurredAt
) {
    public static AuditLogDto fromEntity(AuditLog entity) {
        return new AuditLogDto(
                entity.getId(),
                entity.getCompanyId(),
                entity.getPlantId(),
                entity.getActorUserId(),
                entity.getActorUsername(),
                entity.getAction(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getSummary(),
                entity.getMetadataJson(),
                entity.getOccurredAt()
        );
    }
}
