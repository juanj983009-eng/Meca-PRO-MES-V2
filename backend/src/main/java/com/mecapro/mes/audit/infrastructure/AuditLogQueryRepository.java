package com.mecapro.mes.audit.infrastructure;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.domain.AuditLog;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public class AuditLogQueryRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public List<AuditLog> findAuthorizedLogs(
            UUID companyId,
            boolean hasCompanyScope,
            Set<UUID> allowedPlantIds,
            UUID plantIdFilter,
            AuditAction actionFilter,
            String entityTypeFilter,
            Instant from,
            Instant to,
            int limit
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<AuditLog> cq = cb.createQuery(AuditLog.class);
        Root<AuditLog> root = cq.from(AuditLog.class);

        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(root.get("companyId"), companyId));

        if (!hasCompanyScope) {
            if (allowedPlantIds == null || allowedPlantIds.isEmpty()) {
                return List.of();
            }
            predicates.add(root.get("plantId").in(allowedPlantIds));
        }

        if (plantIdFilter != null) {
            predicates.add(cb.equal(root.get("plantId"), plantIdFilter));
        }
        if (actionFilter != null) {
            predicates.add(cb.equal(root.get("action"), actionFilter));
        }
        if (entityTypeFilter != null && !entityTypeFilter.isBlank()) {
            predicates.add(cb.equal(cb.lower(root.get("entityType")), entityTypeFilter.trim().toLowerCase()));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), to));
        }

        cq.where(predicates.toArray(Predicate[]::new));
        cq.orderBy(cb.desc(root.get("occurredAt")), cb.desc(root.get("id")));

        return entityManager.createQuery(cq)
                .setMaxResults(limit)
                .getResultList();
    }
}
