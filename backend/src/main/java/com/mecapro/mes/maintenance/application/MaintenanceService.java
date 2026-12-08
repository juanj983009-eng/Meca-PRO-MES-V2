package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AcknowledgeFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AssignTechnicianCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CancelFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CloseFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.FinishInterventionCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReleaseMachineCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.StartInterventionCommand;
import com.mecapro.mes.maintenance.application.exception.MaintenanceConflictException;
import com.mecapro.mes.maintenance.application.exception.MaintenanceResourceNotFoundException;
import com.mecapro.mes.maintenance.application.exception.MaintenanceValidationException;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import com.mecapro.mes.maintenance.domain.exception.ActiveInterventionAlreadyExistsException;
import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;
import com.mecapro.mes.maintenance.domain.exception.MachineAlreadyHasActiveFailureException;
import com.mecapro.mes.maintenance.domain.exception.MachineUnderMaintenanceException;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaEntity;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MachineReleaseJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenanceInterventionJpaEntity;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenanceInterventionJpaRepository;
import com.mecapro.mes.maintenance.infrastructure.persistence.MaintenancePersistenceMapper;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class MaintenanceService {

    private final FailureReportJpaRepository failureReportRepository;
    private final MaintenanceInterventionJpaRepository interventionRepository;
    private final MachineReleaseJpaRepository releaseRepository;
    private final MaintenancePersistenceMapper mapper;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final PlantRepository plantRepository;
    private final WorkerRepository workerRepository;
    private final OperationExecutionRepository operationExecutionRepository;
    private final DowntimeEventRepository downtimeEventRepository;
    private final Clock clock;

    public MaintenanceService(
            FailureReportJpaRepository failureReportRepository,
            MaintenanceInterventionJpaRepository interventionRepository,
            MachineReleaseJpaRepository releaseRepository,
            MaintenancePersistenceMapper mapper,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            PlantRepository plantRepository,
            WorkerRepository workerRepository,
            OperationExecutionRepository operationExecutionRepository,
            DowntimeEventRepository downtimeEventRepository,
            Clock clock
    ) {
        this.failureReportRepository = failureReportRepository;
        this.interventionRepository = interventionRepository;
        this.releaseRepository = releaseRepository;
        this.mapper = mapper;
        this.machineRepository = machineRepository;
        this.machineAssignmentRepository = machineAssignmentRepository;
        this.plantRepository = plantRepository;
        this.workerRepository = workerRepository;
        this.operationExecutionRepository = operationExecutionRepository;
        this.downtimeEventRepository = downtimeEventRepository;
        this.clock = clock;
    }

    @Transactional
    public FailureReport reportFailure(ReportFailureCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        if (cmd.machineId() == null) {
            throw new MaintenanceValidationException("machineId is required to report a machine failure");
        }
        Instant now = clock.instant();

        Machine machine = machineRepository.findByIdForUpdate(cmd.machineId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + cmd.machineId()));

        if (!machine.isActive()) {
            throw new MaintenanceValidationException("Cannot report failure on inactive machine: " + machine.getCode());
        }
        if (machine.getOperationalStatus() == OperationalStatus.FUERA_DE_SERVICIO && cmd.requiresMachineBlocking()) {
            throw new MachineUnderMaintenanceException("Machine " + machine.getCode() + " is already FUERA_DE_SERVICIO");
        }

        if (cmd.requiresMachineBlocking()
                && failureReportRepository.findActiveBlockingByMachineId(machine.getId()).isPresent()) {
            throw new MachineAlreadyHasActiveFailureException(
                    "Machine " + machine.getCode() + " already has an active blocking failure report"
            );
        }

        UUID companyId = machine.getCompany().getId();
        LocationSnapshot location = resolveLocationSnapshot(machine, companyId, cmd.explicitPlantId());
        validateExecutionAndDowntimeContext(machine, cmd);

        UUID reportId = UUID.randomUUID();
        String code = generateFailureCode(reportId, now);

        FailureReport report = FailureReport.report(
                reportId,
                companyId,
                location.plantId(),
                location.areaId(),
                location.workstationId(),
                machine.getId(),
                cmd.operationExecutionId(),
                cmd.downtimeEventId(),
                code,
                cmd.symptomDescription(),
                cmd.category(),
                cmd.severity(),
                cmd.requiresMachineBlocking(),
                now,
                cmd.reportedByUserId(),
                cmd.reportedByWorkerId()
        );

        if (cmd.requiresMachineBlocking()) {
            machine.setOperationalStatus(OperationalStatus.MANTENIMIENTO);
            machineRepository.save(machine);
        }

        try {
            FailureReportJpaEntity saved = failureReportRepository.saveAndFlush(mapper.toJpaEntity(report));
            return mapper.toDomain(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new MachineAlreadyHasActiveFailureException(
                    "Concurrent active blocking failure conflict for machine " + machine.getCode()
            );
        }
    }

    @Transactional
    public FailureReport acknowledge(AcknowledgeFailureCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();
        FailureReportJpaEntity entity = lockFailureReport(cmd.failureReportId());
        FailureReport domain = mapper.toDomain(entity);
        domain.acknowledge(cmd.acknowledgedByUserId(), now);
        return mapper.toDomain(failureReportRepository.saveAndFlush(mapper.toJpaEntity(domain, entity.getVersion())));
    }

    @Transactional
    public FailureReport assignTechnician(AssignTechnicianCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();
        FailureReportJpaEntity entity = lockFailureReport(cmd.failureReportId());
        FailureReport domain = mapper.toDomain(entity);

        Worker worker = workerRepository.findById(cmd.technicianWorkerId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException(
                        "Technician worker not found: " + cmd.technicianWorkerId()
                ));
        if (!worker.isActive() || !Objects.equals(worker.getCompany().getId(), domain.getCompanyId())) {
            throw new MaintenanceValidationException("Assigned technician must be an active worker in the same company");
        }

        domain.assignTechnician(worker.getId(), cmd.assignedByUserId(), now);
        return mapper.toDomain(failureReportRepository.saveAndFlush(mapper.toJpaEntity(domain, entity.getVersion())));
    }

    @Transactional
    public MaintenanceIntervention startIntervention(StartInterventionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();

        FailureReportJpaEntity reportEntity = lockFailureReport(cmd.failureReportId());
        FailureReport report = mapper.toDomain(reportEntity);

        Machine machine = machineRepository.findByIdForUpdate(report.getMachineId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + report.getMachineId()));

        if (interventionRepository.findByFailureReportIdAndResult(report.getId(), InterventionResult.IN_PROGRESS).isPresent()) {
            throw new ActiveInterventionAlreadyExistsException(
                    "FailureReport " + report.getCode() + " already has an active intervention IN_PROGRESS"
            );
        }

        Worker worker = workerRepository.findById(cmd.technicianWorkerId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException(
                        "Technician worker not found: " + cmd.technicianWorkerId()
                ));
        if (!worker.isActive() || !Objects.equals(worker.getCompany().getId(), report.getCompanyId())) {
            throw new MaintenanceValidationException("Technician must be an active worker in the same company");
        }

        if (!report.isRequiresMachineBlocking()) {
            Optional<FailureReportJpaEntity> otherBlocking = failureReportRepository.findActiveBlockingByMachineId(machine.getId());
            if (otherBlocking.isPresent() && !otherBlocking.get().getId().equals(report.getId())) {
                throw new MachineAlreadyHasActiveFailureException(
                        "Machine " + machine.getCode() + " already has another active blocking failure"
                );
            }
            report.escalateToBlocking(now);
        }

        report.startIntervention(now);
        machine.setOperationalStatus(OperationalStatus.MANTENIMIENTO);
        machineRepository.save(machine);
        failureReportRepository.saveAndFlush(mapper.toJpaEntity(report, reportEntity.getVersion()));

        MaintenanceIntervention intervention = MaintenanceIntervention.start(
                UUID.randomUUID(),
                report.getId(),
                machine.getId(),
                worker.getId(),
                cmd.technicianUserId(),
                now,
                cmd.observations()
        );
        try {
            MaintenanceInterventionJpaEntity saved = interventionRepository.saveAndFlush(mapper.toJpaEntity(intervention));
            return mapper.toDomain(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ActiveInterventionAlreadyExistsException(
                    "Concurrent active intervention conflict for FailureReport " + report.getCode()
            );
        }
    }

    @Transactional
    public MaintenanceIntervention finishIntervention(FinishInterventionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();

        MaintenanceInterventionJpaEntity intEntity = interventionRepository.findByIdForUpdate(cmd.interventionId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException(
                        "MaintenanceIntervention not found: " + cmd.interventionId()
                ));
        MaintenanceIntervention intervention = mapper.toDomain(intEntity);

        FailureReportJpaEntity reportEntity = lockFailureReport(intervention.getFailureReportId());
        FailureReport report = mapper.toDomain(reportEntity);

        intervention.finish(cmd.result(), cmd.diagnosis(), cmd.actionsPerformed(), cmd.observations(), now);
        report.finishIntervention(cmd.result(), cmd.finishedByUserId(), now);

        MaintenanceInterventionJpaEntity savedInt = interventionRepository.saveAndFlush(
                mapper.toJpaEntity(intervention, intEntity.getVersion())
        );
        failureReportRepository.saveAndFlush(mapper.toJpaEntity(report, reportEntity.getVersion()));

        // MNT-INV-004: Machine.operationalStatus remains MANTENIMIENTO until explicit MachineRelease
        return mapper.toDomain(savedInt);
    }

    @Transactional
    public MachineRelease releaseMachine(ReleaseMachineCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();

        FailureReportJpaEntity reportEntity = lockFailureReport(cmd.failureReportId());
        FailureReport report = mapper.toDomain(reportEntity);

        Machine machine = machineRepository.findByIdForUpdate(report.getMachineId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + report.getMachineId()));

        if (releaseRepository.existsByFailureReportId(report.getId())) {
            throw new MaintenanceConflictException("MachineRelease already exists for FailureReport " + report.getCode());
        }

        List<MaintenanceInterventionJpaEntity> interventions =
                interventionRepository.findByFailureReportIdOrderByStartedAtAsc(report.getId());
        boolean hasSuccessfulIntervention = interventions.stream()
                .anyMatch(i -> i.getResult() == InterventionResult.SUCCESSFUL);
        if (!hasSuccessfulIntervention) {
            throw new InvalidMaintenanceStateException(
                    "MachineRelease requires at least one SUCCESSFUL MaintenanceIntervention"
            );
        }

        MachineRelease release = MachineRelease.create(
                UUID.randomUUID(),
                report.getId(),
                machine.getId(),
                cmd.releasedByUserId(),
                now,
                cmd.verificationNotes(),
                cmd.observations(),
                report.getStatus()
        );

        // ADR-013 B.1 / B.2 & MNT-INV-006 / MNT-INV-007:
        // Never resume execution or close downtime automatically.
        boolean hasActiveExecution = operationExecutionRepository.existsActiveByMachineId(machine.getId());
        machine.setOperationalStatus(hasActiveExecution ? OperationalStatus.DETENIDA : OperationalStatus.OPERATIVA);
        machineRepository.save(machine);

        try {
            return mapper.toDomain(releaseRepository.saveAndFlush(mapper.toJpaEntity(release)));
        } catch (DataIntegrityViolationException ex) {
            throw new MaintenanceConflictException(
                    "Concurrent MachineRelease conflict for FailureReport " + report.getCode(), ex
            );
        }
    }

    @Transactional
    public FailureReport closeReport(CloseFailureReportCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();

        FailureReportJpaEntity reportEntity = lockFailureReport(cmd.failureReportId());
        FailureReport report = mapper.toDomain(reportEntity);
        boolean hasRelease = releaseRepository.existsByFailureReportId(report.getId());

        report.close(cmd.closedByUserId(), now, hasRelease);
        return mapper.toDomain(failureReportRepository.saveAndFlush(mapper.toJpaEntity(report, reportEntity.getVersion())));
    }

    @Transactional
    public FailureReport cancelReport(CancelFailureReportCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Instant now = clock.instant();

        FailureReportJpaEntity reportEntity = lockFailureReport(cmd.failureReportId());
        FailureReport report = mapper.toDomain(reportEntity);

        Machine machine = machineRepository.findByIdForUpdate(report.getMachineId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + report.getMachineId()));

        boolean wasBlocking = report.isBlockingActive();
        report.cancel(cmd.cancellationReason(), cmd.cancelledByUserId(), now);

        if (wasBlocking && machine.getOperationalStatus() == OperationalStatus.MANTENIMIENTO) {
            boolean hasActiveExecution = operationExecutionRepository.existsActiveByMachineId(machine.getId());
            machine.setOperationalStatus(hasActiveExecution ? OperationalStatus.DETENIDA : OperationalStatus.OPERATIVA);
            machineRepository.save(machine);
        }

        return mapper.toDomain(failureReportRepository.saveAndFlush(mapper.toJpaEntity(report, reportEntity.getVersion())));
    }

    @Transactional
    public Machine markMachineOutOfService(UUID failureReportId, UUID userId) {
        Objects.requireNonNull(failureReportId, "failureReportId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");

        FailureReportJpaEntity reportEntity = lockFailureReport(failureReportId);
        FailureReport report = mapper.toDomain(reportEntity);
        if (report.getStatus() == FailureReportStatus.CLOSED || report.getStatus() == FailureReportStatus.CANCELLED) {
            throw new InvalidMaintenanceStateException(
                    "Cannot mark machine FUERA_DE_SERVICIO from terminal report status: " + report.getStatus()
            );
        }

        Machine machine = machineRepository.findByIdForUpdate(report.getMachineId())
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Machine not found: " + report.getMachineId()));
        machine.setOperationalStatus(OperationalStatus.FUERA_DE_SERVICIO);
        return machineRepository.save(machine);
    }

    private FailureReportJpaEntity lockFailureReport(UUID failureReportId) {
        return failureReportRepository.findByIdForUpdate(failureReportId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("FailureReport not found: " + failureReportId));
    }

    private LocationSnapshot resolveLocationSnapshot(Machine machine, UUID companyId, UUID explicitPlantId) {
        Optional<MachineAssignment> activeAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId());
        if (activeAssignment.isPresent()) {
            MachineAssignment assignment = activeAssignment.get();
            return new LocationSnapshot(
                    assignment.getWorkstation().getArea().getPlant().getId(),
                    assignment.getWorkstation().getArea().getId(),
                    assignment.getWorkstation().getId()
            );
        }
        if (explicitPlantId == null) {
            throw new MaintenanceValidationException(
                    "explicitPlantId is required when machine " + machine.getCode() + " has no active workstation assignment"
            );
        }
        Plant plant = plantRepository.findById(explicitPlantId)
                .orElseThrow(() -> new MaintenanceResourceNotFoundException("Plant not found: " + explicitPlantId));
        if (!Objects.equals(plant.getCompany().getId(), companyId)) {
            throw new MaintenanceValidationException("Plant " + explicitPlantId + " does not belong to machine company");
        }
        return new LocationSnapshot(plant.getId(), null, null);
    }

    private void validateExecutionAndDowntimeContext(Machine machine, ReportFailureCommand cmd) {
        if (cmd.operationExecutionId() != null) {
            OperationExecution execution = operationExecutionRepository.findById(cmd.operationExecutionId())
                    .orElseThrow(() -> new MaintenanceResourceNotFoundException(
                            "OperationExecution not found: " + cmd.operationExecutionId()
                    ));
            if (execution.getMachine() == null) {
                throw new MaintenanceValidationException("Cannot report machine failure on a machine-less OperationExecution");
            }
            if (!Objects.equals(execution.getMachine().getId(), machine.getId())) {
                throw new MaintenanceValidationException(
                        "OperationExecution " + execution.getId() + " is not running on machine " + machine.getCode()
                );
            }
            if (execution.getStatus() != OperationExecutionStatus.IN_PROGRESS) {
                throw new MaintenanceValidationException(
                        "OperationExecution " + execution.getId() + " is not IN_PROGRESS (status: " + execution.getStatus() + ")"
                );
            }
            if (cmd.requiresMachineBlocking() && cmd.downtimeEventId() == null) {
                throw new MaintenanceValidationException(
                        "downtimeEventId is mandatory for a blocking failure during an active OperationExecution"
                );
            }
        }

        if (cmd.downtimeEventId() != null) {
            if (cmd.operationExecutionId() == null) {
                throw new MaintenanceValidationException("operationExecutionId is required when downtimeEventId is provided");
            }
            DowntimeEvent downtime = downtimeEventRepository.findById(cmd.downtimeEventId())
                    .orElseThrow(() -> new MaintenanceResourceNotFoundException(
                            "DowntimeEvent not found: " + cmd.downtimeEventId()
                    ));
            if (!downtime.isActive()) {
                throw new MaintenanceValidationException(
                        "DowntimeEvent " + downtime.getId() + " is already closed and cannot be linked"
                );
            }
            if (!Objects.equals(downtime.getOperationExecution().getId(), cmd.operationExecutionId())) {
                throw new MaintenanceValidationException(
                        "DowntimeEvent " + downtime.getId() + " does not belong to OperationExecution " + cmd.operationExecutionId()
                );
            }
            if (downtime.getOperationExecution().getMachine() == null
                    || !Objects.equals(downtime.getOperationExecution().getMachine().getId(), machine.getId())) {
                throw new MaintenanceValidationException(
                        "DowntimeEvent " + downtime.getId() + " does not correspond to machine " + machine.getCode()
                );
            }
        }
    }

    private static String generateFailureCode(UUID reportId, Instant timestamp) {
        int year = Year.from(timestamp.atZone(java.time.ZoneOffset.UTC)).getValue();
        String suffix = reportId.toString().substring(0, 8).toUpperCase();
        return "FALLA-" + year + "-" + suffix;
    }

    private record LocationSnapshot(UUID plantId, UUID areaId, UUID workstationId) {
    }
}
