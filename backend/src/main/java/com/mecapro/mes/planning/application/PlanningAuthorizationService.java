package com.mecapro.mes.planning.application;

import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PlanningAuthorizationService {

    private final PolicyService policyService;
    private final PlantRepository plantRepository;
    private final WorkstationRepository workstationRepository;
    private final OperationRepository operationRepository;
    private final OperationScheduleRepository operationScheduleRepository;

    public PlanningAuthorizationService(
            PolicyService policyService,
            PlantRepository plantRepository,
            WorkstationRepository workstationRepository,
            OperationRepository operationRepository,
            OperationScheduleRepository operationScheduleRepository) {
        this.policyService = policyService;
        this.plantRepository = plantRepository;
        this.workstationRepository = workstationRepository;
        this.operationRepository = operationRepository;
        this.operationScheduleRepository = operationScheduleRepository;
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

    public Plant authorizePlantPlanningRead(Authentication auth, UUID plantId) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        checkPermission(auth, "PROGRAMACION_VER");
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
        return plant;
    }

    public Workstation authorizeAdministrativeQueueRead(Authentication auth, UUID workstationId) {
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        checkPermission(auth, "PROGRAMACION_VER");
        Workstation ws = workstationRepository.findById(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));
        UUID plantId = ws.getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: workstation is out of user scope");
        }
        return ws;
    }

    public Workstation authorizeFloorQueueRead(Authentication auth, UUID workstationId) {
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        checkPermission(auth, "PROGRAMACION_VER");
        Workstation ws = workstationRepository.findById(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));
        UUID areaId = ws.getArea().getId();
        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }
        return ws;
    }

    public Operation authorizeOperationHistoryRead(Authentication auth, UUID operationId) {
        Objects.requireNonNull(operationId, "operationId must not be null");
        checkPermission(auth, "PROGRAMACION_VER");
        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));
        UUID plantId = op.getHp().getWorkOrder().getPlant().getId();
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: operation is out of user scope");
        }
        return op;
    }

    public void authorizeScheduleCreation(Authentication auth, UUID operationId, UUID workstationId) {
        Objects.requireNonNull(operationId, "operationId must not be null");
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        checkPermission(auth, "PROGRAMACION_CREAR");

        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));
        Workstation ws = workstationRepository.findById(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));

        UUID opPlantId = op.getHp().getWorkOrder().getPlant().getId();
        if (!policyService.isPlantInScope(auth, opPlantId)) {
            throw new AccessDeniedException("Access denied: operation is out of user scope");
        }

        UUID wsPlantId = ws.getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, wsPlantId)) {
            throw new AccessDeniedException("Access denied: target workstation is out of user scope");
        }
    }

    public void authorizeReschedule(Authentication auth, UUID scheduleId, UUID targetWorkstationId) {
        Objects.requireNonNull(scheduleId, "scheduleId must not be null");
        Objects.requireNonNull(targetWorkstationId, "targetWorkstationId must not be null");
        checkPermission(auth, "PROGRAMACION_REPROGRAMAR");

        OperationSchedule schedule = operationScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + scheduleId));
        Workstation targetWs = workstationRepository.findById(targetWorkstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + targetWorkstationId));

        UUID opPlantId = schedule.getOperation().getHp().getWorkOrder().getPlant().getId();
        if (!policyService.isPlantInScope(auth, opPlantId)) {
            throw new AccessDeniedException("Access denied: operation is out of user scope");
        }

        UUID sourceWsPlantId = schedule.getWorkstation().getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, sourceWsPlantId)) {
            throw new AccessDeniedException("Access denied: source workstation is out of user scope");
        }

        UUID targetWsPlantId = targetWs.getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, targetWsPlantId)) {
            throw new AccessDeniedException("Access denied: target workstation is out of user scope");
        }
    }

    public void authorizeCancel(Authentication auth, UUID scheduleId) {
        Objects.requireNonNull(scheduleId, "scheduleId must not be null");
        checkPermission(auth, "PROGRAMACION_CANCELAR");

        OperationSchedule schedule = operationScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + scheduleId));

        UUID opPlantId = schedule.getOperation().getHp().getWorkOrder().getPlant().getId();
        if (!policyService.isPlantInScope(auth, opPlantId)) {
            throw new AccessDeniedException("Access denied: operation is out of user scope");
        }

        UUID wsPlantId = schedule.getWorkstation().getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, wsPlantId)) {
            throw new AccessDeniedException("Access denied: workstation is out of user scope");
        }
    }

    public void authorizeQueueReorder(Authentication auth, UUID workstationId) {
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        checkPermission(auth, "COLA_PRIORIZAR");

        Workstation ws = workstationRepository.findById(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));

        UUID wsPlantId = ws.getArea().getPlant().getId();
        if (!policyService.isPlantInScope(auth, wsPlantId)) {
            throw new AccessDeniedException("Access denied: workstation is out of user scope");
        }
    }
}
