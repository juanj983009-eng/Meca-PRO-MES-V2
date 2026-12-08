package com.mecapro.mes.quality.application;

import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.quality.application.exception.QualityResourceNotFoundException;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.QualityInspection;
import com.mecapro.mes.quality.infrastructure.NonConformityRepository;
import com.mecapro.mes.quality.infrastructure.QualityInspectionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class QualityAuthorizationService {

    private final PolicyService policyService;
    private final HpRepository hpRepository;
    private final QualityInspectionRepository inspectionRepository;
    private final NonConformityRepository nonConformityRepository;
    private final PlantRepository plantRepository;

    public QualityAuthorizationService(
            PolicyService policyService,
            HpRepository hpRepository,
            QualityInspectionRepository inspectionRepository,
            NonConformityRepository nonConformityRepository,
            PlantRepository plantRepository) {
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.hpRepository = Objects.requireNonNull(hpRepository, "hpRepository must not be null");
        this.inspectionRepository = Objects.requireNonNull(inspectionRepository, "inspectionRepository must not be null");
        this.nonConformityRepository = Objects.requireNonNull(nonConformityRepository, "nonConformityRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
    }

    public UUID getAuthenticatedUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails.getId();
        }
        throw new AccessDeniedException("User is not authenticated");
    }

    public void checkPermission(Authentication auth, String permissionCode) {
        if (!policyService.hasPermission(auth, permissionCode)) {
            throw new AccessDeniedException("Access denied: missing permission " + permissionCode);
        }
    }

    public Plant authorizePlant(Authentication auth, UUID plantId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Plant not found: " + plantId));
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
        return plant;
    }

    public Hp authorizeHp(Authentication auth, UUID hpId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Hp not found: " + hpId));
        if (!policyService.isPlantInScope(auth, hp.getWorkOrder().getPlant().getId())) {
            throw new AccessDeniedException("Access denied: HP is out of user scope");
        }
        return hp;
    }

    public QualityInspection authorizeInspection(Authentication auth, UUID inspectionId, String permissionCode) {
        checkPermission(auth, permissionCode);
        QualityInspection inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Inspection not found: " + inspectionId));
        if (!policyService.isPlantInScope(auth, inspection.getHp().getWorkOrder().getPlant().getId())) {
            throw new AccessDeniedException("Access denied: inspection is out of user scope");
        }
        return inspection;
    }

    public NonConformity authorizeNonConformity(Authentication auth, UUID ncId, String permissionCode) {
        checkPermission(auth, permissionCode);
        NonConformity nc = nonConformityRepository.findById(ncId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Non-conformity not found: " + ncId));
        if (!policyService.isPlantInScope(auth, nc.getHp().getWorkOrder().getPlant().getId())) {
            throw new AccessDeniedException("Access denied: non-conformity is out of user scope");
        }
        return nc;
    }

    public Set<UUID> getAllowedPlantIds(Authentication auth) {
        return policyService.getAllowedPlantIds(auth);
    }
}
