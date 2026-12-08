package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaRepository;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class SigAuthorizationService {

    private final PolicyService policyService;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final SigEventJpaRepository eventRepository;
    private final SigCorrectiveActionJpaRepository correctiveActionRepository;
    private final SigRiskAssessmentJpaRepository assessmentRepository;
    private final SigPpeDefinitionJpaRepository ppeDefinitionRepository;
    private final SigPpeAssignmentJpaRepository ppeAssignmentRepository;
    private final SigWasteTypeJpaRepository wasteTypeRepository;
    private final SigWasteRecordJpaRepository wasteRecordRepository;
    private final InventoryMovementRepository movementRepository;

    public SigAuthorizationService(
            PolicyService policyService,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            SigEventJpaRepository eventRepository,
            SigCorrectiveActionJpaRepository correctiveActionRepository,
            SigRiskAssessmentJpaRepository assessmentRepository,
            SigPpeDefinitionJpaRepository ppeDefinitionRepository,
            SigPpeAssignmentJpaRepository ppeAssignmentRepository,
            SigWasteTypeJpaRepository wasteTypeRepository,
            SigWasteRecordJpaRepository wasteRecordRepository,
            InventoryMovementRepository movementRepository
    ) {
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.areaRepository = Objects.requireNonNull(areaRepository, "areaRepository must not be null");
        this.eventRepository = Objects.requireNonNull(eventRepository, "eventRepository must not be null");
        this.correctiveActionRepository = Objects.requireNonNull(correctiveActionRepository, "correctiveActionRepository must not be null");
        this.assessmentRepository = Objects.requireNonNull(assessmentRepository, "assessmentRepository must not be null");
        this.ppeDefinitionRepository = Objects.requireNonNull(ppeDefinitionRepository, "ppeDefinitionRepository must not be null");
        this.ppeAssignmentRepository = Objects.requireNonNull(ppeAssignmentRepository, "ppeAssignmentRepository must not be null");
        this.wasteTypeRepository = Objects.requireNonNull(wasteTypeRepository, "wasteTypeRepository must not be null");
        this.wasteRecordRepository = Objects.requireNonNull(wasteRecordRepository, "wasteRecordRepository must not be null");
        this.movementRepository = Objects.requireNonNull(movementRepository, "movementRepository must not be null");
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

    public void authorizeScope(Authentication auth, UUID companyId, UUID plantId, UUID areaId, String permissionCode) {
        checkPermission(auth, permissionCode);
        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            throw new AccessDeniedException("User is not authenticated");
        }

        List<UserScopeDto> scopes = userDetails.getScopes();
        boolean scopeGranted = false;
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY) {
                if (Objects.equals(scope.companyId(), companyId)) {
                    scopeGranted = true;
                    break;
                }
            } else if (scope.scopeType() == ScopeType.PLANT) {
                if (plantId != null && Objects.equals(scope.plantId(), plantId)) {
                    scopeGranted = true;
                    break;
                }
            } else if (scope.scopeType() == ScopeType.AREA) {
                // Strict policy: AREA scope cannot access resource with NULL areaId
                if (areaId != null && Objects.equals(scope.areaId(), areaId)) {
                    scopeGranted = true;
                    break;
                }
            }
        }

        if (!scopeGranted) {
            throw new AccessDeniedException("Access denied: resource is out of user scope");
        }
    }

    public void authorizeCompanyCatalogRead(Authentication auth, UUID companyId, String permissionCode) {
        checkPermission(auth, permissionCode);
        if (!policyService.isCompanyInScope(auth, companyId)) {
            throw new AccessDeniedException("Access denied: catalog company is out of user scope");
        }
    }

    public void authorizeCompanyCatalogMutation(Authentication auth, UUID companyId, String permissionCode) {
        checkPermission(auth, permissionCode);
        if (!policyService.isStrictCompanyScope(auth, companyId)) {
            throw new AccessDeniedException("Access denied: company-level catalog mutations require strict COMPANY scope");
        }
    }

    public SigEventJpaEntity authorizeEvent(Authentication auth, UUID eventId, String permissionCode) {
        SigEventJpaEntity entity = eventRepository.findById(eventId)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + eventId));
        authorizeScope(auth, entity.getCompanyId(), entity.getPlantId(), entity.getAreaId(), permissionCode);
        return entity;
    }

    public SigCorrectiveActionJpaEntity authorizeAction(Authentication auth, UUID actionId, String permissionCode) {
        SigCorrectiveActionJpaEntity entity = correctiveActionRepository.findById(actionId)
                .orElseThrow(() -> new SigResourceNotFoundException("Action not found: " + actionId));
        SigEventJpaEntity event = eventRepository.findById(entity.getEventId())
                .orElseThrow(() -> new SigResourceNotFoundException("Associated event not found: " + entity.getEventId()));
        authorizeScope(auth, event.getCompanyId(), event.getPlantId(), event.getAreaId(), permissionCode);
        return entity;
    }

    public SigRiskAssessmentJpaEntity authorizeRiskAssessment(Authentication auth, UUID assessmentId, String permissionCode) {
        SigRiskAssessmentJpaEntity entity = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + assessmentId));
        authorizeScope(auth, entity.getCompanyId(), entity.getPlantId(), entity.getAreaId(), permissionCode);
        return entity;
    }

    public SigPpeDefinitionJpaEntity authorizePpeDefinition(Authentication auth, UUID definitionId, String permissionCode, boolean isMutation) {
        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(definitionId)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + definitionId));
        if (isMutation) {
            authorizeCompanyCatalogMutation(auth, entity.getCompanyId(), permissionCode);
        } else {
            authorizeCompanyCatalogRead(auth, entity.getCompanyId(), permissionCode);
        }
        return entity;
    }

    public SigPpeAssignmentJpaEntity authorizePpeAssignment(Authentication auth, UUID assignmentId, String permissionCode) {
        checkPermission(auth, permissionCode);
        SigPpeAssignmentJpaEntity entity = ppeAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE assignment not found: " + assignmentId));

        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            throw new AccessDeniedException("User is not authenticated");
        }

        boolean allowed = false;
        UUID movementPlantId = movementRepository.findById(entity.getWarehouseMovementId())
                .map(InventoryMovement::getPlantId)
                .orElse(null);

        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && Objects.equals(scope.companyId(), entity.getCompanyId())) {
                allowed = true;
                break;
            } else if (scope.scopeType() == ScopeType.PLANT) {
                if (movementPlantId != null && Objects.equals(scope.plantId(), movementPlantId)) {
                    allowed = true;
                    break;
                }
            }
        }

        if (!allowed) {
            throw new AccessDeniedException("Access denied: PPE assignment is out of user scope");
        }
        return entity;
    }

    public SigWasteTypeJpaEntity authorizeWasteType(Authentication auth, UUID wasteTypeId, String permissionCode, boolean isMutation) {
        SigWasteTypeJpaEntity entity = wasteTypeRepository.findById(wasteTypeId)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste type not found: " + wasteTypeId));
        if (isMutation) {
            authorizeCompanyCatalogMutation(auth, entity.getCompanyId(), permissionCode);
        } else {
            authorizeCompanyCatalogRead(auth, entity.getCompanyId(), permissionCode);
        }
        return entity;
    }

    public SigWasteRecordJpaEntity authorizeWasteRecord(Authentication auth, UUID recordId, String permissionCode) {
        SigWasteRecordJpaEntity entity = wasteRecordRepository.findById(recordId)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste record not found: " + recordId));
        authorizeScope(auth, entity.getCompanyId(), entity.getPlantId(), entity.getAreaId(), permissionCode);
        return entity;
    }

    public Set<UUID> getAllowedPlantIds(Authentication auth) {
        return policyService.getAllowedPlantIds(auth);
    }

    public Set<UUID> getAllowedAreaIds(Authentication auth) {
        return policyService.getAllowedAreaIds(auth);
    }
}
