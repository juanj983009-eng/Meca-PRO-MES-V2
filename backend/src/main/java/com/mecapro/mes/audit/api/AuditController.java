package com.mecapro.mes.audit.api;

import com.mecapro.mes.audit.api.dto.AuditLogDto;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogQueryRepository;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditController {

    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 200;

    private final AuditLogQueryRepository auditLogQueryRepository;
    private final PolicyService policyService;
    private final PlantRepository plantRepository;

    public AuditController(
            AuditLogQueryRepository auditLogQueryRepository,
            PolicyService policyService,
            PlantRepository plantRepository
    ) {
        this.auditLogQueryRepository = Objects.requireNonNull(auditLogQueryRepository, "auditLogQueryRepository must not be null");
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDITORIA_VER')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AuditLogDto>> listAuditLogs(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "action", required = false) AuditAction action,
            @RequestParam(name = "entityType", required = false) String entityType,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(name = "limit", required = false) Integer limit,
            Authentication auth
    ) {
        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            throw new AccessDeniedException("User is not authenticated");
        }

        int effectiveLimit = limit != null ? limit : DEFAULT_LIMIT;
        if (effectiveLimit < 1 || effectiveLimit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        }

        UUID resolvedCompanyId = resolveCompanyId(auth, userDetails, companyId);

        boolean hasCompanyScope = userDetails.getScopes().stream()
                .anyMatch(s -> s.scopeType() == ScopeType.COMPANY && resolvedCompanyId.equals(s.companyId()));

        Set<UUID> allowedPlantIds = new LinkedHashSet<>();
        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                plantRepository.findById(scope.plantId()).ifPresent(plant -> {
                    if (resolvedCompanyId.equals(plant.getCompany().getId())) {
                        allowedPlantIds.add(plant.getId());
                    }
                });
            }
        }

        if (!hasCompanyScope && allowedPlantIds.isEmpty()) {
            throw new AccessDeniedException("Access denied: AREA scope does not grant company or plant audit access");
        }

        if (plantId != null) {
            boolean plantAuthorized = hasCompanyScope
                    ? plantRepository.findById(plantId).map(p -> resolvedCompanyId.equals(p.getCompany().getId())).orElse(false)
                    : allowedPlantIds.contains(plantId);
            if (!plantAuthorized) {
                throw new AccessDeniedException("Access denied: requested plantId is out of user scope");
            }
        }

        List<AuditLogDto> result = auditLogQueryRepository.findAuthorizedLogs(
                        resolvedCompanyId,
                        hasCompanyScope,
                        allowedPlantIds,
                        plantId,
                        action,
                        entityType,
                        from,
                        to,
                        effectiveLimit
                ).stream()
                .map(AuditLogDto::fromEntity)
                .toList();

        return ResponseEntity.ok(result);
    }

    private UUID resolveCompanyId(Authentication auth, AppUserDetails userDetails, UUID requestedCompanyId) {
        if (requestedCompanyId != null) {
            if (!policyService.isCompanyInScope(auth, requestedCompanyId)) {
                throw new AccessDeniedException("Access denied: requested companyId is out of user scope");
            }
            return requestedCompanyId;
        }
        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && scope.companyId() != null) {
                return scope.companyId();
            }
            if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                UUID found = plantRepository.findById(scope.plantId())
                        .map(p -> p.getCompany().getId())
                        .orElse(null);
                if (found != null) {
                    return found;
                }
            }
        }
        throw new AccessDeniedException("User has no COMPANY or PLANT scope for audit access");
    }
}
