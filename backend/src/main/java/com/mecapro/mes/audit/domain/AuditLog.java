package com.mecapro.mes.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "audit_logs", schema = "app")
public class AuditLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false, updatable = false)
    private UUID companyId;

    @Column(name = "plant_id", updatable = false)
    private UUID plantId;

    @Column(name = "actor_user_id", updatable = false)
    private UUID actorUserId;

    @Column(name = "actor_username", length = 100, nullable = false, updatable = false)
    private String actorUsername;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", length = 64, nullable = false, updatable = false)
    private AuditAction action;

    @Column(name = "entity_type", length = 64, nullable = false, updatable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    @Column(name = "summary", length = 300, nullable = false, updatable = false)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata_json", columnDefinition = "jsonb", nullable = false, updatable = false)
    private Map<String, Object> metadataJson = new LinkedHashMap<>();

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected AuditLog() {
    }

    public AuditLog(
            UUID id,
            UUID companyId,
            UUID plantId,
            UUID actorUserId,
            String actorUsername,
            AuditAction action,
            String entityType,
            UUID entityId,
            String summary,
            Map<String, Object> metadataJson,
            Instant occurredAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.plantId = plantId;
        this.actorUserId = actorUserId;
        this.actorUsername = Objects.requireNonNull(actorUsername, "actorUsername must not be null");
        this.action = Objects.requireNonNull(action, "action must not be null");
        this.entityType = Objects.requireNonNull(entityType, "entityType must not be null");
        this.entityId = Objects.requireNonNull(entityId, "entityId must not be null");
        this.summary = Objects.requireNonNull(summary, "summary must not be null");
        this.metadataJson = metadataJson != null ? new LinkedHashMap<>(metadataJson) : new LinkedHashMap<>();
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getPlantId() {
        return plantId;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getSummary() {
        return summary;
    }

    public Map<String, Object> getMetadataJson() {
        return Collections.unmodifiableMap(metadataJson);
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
