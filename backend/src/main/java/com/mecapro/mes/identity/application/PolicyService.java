package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service("policyService")
public class PolicyService {

    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;

    public PolicyService(PlantRepository plantRepository, AreaRepository areaRepository) {
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
    }

    public boolean hasPermission(Authentication auth, String permissionCode) {
        if (auth == null || !auth.isAuthenticated() || permissionCode == null) {
            return false;
        }
        return auth.getAuthorities().stream()
            .anyMatch(a -> Objects.equals(a.getAuthority(), permissionCode));
    }

    @Transactional(readOnly = true)
    public boolean isPlantInScope(Authentication auth, UUID plantId) {
        if (auth == null || !auth.isAuthenticated() || plantId == null) {
            return false;
        }
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return false;
        }

        List<UserScopeDto> scopes = userDetails.getScopes();
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY) {
                boolean matches = plantRepository.findById(plantId)
                    .map(p -> Objects.equals(p.getCompany().getId(), scope.companyId()))
                    .orElse(false);
                if (matches) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.PLANT) {
                if (Objects.equals(scope.plantId(), plantId)) {
                    return true;
                }
            }
            // AREA scope strictly confines to that area and does not grant plant-level access
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean isAreaInScope(Authentication auth, UUID areaId) {
        if (auth == null || !auth.isAuthenticated() || areaId == null) {
            return false;
        }
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return false;
        }

        List<UserScopeDto> scopes = userDetails.getScopes();
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY) {
                boolean matches = areaRepository.findById(areaId)
                    .map(a -> Objects.equals(a.getPlant().getCompany().getId(), scope.companyId()))
                    .orElse(false);
                if (matches) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.PLANT) {
                boolean matches = areaRepository.findById(areaId)
                    .map(a -> Objects.equals(a.getPlant().getId(), scope.plantId()))
                    .orElse(false);
                if (matches) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.AREA) {
                if (Objects.equals(scope.areaId(), areaId)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean isCompanyInScope(Authentication auth, UUID companyId) {
        if (auth == null || !auth.isAuthenticated() || companyId == null) {
            return false;
        }
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return false;
        }

        List<UserScopeDto> scopes = userDetails.getScopes();
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY) {
                if (Objects.equals(scope.companyId(), companyId)) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                boolean matches = plantRepository.findById(scope.plantId())
                    .map(p -> Objects.equals(p.getCompany().getId(), companyId))
                    .orElse(false);
                if (matches) {
                    return true;
                }
            }
            // AREA scope strictly confines to that area and does not grant company-level access
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean isStrictCompanyScope(Authentication auth, UUID companyId) {
        if (auth == null || !auth.isAuthenticated() || companyId == null) {
            return false;
        }
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return false;
        }

        List<UserScopeDto> scopes = userDetails.getScopes();
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY && Objects.equals(scope.companyId(), companyId)) {
                return true;
            }
        }
        return false;
    }

    public void checkPlantAccess(Authentication auth, String permissionCode, UUID plantId) {
        if (!hasPermission(auth, permissionCode)) {
            throw new AccessDeniedException("Access denied: missing permission " + permissionCode);
        }
        if (!isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
    }

    public void checkAreaAccess(Authentication auth, String permissionCode, UUID areaId) {
        if (!hasPermission(auth, permissionCode)) {
            throw new AccessDeniedException("Access denied: missing permission " + permissionCode);
        }
        if (!isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: area " + areaId + " is out of user scope");
        }
    }

    @Transactional(readOnly = true)
    public Set<UUID> getAllowedPlantIds(Authentication auth) {
        Set<UUID> allowed = new HashSet<>();
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return allowed;
        }
        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && scope.companyId() != null) {
                plantRepository.findByCompanyId(scope.companyId()).forEach(p -> allowed.add(p.getId()));
            } else if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                allowed.add(scope.plantId());
            }
        }
        return allowed;
    }

    @Transactional(readOnly = true)
    public Set<UUID> getAllowedAreaIds(Authentication auth) {
        Set<UUID> allowed = new HashSet<>();
        AppUserDetails userDetails = extractUserDetails(auth);
        if (userDetails == null) {
            return allowed;
        }
        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && scope.companyId() != null) {
                var plants = plantRepository.findByCompanyId(scope.companyId());
                for (var plant : plants) {
                    areaRepository.findByPlantId(plant.getId()).forEach(a -> allowed.add(a.getId()));
                }
            } else if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                areaRepository.findByPlantId(scope.plantId()).forEach(a -> allowed.add(a.getId()));
            } else if (scope.scopeType() == ScopeType.AREA && scope.areaId() != null) {
                allowed.add(scope.areaId());
            }
        }
        return allowed;
    }

    private AppUserDetails extractUserDetails(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails;
        }
        return null;
    }
}
