package com.mecapro.mes.audit.infrastructure;

import com.mecapro.mes.audit.domain.AuditLog;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Restricted repository contract for {@link AuditLog}:
 * exposes only {@code save} and read queries (no {@code delete*} methods).
 * Note: Spring Data {@code save} may invoke {@code merge} for existing IDs,
 * which is ignored by Hibernate {@code @Immutable} and blocked at DB level
 * by {@code trg_audit_logs_append_only}.
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    AuditLog save(AuditLog entity);

    List<AuditLog> findByCompanyIdOrderByOccurredAtDesc(UUID companyId);

    List<AuditLog> findByCompanyIdAndPlantIdInOrderByOccurredAtDesc(UUID companyId, List<UUID> plantIds);
}
