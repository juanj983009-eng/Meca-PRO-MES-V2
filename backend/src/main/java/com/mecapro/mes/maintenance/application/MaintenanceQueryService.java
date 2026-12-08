package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.maintenance.api.dto.MaintenanceTechnicianDto;
import com.mecapro.mes.maintenance.application.exception.MaintenanceResourceNotFoundException;
import com.mecapro.mes.maintenance.application.exception.MaintenanceValidationException;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaEntity;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MachineReleaseJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenanceInterventionJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenancePersistenceMapper;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MaintenanceQueryService {

    private static final String PERM_INTERVENE = "MANTENIMIENTO_INTERVENIR";

    private final FailureReportJpaRepository failureReportRepository;
    private final MaintenanceInterventionJpaRepository interventionRepository;
    private final MachineReleaseJpaRepository releaseRepository;
    private final MaintenancePersistenceMapper mapper;
    private final WorkerRepository workerRepository;
    private final UserRepository userRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final PolicyService policyService;

    public MaintenanceQueryService(
            FailureReportJpaRepository failureReportRepository,
            MaintenanceInterventionJpaRepository interventionRepository,
            MachineReleaseJpaRepository releaseRepository,
            MaintenancePersistenceMapper mapper,
            WorkerRepository workerRepository,
            UserRepository userRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            PolicyService policyService
    ) {
        this.failureReportRepository = failureReportRepository;
        this.interventionRepository = interventionRepository;
        this.releaseRepository = releaseRepository;
        this.mapper = mapper;
        this.workerRepository = workerRepository;
        this.userRepository = userRepository;
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
        this.policyService = policyService;
    }

    public FailureReportDetailView getFailureReportDetail(UUID failureReportId) {
        Objects.requireNonNull(failureReportId, "failureReportId must not be null");
        FailureReportJpaEntity entity = failureReportRepository.findById(failureReportId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("FailureReport not found: " + failureReportId));
        return toDetailView(mapper.toDomain(entity));
    }

    public List<FailureReport> listFailureReports(
            UUID companyId,
            FailureReportStatus status,
            UUID plantId,
            UUID areaId,
            UUID machineId,
            FailureSeverity severity
    ) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        List<FailureReportJpaEntity> raw;
        if (plantId != null && areaId != null) {
            raw = failureReportRepository.findByCompanyIdAndPlantIdAndAreaIdOrderByReportedAtDesc(companyId, plantId, areaId);
        } else if (plantId != null) {
            raw = failureReportRepository.findByCompanyIdAndPlantIdOrderByReportedAtDesc(companyId, plantId);
        } else {
            raw = failureReportRepository.findByCompanyIdOrderByReportedAtDesc(companyId);
        }

        return raw.stream()
                .map(mapper::toDomain)
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> areaId == null || Objects.equals(r.getAreaId(), areaId))
                .filter(r -> machineId == null || Objects.equals(r.getMachineId(), machineId))
                .filter(r -> severity == null || r.getSeverity() == severity)
                .toList();
    }

    public MachineMaintenanceHistoryView getMachineHistory(UUID machineId) {
        Objects.requireNonNull(machineId, "machineId must not be null");
        List<FailureReportDetailView> reports = failureReportRepository.findByMachineIdOrderByReportedAtDesc(machineId)
                .stream()
                .map(mapper::toDomain)
                .map(this::toDetailView)
                .toList();
        return new MachineMaintenanceHistoryView(machineId, reports);
    }

    private FailureReportDetailView toDetailView(FailureReport report) {
        List<MaintenanceIntervention> interventions = interventionRepository
                .findByFailureReportIdOrderByStartedAtAsc(report.getId())
                .stream()
                .map(mapper::toDomain)
                .toList();
        MachineRelease release = releaseRepository.findByFailureReportId(report.getId())
                .map(mapper::toDomain)
                .orElse(null);
        return new FailureReportDetailView(report, interventions, release);
    }

    public Map<UUID, String> resolveWorkerDisplays(Collection<UUID> workerIds) {
        if (workerIds == null || workerIds.isEmpty()) {
            return Map.of();
        }
        Set<UUID> ids = new HashSet<>();
        for (UUID id : workerIds) {
            if (id != null) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> result = new HashMap<>();
        for (Worker w : workerRepository.findAllById(ids)) {
            result.put(w.getId(), w.getEmployeeCode() + " — " + w.getFirstName() + " " + w.getLastName());
        }
        return result;
    }

    public Map<UUID, String> resolveWorkerDisplaysForReport(FailureReport report) {
        return resolveWorkerDisplays(List.of(
                report.getReportedByWorkerId() != null ? report.getReportedByWorkerId() : new UUID(0L, 0L),
                report.getAssignedToWorkerId() != null ? report.getAssignedToWorkerId() : new UUID(0L, 0L)
        ).stream().filter(id -> !(id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() == 0L)).toList());
    }

    public Map<UUID, String> resolveWorkerDisplaysForReports(List<FailureReport> reports) {
        Set<UUID> ids = new HashSet<>();
        for (FailureReport r : reports) {
            if (r.getReportedByWorkerId() != null) ids.add(r.getReportedByWorkerId());
            if (r.getAssignedToWorkerId() != null) ids.add(r.getAssignedToWorkerId());
        }
        return resolveWorkerDisplays(ids);
    }

    public Map<UUID, String> resolveWorkerDisplaysForDetail(FailureReportDetailView detail) {
        return resolveWorkerDisplaysForDetails(List.of(detail));
    }

    public Map<UUID, String> resolveWorkerDisplaysForDetails(List<FailureReportDetailView> details) {
        Set<UUID> ids = new HashSet<>();
        for (FailureReportDetailView d : details) {
            if (d.report().getReportedByWorkerId() != null) ids.add(d.report().getReportedByWorkerId());
            if (d.report().getAssignedToWorkerId() != null) ids.add(d.report().getAssignedToWorkerId());
            for (MaintenanceIntervention iv : d.interventions()) {
                if (iv.getTechnicianWorkerId() != null) ids.add(iv.getTechnicianWorkerId());
            }
        }
        return resolveWorkerDisplays(ids);
    }

    public List<MaintenanceTechnicianDto> listEligibleTechnicians(
            Authentication auth,
            UUID companyId,
            UUID plantId,
            UUID areaId
    ) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        UUID effectivePlantId = plantId;
        if (areaId != null) {
            Area area = areaRepository.findById(areaId)
                    .orElseThrow(() -> new MaintenanceResourceNotFoundException("Area not found: " + areaId));
            UUID areaPlantId = area.getPlant().getId();
            UUID areaCompanyId = area.getPlant().getCompany().getId();
            if (!Objects.equals(areaCompanyId, companyId)) {
                throw new MaintenanceValidationException("Area does not belong to requested company");
            }
            if (effectivePlantId != null && !Objects.equals(effectivePlantId, areaPlantId)) {
                throw new MaintenanceValidationException("Area does not belong to requested plant");
            }
            effectivePlantId = areaPlantId;
        } else if (effectivePlantId != null) {
            final UUID resolvedPlantId = effectivePlantId;
            Plant plant = plantRepository.findById(resolvedPlantId)
                    .orElseThrow(() -> new MaintenanceResourceNotFoundException("Plant not found: " + resolvedPlantId));
            if (!Objects.equals(plant.getCompany().getId(), companyId)) {
                throw new MaintenanceValidationException("Plant does not belong to requested company");
            }
        }

        Set<UUID> actorAllowedPlants = policyService.getAllowedPlantIds(auth);
        Set<UUID> actorAllowedAreas = policyService.getAllowedAreaIds(auth);
        boolean actorHasCompanyScope = policyService.isStrictCompanyScope(auth, companyId);

        Map<UUID, MaintenanceTechnicianDto> byWorkerId = new LinkedHashMap<>();
        List<User> candidates = userRepository.findByCompanyIdAndStatusAndWorkerIsNotNull(companyId, UserStatus.ACTIVE);
        for (User user : candidates) {
            Worker worker = user.getWorker();
            if (worker == null || !worker.isActive() || !Objects.equals(worker.getCompany().getId(), companyId)) {
                continue;
            }
            if (!hasPermission(user, PERM_INTERVENE)) {
                continue;
            }
            if (!isCandidateScopeCompatible(user, companyId, effectivePlantId, areaId,
                    actorHasCompanyScope, actorAllowedPlants, actorAllowedAreas)) {
                continue;
            }
            byWorkerId.putIfAbsent(worker.getId(), new MaintenanceTechnicianDto(
                    worker.getId(),
                    worker.getEmployeeCode(),
                    worker.getFirstName(),
                    worker.getLastName(),
                    worker.isActive()
            ));
        }

        return byWorkerId.values().stream()
                .sorted(Comparator.comparing(MaintenanceTechnicianDto::employeeCode))
                .toList();
    }

    private boolean hasPermission(User user, String permissionCode) {
        return user.getRoles().stream()
                .flatMap(r -> r.getPermissions().stream())
                .anyMatch(p -> permissionCode.equals(p.getCode()));
    }

    private boolean isCandidateScopeCompatible(
            User user,
            UUID companyId,
            UUID plantId,
            UUID areaId,
            boolean actorHasCompanyScope,
            Set<UUID> actorAllowedPlants,
            Set<UUID> actorAllowedAreas
    ) {
        if (user.getScopes() == null || user.getScopes().isEmpty()) {
            return false;
        }
        for (UserScope scope : user.getScopes()) {
            if (scope.getScopeType() == ScopeType.COMPANY && scope.getCompany() != null
                    && Objects.equals(scope.getCompany().getId(), companyId)) {
                return true;
            }
            if (areaId != null) {
                if (scope.getScopeType() == ScopeType.PLANT && scope.getPlant() != null
                        && Objects.equals(scope.getPlant().getId(), plantId)) {
                    return true;
                }
                if (scope.getScopeType() == ScopeType.AREA && scope.getArea() != null
                        && Objects.equals(scope.getArea().getId(), areaId)) {
                    return true;
                }
            } else if (plantId != null) {
                if (scope.getScopeType() == ScopeType.PLANT && scope.getPlant() != null
                        && Objects.equals(scope.getPlant().getId(), plantId)) {
                    return true;
                }
            } else {
                if (actorHasCompanyScope) {
                    return true;
                }
                if (scope.getScopeType() == ScopeType.PLANT && scope.getPlant() != null
                        && actorAllowedPlants.contains(scope.getPlant().getId())) {
                    return true;
                }
                if (scope.getScopeType() == ScopeType.AREA && scope.getArea() != null
                        && actorAllowedAreas.contains(scope.getArea().getId())) {
                    return true;
                }
            }
        }
        return false;
    }
}
