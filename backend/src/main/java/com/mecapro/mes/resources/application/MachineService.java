package com.mecapro.mes.resources.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.resources.api.dto.CreateMachineRequest;
import com.mecapro.mes.resources.api.dto.MachineAssignmentHistoryDto;
import com.mecapro.mes.resources.api.dto.MachineDetailDto;
import com.mecapro.mes.resources.api.dto.MachineLocationDto;
import com.mecapro.mes.resources.api.dto.MachineWithHistoryDto;
import com.mecapro.mes.resources.api.dto.ScheduledOperationImpactDto;
import com.mecapro.mes.resources.api.dto.TransferImpactResponse;
import com.mecapro.mes.resources.api.dto.TransferMachineRequest;
import com.mecapro.mes.resources.api.dto.WorkstationSummaryDto;
import com.mecapro.mes.resources.domain.ConcurrentResourceMutationException;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.MachineAssignmentDomainService;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import com.mecapro.mes.resources.domain.ResourceInActiveExecutionException;
import com.mecapro.mes.resources.domain.TransferImpactChangedException;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class MachineService {

    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final WorkstationRepository workstationRepository;
    private final CompanyRepository companyRepository;
    private final MachineAssignmentDomainService machineAssignmentDomainService;
    private final PolicyService policyService;
    private final ActiveExecutionResourceGuard activeExecutionResourceGuard;
    private final AuditService auditService;
    private final IdentityAuthorizationService identityAuthorizationService;
    private final OperationScheduleRepository operationScheduleRepository;
    private final DeviceAssignmentRepository deviceAssignmentRepository;
    private final FailureReportJpaRepository failureReportRepository;

    public MachineService(
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            WorkstationRepository workstationRepository,
            CompanyRepository companyRepository,
            MachineAssignmentDomainService machineAssignmentDomainService,
            PolicyService policyService,
            ActiveExecutionResourceGuard activeExecutionResourceGuard,
            AuditService auditService,
            IdentityAuthorizationService identityAuthorizationService,
            OperationScheduleRepository operationScheduleRepository,
            DeviceAssignmentRepository deviceAssignmentRepository,
            FailureReportJpaRepository failureReportRepository) {
        this.machineRepository = machineRepository;
        this.machineAssignmentRepository = machineAssignmentRepository;
        this.workstationRepository = workstationRepository;
        this.companyRepository = companyRepository;
        this.machineAssignmentDomainService = machineAssignmentDomainService;
        this.policyService = policyService;
        this.activeExecutionResourceGuard = activeExecutionResourceGuard;
        this.auditService = auditService;
        this.identityAuthorizationService = identityAuthorizationService;
        this.operationScheduleRepository = operationScheduleRepository;
        this.deviceAssignmentRepository = deviceAssignmentRepository;
        this.failureReportRepository = failureReportRepository;
    }

    @Transactional(readOnly = true)
    public List<MachineDetailDto> listMachines(Authentication auth) {
        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);
        List<Machine> allMachines = machineRepository.findAll();
        List<MachineDetailDto> result = new ArrayList<>();

        for (Machine machine : allMachines) {
            Optional<MachineAssignment> optAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machine.getId());

            if (optAssignment.isPresent()) {
                MachineAssignment assignment = optAssignment.get();
                UUID areaId = assignment.getWorkstation().getArea().getId();
                if (allowedAreaIds.contains(areaId)) {
                    result.add(toDetailDto(machine, assignment));
                }
            } else {
                // Unassigned machines belong to a company and are visible only to COMPANY/PLANT actors of that company
                if (policyService.isCompanyInScope(auth, machine.getCompany().getId())) {
                    result.add(toDetailDto(machine, null));
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public MachineWithHistoryDto getMachineById(Authentication auth, UUID machineId) {
        Machine machine = machineRepository.findById(machineId)
            .orElseThrow(() -> new NoSuchElementException("Machine not found: " + machineId));

        Optional<MachineAssignment> optAssignment = machineAssignmentRepository
            .findByMachineIdAndValidToIsNull(machine.getId());

        if (optAssignment.isPresent()) {
            UUID areaId = optAssignment.get().getWorkstation().getArea().getId();
            if (!policyService.isAreaInScope(auth, areaId)) {
                throw new AccessDeniedException("Access denied: machine " + machineId + " is out of user scope");
            }
        } else if (!policyService.isCompanyInScope(auth, machine.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: machine " + machineId + " is out of user scope");
        }

        List<MachineAssignmentHistoryDto> history = machineAssignmentRepository
            .findByMachineIdOrderByValidFromDesc(machineId).stream()
            .filter(a -> a.getWorkstation() != null
                && policyService.isAreaInScope(auth, a.getWorkstation().getArea().getId()))
            .map(a -> new MachineAssignmentHistoryDto(
                a.getId(),
                a.getWorkstation().getId(),
                a.getWorkstation().getCode(),
                a.getWorkstation().getName(),
                a.getValidFrom(),
                a.getValidTo(),
                a.getReason(),
                a.getAssignedBy()
            ))
            .toList();

        return new MachineWithHistoryDto(toDetailDto(machine, optAssignment.orElse(null)), history);
    }

    public MachineDetailDto createMachine(Authentication auth, CreateMachineRequest request) {
        if (!policyService.isStrictCompanyScope(auth, request.companyId())) {
            throw new AccessDeniedException("Access denied: company " + request.companyId() + " is out of user scope");
        }
        Company company = companyRepository.findById(request.companyId())
            .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        if (machineRepository.findByCompanyIdAndCode(company.getId(), request.code()).isPresent()) {
            throw new ResourceDomainException("Machine code already exists in company: " + request.code());
        }

        Instant now = Instant.now();
        Machine machine = new Machine(
            UUID.randomUUID(),
            company,
            request.code(),
            request.name(),
            request.machineType(),
            request.manufacturer(),
            request.model(),
            request.serialNumber(),
            OperationalStatus.OPERATIVA,
            true,
            now,
            now
        );
        Machine saved = machineRepository.save(machine);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            company.getId(),
            null,
            actor.getId(),
            actor.getUsername(),
            AuditAction.MACHINE_CREATED,
            "MACHINE",
            saved.getId(),
            AuditMetadata.forResourceCode(saved.getCode())
        );
        return toDetailDto(saved, null);
    }

    @Transactional(readOnly = true)
    public TransferImpactResponse getTransferImpact(Authentication auth, UUID machineId, UUID targetWorkstationId) {
        Machine machine = machineRepository.findById(machineId)
            .orElseThrow(() -> new NoSuchElementException("Machine not found: " + machineId));

        Workstation targetWorkstation = workstationRepository.findById(targetWorkstationId)
            .orElseThrow(() -> new NoSuchElementException("Target workstation not found: " + targetWorkstationId));

        Optional<MachineAssignment> optAssignment = machineAssignmentRepository
            .findByMachineIdAndValidToIsNull(machineId);

        if (optAssignment.isPresent()) {
            UUID sourceAreaId = optAssignment.get().getWorkstation().getArea().getId();
            if (!policyService.isAreaInScope(auth, sourceAreaId)) {
                throw new AccessDeniedException("Access denied: origin workstation is out of user scope");
            }
        } else if (!policyService.isStrictCompanyScope(auth, machine.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: machine is out of user scope");
        }

        if (!policyService.isAreaInScope(auth, targetWorkstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: target workstation is out of user scope");
        }

        Workstation sourceWorkstation = optAssignment.map(MachineAssignment::getWorkstation).orElse(null);
        boolean expectUnassigned = optAssignment.isEmpty();
        UUID expectedAssignmentId = optAssignment.map(MachineAssignment::getId).orElse(null);

        Optional<DeviceAssignment> optSourceDevice = sourceWorkstation != null
            ? deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(sourceWorkstation.getId())
            : Optional.empty();
        UUID sourceDeviceId = optSourceDevice.map(da -> da.getDevice().getId()).orElse(null);

        List<OperationSchedule> originRaw = sourceWorkstation != null
            ? operationScheduleRepository.findScheduledImpactByWorkstationId(sourceWorkstation.getId())
            : List.of();
        List<OperationSchedule> targetRaw = operationScheduleRepository
            .findScheduledImpactByWorkstationId(targetWorkstation.getId());

        String digest = TransferImpactDigestCalculator.calculate(
            machine.getId(),
            sourceWorkstation != null ? sourceWorkstation.getId() : null,
            targetWorkstation.getId(),
            sourceDeviceId,
            toDigestKeys(originRaw),
            toDigestKeys(targetRaw)
        );

        WorkstationSummaryDto sourceSummary = sourceWorkstation != null
            ? new WorkstationSummaryDto(sourceWorkstation.getId(), sourceWorkstation.getCode(), sourceWorkstation.getName())
            : null;
        WorkstationSummaryDto targetSummary = new WorkstationSummaryDto(
            targetWorkstation.getId(), targetWorkstation.getCode(), targetWorkstation.getName()
        );
        TransferImpactResponse.DeviceImpactDto deviceOnSource = optSourceDevice
            .map(da -> new TransferImpactResponse.DeviceImpactDto(
                da.getDevice().getId(),
                da.getDevice().getCode(),
                da.getDevice().getName(),
                "El dispositivo permanece en la estación origen y no se traslada"
            ))
            .orElse(null);

        return new TransferImpactResponse(
            machine.getId(),
            machine.getCode(),
            machine.getOperationalStatus(),
            expectUnassigned,
            expectedAssignmentId,
            sourceSummary,
            targetSummary,
            deviceOnSource,
            originRaw.stream().map(this::toScheduleImpactDto).toList(),
            targetRaw.stream().map(this::toScheduleImpactDto).toList(),
            digest
        );
    }

    public MachineDetailDto transferMachine(Authentication auth, UUID machineId, TransferMachineRequest request) {
        if (!request.isAssignmentPreconditionConsistent()) {
            throw new IllegalArgumentException(
                "expectedAssignmentId must be null when expectUnassigned is true and non-null when expectUnassigned is false"
            );
        }

        UUID targetWsId = request.targetWorkstationId();

        // 1. Resolver estación origen previa al lock
        Optional<MachineAssignment> optCurrentAssignment = machineAssignmentRepository
            .findByMachineIdAndValidToIsNull(machineId);

        UUID sourceWsId = optCurrentAssignment.map(a -> a.getWorkstation().getId()).orElse(null);

        // 2. Lock de workstations en orden determinista de UUID
        if (sourceWsId != null) {
            if (sourceWsId.equals(targetWsId)) {
                workstationRepository.findByIdForUpdate(sourceWsId);
            } else {
                UUID first = sourceWsId.compareTo(targetWsId) < 0 ? sourceWsId : targetWsId;
                UUID second = sourceWsId.compareTo(targetWsId) < 0 ? targetWsId : sourceWsId;
                workstationRepository.findByIdForUpdate(first);
                workstationRepository.findByIdForUpdate(second);
            }
        } else {
            workstationRepository.findByIdForUpdate(targetWsId);
        }

        // 3. Lock Machine pesimista (orden estricto Workstation -> Machine; nunca lock de FailureReport/Operation después)
        Machine machine = machineRepository.findByIdForUpdate(machineId)
            .orElseThrow(() -> new NoSuchElementException("Machine not found: " + machineId));

        // 4. Releer asignación activa post-lock y revalidar scopes en origen y destino antes de exponer conflicto
        optCurrentAssignment = machineAssignmentRepository
            .findByMachineIdAndValidToIsNull(machine.getId());

        Workstation sourceWorkstation = optCurrentAssignment.map(MachineAssignment::getWorkstation).orElse(null);
        if (sourceWorkstation != null) {
            if (!policyService.isAreaInScope(auth, sourceWorkstation.getArea().getId())) {
                throw new AccessDeniedException("Access denied: origin machine location is out of user scope");
            }
        } else if (!policyService.isStrictCompanyScope(auth, machine.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: machine is out of user scope");
        }

        Workstation targetWorkstation = workstationRepository.findById(targetWsId)
            .orElseThrow(() -> new NoSuchElementException("Target workstation not found: " + targetWsId));

        if (!policyService.isAreaInScope(auth, targetWorkstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: target workstation is out of user scope");
        }

        // 5. Validar precondición de concurrencia (detecta A -> B -> A) sin exponer IDs
        UUID currentSourceWsId = optCurrentAssignment.map(a -> a.getWorkstation().getId()).orElse(null);
        if (!java.util.Objects.equals(sourceWsId, currentSourceWsId)) {
            throw new ConcurrentResourceMutationException(
                "Machine assignment changed concurrently; please refresh and retry"
            );
        }

        if (Boolean.TRUE.equals(request.expectUnassigned())) {
            if (optCurrentAssignment.isPresent()) {
                throw new ConcurrentResourceMutationException(
                    "Machine assignment changed concurrently; please refresh and retry"
                );
            }
        } else if (optCurrentAssignment.isEmpty()
                || !java.util.Objects.equals(request.expectedAssignmentId(), optCurrentAssignment.get().getId())) {
            throw new ConcurrentResourceMutationException(
                "Machine assignment changed concurrently; please refresh and retry"
            );
        }

        // 6. Revalidar ejecución activa, estado de máquina, mantenimiento y destino
        if (activeExecutionResourceGuard.isMachineInActiveExecution(machineId)
                || machine.getOperationalStatus() == OperationalStatus.EN_PRODUCCION) {
            throw new ResourceInActiveExecutionException(
                "Machine " + machine.getCode() + " is currently in active execution and cannot be transferred"
            );
        }

        if (!machine.isActive()
                || machine.getOperationalStatus() == OperationalStatus.MANTENIMIENTO
                || machine.getOperationalStatus() == OperationalStatus.FUERA_DE_SERVICIO) {
            throw new ResourceDomainException(
                "Machine " + machine.getCode() + " cannot be transferred in status " + machine.getOperationalStatus()
            );
        }

        if (failureReportRepository.findActiveBlockingByMachineId(machineId).isPresent()) {
            throw new ResourceDomainException(
                "Machine " + machine.getCode() + " has an active blocking failure report and cannot be transferred"
            );
        }

        if (targetWorkstation.getStatus() != WorkstationStatus.ACTIVA) {
            throw new ResourceDomainException(
                "Target workstation " + targetWorkstation.getCode() + " is not active"
            );
        }

        if (!java.util.Objects.equals(targetWorkstation.getArea().getPlant().getCompany().getId(), machine.getCompany().getId())) {
            throw new ResourceDomainException("Target workstation belongs to a different company");
        }

        // 7. Recalcular impactDigest bajo locks de ambas workstations
        UUID sourceDeviceId = sourceWorkstation != null
            ? deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(sourceWorkstation.getId())
                .map(da -> da.getDevice().getId())
                .orElse(null)
            : null;
        List<OperationSchedule> originRaw = sourceWorkstation != null
            ? operationScheduleRepository.findScheduledImpactByWorkstationId(sourceWorkstation.getId())
            : List.of();
        List<OperationSchedule> targetRaw = operationScheduleRepository
            .findScheduledImpactByWorkstationId(targetWorkstation.getId());

        String currentDigest = TransferImpactDigestCalculator.calculate(
            machine.getId(),
            sourceWorkstation != null ? sourceWorkstation.getId() : null,
            targetWorkstation.getId(),
            sourceDeviceId,
            toDigestKeys(originRaw),
            toDigestKeys(targetRaw)
        );
        if (!java.util.Objects.equals(currentDigest, request.expectedImpactDigest())) {
            throw new TransferImpactChangedException(
                "Transfer impact changed in scheduled operations or source device; refresh preview and confirm again"
            );
        }

        // 8. Ejecutar traslado histórico (sin mover DeviceAssignment ni OperationSchedule)
        String assignedBy = auth != null ? auth.getName() : "system";
        MachineAssignment newAssignment = machineAssignmentDomainService.transferMachine(
            machine,
            targetWorkstation,
            request.reason(),
            assignedBy,
            Instant.now()
        );

        // 9. Auditoría transaccional sin copiar reason
        UUID actorId = (auth != null && auth.getPrincipal() instanceof AppUserDetails details) ? details.getId() : null;
        String actorUsername = (auth != null && auth.getPrincipal() instanceof AppUserDetails details)
            ? details.getUsername()
            : assignedBy;
        auditService.record(
            machine.getCompany().getId(),
            targetWorkstation.getArea().getPlant().getId(),
            actorId,
            actorUsername,
            AuditAction.MACHINE_TRANSFERRED,
            "MACHINE",
            machine.getId(),
            AuditMetadata.forMachineTransfer(
                newAssignment.getId(),
                machine.getCode(),
                sourceWorkstation != null ? sourceWorkstation.getCode() : null,
                targetWorkstation.getCode()
            )
        );

        return toDetailDto(machine, newAssignment);
    }

    private List<TransferImpactDigestCalculator.ScheduleKey> toDigestKeys(List<OperationSchedule> schedules) {
        return schedules.stream()
            .map(s -> new TransferImpactDigestCalculator.ScheduleKey(
                s.getId(),
                s.getVersion(),
                s.getWorkstation().getId(),
                s.getScheduledDate(),
                s.getShift().getId(),
                s.getQueuePosition()
            ))
            .toList();
    }

    private ScheduledOperationImpactDto toScheduleImpactDto(OperationSchedule s) {
        return new ScheduledOperationImpactDto(
            s.getId(),
            s.getVersion(),
            s.getOperation().getId(),
            s.getOperation().getCode(),
            s.getOperation().getOperationType(),
            s.getWorkstation().getId(),
            s.getScheduledDate(),
            s.getShift().getId(),
            s.getShift().getCode(),
            s.getQueuePosition()
        );
    }

    private MachineDetailDto toDetailDto(Machine machine, MachineAssignment assignment) {
        MachineLocationDto location = null;
        if (assignment != null && assignment.getWorkstation() != null) {
            Workstation ws = assignment.getWorkstation();
            Area area = ws.getArea();
            Plant plant = area.getPlant();
            location = new MachineLocationDto(
                plant.getId(),
                plant.getCode(),
                plant.getName(),
                area.getId(),
                area.getCode(),
                area.getName(),
                ws.getId(),
                ws.getCode(),
                ws.getName()
            );
        }

        return new MachineDetailDto(
            machine.getId(),
            machine.getCompany().getId(),
            machine.getCode(),
            machine.getName(),
            machine.getMachineType(),
            machine.getManufacturer(),
            machine.getModel(),
            machine.getSerialNumber(),
            machine.getOperationalStatus(),
            machine.isActive(),
            location
        );
    }
}
