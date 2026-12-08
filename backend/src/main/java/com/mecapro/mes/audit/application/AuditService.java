package com.mecapro.mes.audit.application;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.domain.AuditLog;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditService(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = Objects.requireNonNull(auditLogRepository, "auditLogRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public AuditLog record(
            UUID companyId,
            UUID plantId,
            UUID actorUserId,
            String actorUsername,
            AuditAction action,
            String entityType,
            UUID entityId,
            AuditMetadata metadata
    ) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(entityType, "entityType must not be null");
        Objects.requireNonNull(entityId, "entityId must not be null");
        Objects.requireNonNull(metadata, "metadata must not be null");

        String safeUsername = (actorUsername != null && !actorUsername.isBlank())
                ? actorUsername.trim()
                : "system";
        String summary = AuditSummaryFormatter.format(action, metadata);
        Instant now = clock.instant();

        AuditLog entry = new AuditLog(
                UUID.randomUUID(),
                companyId,
                plantId,
                actorUserId,
                safeUsername,
                action,
                entityType.trim(),
                entityId,
                summary,
                metadata.toMap(),
                now
        );
        return auditLogRepository.save(entry);
    }
}
