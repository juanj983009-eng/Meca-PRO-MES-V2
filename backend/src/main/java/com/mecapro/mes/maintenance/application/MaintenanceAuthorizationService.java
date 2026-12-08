package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.maintenance.application.exception.MaintenanceResourceNotFoundException;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaEntity;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenanceInterventionJpaEntity;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenanceInterventionJpaRepository;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class MaintenanceAuthorizationService {

    private final PolicyService policyService;
    private final UserRepository userRepository;
    private final FailureReportJpaRepository failureReportRepository;
    private final MaintenanceInterventionJpaRepository interventionRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;

    public MaintenanceAuthorizationService(
            PolicyService policyService,
            UserRepository userRepository,
            FailureReportJpaRepository failureReportRepository,
            MaintenanceInterventionJpaRepository interventionRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository
    ) {
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.failureReportRepository = Objects.requireNonNull(failureReportRepository, "failureReportRepository must not be null");
        this.interventionRepository = Objects.requireNonNull(interventionRepository, "interventionRepository must not be null");
        this.machineRepository = Objects.requireNonNull(machineRepository, "machineRepository must not be null");
        this.machineAssignmentRepository = Objects.requireNonNull(machineAssignmentRepository, "machineAssignmentRepository must not be null");
    }

    public UUID getAuthenticatedUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails.getId();
        }
        throw new AccessDeniedException("User is not authenticated");
    }

    public UUID getAuthenticatedWorkerId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userRepository.findById(userDetails.getId())
                    .map(user -> user.getWorker() != null ? user.getWorker().getId() : null)
                    .orElse(null);
        }
        return null;
    }

    public UUID resolveCompanyId(Authentication auth, UUID requestedCompanyId) {
        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            throw new AccessDeniedException("User is not authenticated");
        }
        if (requestedCompanyId != null) {
            if (!policyService.isCompanyInScope(auth, requestedCompanyId)) {
                throw new AccessDeniedException("Access denied: requested company is out of user scope");
            }
            return requestedCompanyId;
        }
        if (userDetails.getScopes().isEmpty()) {
            throw new AccessDeniedException("User has no company scope configured");
        }
        return userDetails.getScopes().stream()
                .map(UserScopeDto::companyId)
                .filter(Objects::nonNull)
                .findFirst()
                .or(() -> userRepository.findById(userDetails.getId())
                        .map(user -> user.getCompany() != null ? user.getCompany().getId() : null))
                .orElseThrow(() -> new AccessDeniedException("User has no company scope configured"));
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
        if (!isWithinUserScopes(userDetails.getScopes(), companyId, plantId, areaId)) {
            throw new AccessDeniedException("Access denied: resource is out of user scope");
        }
    }

    public boolean isReportInScope(Authentication auth, FailureReport report) {
        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            return false;
        }
        return isWithinUserScopes(userDetails.getScopes(), report.getCompanyId(), report.getPlantId(), report.getAreaId());
    }

    public void authorizeMachineForReport(Authentication auth, UUID machineId, UUID explicitPlantId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Machine machine = machineRepository.findById(machineId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + machineId));

        UUID companyId = machine.getCompany().getId();
        Optional<MachineAssignment> activeAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machineId);
        if (activeAssignment.isPresent()) {
            MachineAssignment assignment = activeAssignment.get();
            authorizeScope(
                    auth,
                    companyId,
                    assignment.getWorkstation().getArea().getPlant().getId(),
                    assignment.getWorkstation().getArea().getId(),
                    permissionCode
            );
        } else {
            authorizeScope(auth, companyId, explicitPlantId, null, permissionCode);
        }
    }

    public void authorizeMachineRead(Authentication auth, UUID machineId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Machine machine = machineRepository.findById(machineId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + machineId));
        if (!policyService.isCompanyInScope(auth, machine.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: machine company is out of user scope");
        }
        Optional<MachineAssignment> activeAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machineId);
        if (activeAssignment.isPresent()) {
            MachineAssignment assignment = activeAssignment.get();
            authorizeScope(
                    auth,
                    machine.getCompany().getId(),
                    assignment.getWorkstation().getArea().getPlant().getId(),
                    assignment.getWorkstation().getArea().getId(),
                    permissionCode
            );
        }
    }

    public FailureReportJpaEntity authorizeFailureReport(Authentication auth, UUID failureReportId, String permissionCode) {
        checkPermission(auth, permissionCode);
        FailureReportJpaEntity entity = failureReportRepository.findById(failureReportId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("FailureReport not found: " + failureReportId));
        authorizeScope(auth, entity.getCompanyId(), entity.getPlantId(), entity.getAreaId(), permissionCode);
        return entity;
    }

    public MaintenanceInterventionJpaEntity authorizeIntervention(Authentication auth, UUID interventionId, String permissionCode) {
        checkPermission(auth, permissionCode);
        MaintenanceInterventionJpaEntity intervention = interventionRepository.findById(interventionId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("MaintenanceIntervention not found: " + interventionId));
        FailureReportJpaEntity report = failureReportRepository.findById(intervention.getFailureReportId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("FailureReport not found: " + intervention.getFailureReportId()));
        authorizeScope(auth, report.getCompanyId(), report.getPlantId(), report.getAreaId(), permissionCode);
        return intervention;
    }

    public Set<UUID> getAllowedPlantIds(Authentication auth) {
        return policyService.getAllowedPlantIds(auth);
    }

    public Set<UUID> getAllowedAreaIds(Authentication auth) {
        return policyService.getAllowedAreaIds(auth);
    }

    private static boolean isWithinUserScopes(List<UserScopeDto> scopes, UUID companyId, UUID plantId, UUID areaId) {
        for (UserScopeDto scope : scopes) {
            if (scope.scopeType() == ScopeType.COMPANY) {
                if (Objects.equals(scope.companyId(), companyId)) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.PLANT) {
                if (plantId != null && Objects.equals(scope.plantId(), plantId)) {
                    return true;
                }
            } else if (scope.scopeType() == ScopeType.AREA) {
                if (areaId != null && Objects.equals(scope.areaId(), areaId)) {
                    return true;
                }
            }
        }
        return false;
    }
}
