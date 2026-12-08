package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.ScopeAssignmentItem;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class IdentityAuthorizationService {

    private static final String ADMIN_ROLE_CODE = "ADMINISTRADOR";

    private final PolicyService policyService;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;

    public IdentityAuthorizationService(
            PolicyService policyService,
            PlantRepository plantRepository,
            AreaRepository areaRepository) {
        this.policyService = policyService;
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
    }

    public AppUserDetails requireActor(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AppUserDetails details)) {
            throw new AccessDeniedException("Authenticated user details are required");
        }
        return details;
    }

    public Set<UUID> getAllowedCompanyIds(Authentication auth) {
        AppUserDetails actor = requireActor(auth);
        Set<UUID> companyIds = new HashSet<>();
        for (UserScopeDto scope : actor.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && scope.companyId() != null) {
                companyIds.add(scope.companyId());
            } else if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                plantRepository.findById(scope.plantId())
                        .ifPresent(p -> companyIds.add(p.getCompany().getId()));
            } else if (scope.scopeType() == ScopeType.AREA && scope.areaId() != null) {
                areaRepository.findById(scope.areaId())
                        .ifPresent(a -> companyIds.add(a.getPlant().getCompany().getId()));
            }
        }
        return companyIds;
    }

    public boolean canManageCompany(Authentication auth, UUID companyId) {
        return companyId != null && getAllowedCompanyIds(auth).contains(companyId);
    }

    public boolean isUserVisibleToActor(Authentication auth, User targetUser) {
        UUID targetCompanyId = targetUser.getCompany().getId();
        if (policyService.isStrictCompanyScope(auth, targetCompanyId)) {
            return true;
        }
        if (!canManageCompany(auth, targetCompanyId)) {
            return false;
        }
        if (targetUser.getScopes() == null || targetUser.getScopes().isEmpty()) {
            return false;
        }
        Set<UUID> allowedPlantIds = policyService.getAllowedPlantIds(auth);
        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);
        for (UserScope scope : targetUser.getScopes()) {
            if (scope.getScopeType() == ScopeType.COMPANY) {
                return false;
            }
            if (scope.getScopeType() == ScopeType.PLANT) {
                if (scope.getPlant() == null || !allowedPlantIds.contains(scope.getPlant().getId())) {
                    return false;
                }
            }
            if (scope.getScopeType() == ScopeType.AREA) {
                if (scope.getArea() == null || !allowedAreaIds.contains(scope.getArea().getId())) {
                    return false;
                }
            }
        }
        return true;
    }

    public void assertCanCreateUser(
            Authentication auth,
            UUID companyId,
            Collection<String> roleCodes,
            List<ScopeAssignmentItem> initialScopes) {
        if (!canManageCompany(auth, companyId)) {
            throw new AccessDeniedException("Access denied: company " + companyId + " is out of actor scope");
        }
        assertRolesAllowedForActor(auth, companyId, roleCodes);

        boolean hasCompanyScope = policyService.isStrictCompanyScope(auth, companyId);
        boolean hasInitialScopes = initialScopes != null && !initialScopes.isEmpty();
        if (!hasCompanyScope && !hasInitialScopes) {
            throw new AccessDeniedException(
                    "Access denied: actors without COMPANY scope must assign at least one initial scope within their reach");
        }
        if (hasInitialScopes) {
            validateScopeAssignments(auth, companyId, initialScopes);
        }
    }

    public void assertCanManageUser(Authentication auth, User targetUser) {
        AppUserDetails actor = requireActor(auth);
        if (Objects.equals(actor.getId(), targetUser.getId())) {
            throw new AccessDeniedException("Access denied: self-modification of roles, scopes, or status is forbidden");
        }
        if (!isUserVisibleToActor(auth, targetUser)) {
            throw new AccessDeniedException("Access denied: target user is outside actor scope");
        }
    }

    public void assertCanAssignRoles(Authentication auth, User targetUser, Collection<String> roleCodes) {
        assertCanManageUser(auth, targetUser);
        assertRolesAllowedForActor(auth, targetUser.getCompany().getId(), roleCodes);
    }

    public void assertCanAssignScopes(Authentication auth, User targetUser, List<ScopeAssignmentItem> items) {
        assertCanManageUser(auth, targetUser);
        validateScopeAssignments(auth, targetUser.getCompany().getId(), items);
    }

    private void validateScopeAssignments(Authentication auth, UUID targetCompanyId, List<ScopeAssignmentItem> items) {
        if (!policyService.hasPermission(auth, "SCOPE_ADMINISTRAR")) {
            throw new AccessDeniedException("Access denied: SCOPE_ADMINISTRAR permission is required to assign scopes");
        }
        boolean hasCompanyScope = policyService.isStrictCompanyScope(auth, targetCompanyId);
        Set<UUID> allowedPlantIds = policyService.getAllowedPlantIds(auth);
        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);

        for (ScopeAssignmentItem item : items) {
            if (item == null || item.scopeType() == null) {
                throw new IllegalArgumentException("scopeType is required for each scope item");
            }
            if (item.scopeType() == ScopeType.COMPANY) {
                if (item.companyId() == null) {
                    throw new IllegalArgumentException("companyId is required for COMPANY scope");
                }
                if (!hasCompanyScope || !Objects.equals(item.companyId(), targetCompanyId)) {
                    throw new AccessDeniedException("Access denied: cannot assign COMPANY scope");
                }
            } else if (item.scopeType() == ScopeType.PLANT) {
                if (item.plantId() == null) {
                    throw new IllegalArgumentException("plantId is required for PLANT scope");
                }
                Plant plant = plantRepository.findById(item.plantId())
                        .orElseThrow(() -> new NoSuchElementException("Plant not found for scope: " + item.plantId()));
                if (!Objects.equals(plant.getCompany().getId(), targetCompanyId)) {
                    throw new AccessDeniedException("Access denied: plant does not belong to target user company");
                }
                if (!hasCompanyScope && !allowedPlantIds.contains(plant.getId())) {
                    throw new AccessDeniedException("Access denied: cannot assign scope for plant " + plant.getId());
                }
            } else if (item.scopeType() == ScopeType.AREA) {
                if (item.areaId() == null) {
                    throw new IllegalArgumentException("areaId is required for AREA scope");
                }
                Area area = areaRepository.findById(item.areaId())
                        .orElseThrow(() -> new NoSuchElementException("Area not found for scope: " + item.areaId()));
                if (!Objects.equals(area.getPlant().getCompany().getId(), targetCompanyId)) {
                    throw new AccessDeniedException("Access denied: area does not belong to target user company");
                }
                if (!hasCompanyScope && !allowedAreaIds.contains(area.getId())) {
                    throw new AccessDeniedException("Access denied: cannot assign scope for area " + area.getId());
                }
            }
        }
    }

    private void assertRolesAllowedForActor(Authentication auth, UUID companyId, Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return;
        }
        boolean hasCompanyScope = policyService.isStrictCompanyScope(auth, companyId);
        if (!hasCompanyScope && roleCodes.stream().anyMatch(ADMIN_ROLE_CODE::equalsIgnoreCase)) {
            throw new AccessDeniedException("Access denied: only COMPANY-scoped actors can assign ADMINISTRADOR");
        }
    }
}
