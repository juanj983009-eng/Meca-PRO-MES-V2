package com.mecapro.mes.resources;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import com.mecapro.mes.execution.application.ExecutionService;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.exception.ExecutionDomainException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceService;
import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.infrastructure.persistence.FailureReportJpaRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.PlanningService;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.api.dto.AssignCapabilitiesRequest;
import com.mecapro.mes.resources.api.dto.AssignWorkstationRequest;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.api.dto.TransferImpactResponse;
import com.mecapro.mes.resources.api.dto.TransferMachineRequest;
import com.mecapro.mes.resources.application.CapabilityAdminService;
import com.mecapro.mes.resources.application.DeviceService;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.application.MachineService;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import com.mecapro.mes.resources.domain.ResourceInActiveExecutionException;
import com.mecapro.mes.resources.domain.TransferImpactChangedException;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 11 — Machine Transfer Deterministic Lock Interleaving IT (PostgreSQL 18)")
class MachineTransferConcurrencyIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private CapabilityRepository capabilityRepository;
    @Autowired private CapabilityAdminService capabilityAdminService;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceTokenService deviceTokenService;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private OperationExecutionRepository operationExecutionRepository;
    @Autowired private FailureReportJpaRepository failureReportRepository;
    @Autowired private AuditLogRepository auditLogRepository;

    @Autowired private MachineService machineService;
    @Autowired private PlanningService planningService;
    @Autowired private ExecutionService executionService;
    @Autowired private MaintenanceService maintenanceService;
    @Autowired private DeviceService deviceService;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Company company;
    private Plant plant;
    private Workstation ws1;
    private Workstation ws2;
    private Machine machine1;
    private Device device1;
    private String token1;
    private Shift shift;
    private User user1;
    private Item item;
    private Authentication auth1;
    private TransactionTemplate txTemplate;

    private record InterleavingOutcome(Throwable holderError, Throwable waiterError) {}

    @BeforeEach
    void setUpTestData() {
        txTemplate = new TransactionTemplate(transactionManager);
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Empresa " + suffix, "TAX-" + suffix, true, now, now
        ));
        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PZA", false, BigDecimal.ZERO, true, now, now
        ));
        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta " + suffix, "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));
        Area area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area " + suffix,
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        ws1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS1-" + suffix, "WS 1",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        ws2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "WS 2",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH-" + suffix, "Torno " + suffix, "CNC", "Haas", "ST-20",
                "SN-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine1, ws1, "Initial", "admin", now
        ));

        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-" + suffix, "Tablet " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse prov = deviceTokenService.provisionToken(device1.getId());
        token1 = prov.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                device1, ws1, "Initial device", "admin", now
        ));

        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        Worker worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-" + suffix, "Juan", "Pérez", "11111111", true, now, now
        ));
        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, worker, "user." + suffix, "hash", UserStatus.ACTIVE, now, now
        ));
        AppUserDetails details = new AppUserDetails(
                user1.getId(), user1.getUsername(), "pass", true, "Juan Pérez",
                Set.of("ADMINISTRADOR"),
                Set.of("MAQUINA_TRASLADAR", "DISPOSITIVO_ASIGNAR_ESTACION", "EJECUCION_INICIAR"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.COMPANY, company.getId(), null, null)),
                Collections.emptyList()
        );
        auth1 = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
    }

    private Operation createOperation(OperationStatus status) {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        WorkOrder wo = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-" + suffix, item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc " + suffix,
                new BigDecimal("10.000"), "PZA", now, LocalDate.now(),
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));
        Hp hp = hpRepository.save(new Hp(
                UUID.randomUUID(), wo, "HP-" + suffix, 1,
                new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote " + suffix, user1, now, now
        ));
        return operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 10, "OP10-" + suffix, "TORNEADO",
                "Op 10", 60, status, user1, now, now
        ));
    }

    private void awaitLockContentionObserved(int holderBackendPid) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline) {
            Integer blockedByHolder = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity " +
                    "WHERE datname = current_database() " +
                    "AND pid <> pg_backend_pid() " +
                    "AND wait_event_type = 'Lock' " +
                    "AND ? = ANY(pg_blocking_pids(pid))",
                    Integer.class,
                    holderBackendPid
            );
            if (blockedByHolder != null && blockedByHolder > 0) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError(
                "Expected rival PostgreSQL connection to block on Lock held by backend PID " + holderBackendPid + " within 3s"
        );
    }

    private InterleavingOutcome runInterleaving(Runnable holderAction, Runnable waiterAction) throws Exception {
        CountDownLatch holderLocked = new CountDownLatch(1);
        CountDownLatch releaseHolder = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicReference<Integer> holderBackendPid = new AtomicReference<>();
        AtomicReference<Throwable> holderErr = new AtomicReference<>();
        AtomicReference<Throwable> waiterErr = new AtomicReference<>();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            executor.submit(() -> {
                try {
                    txTemplate.executeWithoutResult(status -> {
                        holderAction.run();
                        Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                        holderBackendPid.set(pid);
                        holderLocked.countDown();
                        try {
                            assertThat(releaseHolder.await(5, TimeUnit.SECONDS)).isTrue();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(e);
                        }
                    });
                } catch (Throwable t) {
                    holderErr.set(t);
                    holderLocked.countDown();
                } finally {
                    done.countDown();
                }
            });

            assertThat(holderLocked.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(holderErr.get()).isNull();
            assertThat(holderBackendPid.get()).isNotNull();

            executor.submit(() -> {
                try {
                    waiterAction.run();
                } catch (Throwable t) {
                    waiterErr.set(t);
                } finally {
                    done.countDown();
                }
            });

            awaitLockContentionObserved(holderBackendPid.get());
            releaseHolder.countDown();
            assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        } finally {
            releaseHolder.countDown();
            executor.shutdownNow();
        }
        return new InterleavingOutcome(holderErr.get(), waiterErr.get());
    }

    @Test
    @DisplayName("Planning holds Workstation lock -> transferMachine blocks on holder PID then fails IMPACT_CHANGED")
    void planningFirst_transferBlocksAndRejectsImpactChanged() throws Exception {
        Operation readyOp = createOperation(OperationStatus.READY);
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> planningService.scheduleOperation(new ScheduleOperationCommand(
                        readyOp.getId(), ws1.getId(), shift.getId(), LocalDate.now().plusDays(1), 1, user1.getId()
                )),
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer after planning lock",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(TransferImpactChangedException.class);

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws1.getId());
        OperationSchedule schedule = operationScheduleRepository.findActiveByOperationId(readyOp.getId()).orElseThrow();
        assertThat(schedule.getWorkstation().getId()).isEqualTo(ws1.getId());
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .noneMatch(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED);
    }

    @Test
    @DisplayName("transferMachine holds Workstation lock -> Planning blocks on holder PID then fails IncompatibleWorkstation")
    void transferFirst_planningBlocksAndRejectsMissingMachine() throws Exception {
        Operation readyOp = createOperation(OperationStatus.READY);
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer before planning",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> planningService.scheduleOperation(new ScheduleOperationCommand(
                        readyOp.getId(), ws1.getId(), shift.getId(), LocalDate.now().plusDays(1), 1, user1.getId()
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(IncompatibleWorkstationException.class);

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws2.getId());
        assertThat(operationScheduleRepository.findActiveByOperationId(readyOp.getId())).isEmpty();
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .anyMatch(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED);
    }

    @Test
    @DisplayName("Execution holds Workstation+Machine locks -> transferMachine blocks on holder PID then fails ResourceInActiveExecutionException")
    void executionFirst_transferBlocksAndRejectsActiveExecution() throws Exception {
        Operation scheduledOp = createOperation(OperationStatus.SCHEDULED);
        Instant now = Instant.now();
        OperationSchedule sch = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), scheduledOp, ws1, shift, null, LocalDate.now(), 1, user1, now, now, now
        ));
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1)),
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer during execution",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(ResourceInActiveExecutionException.class);

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws1.getId());
        assertThat(operationExecutionRepository.findAll().stream()
                .filter(e -> e.getOperation().getId().equals(scheduledOp.getId()))
                .toList()).hasSize(1);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .noneMatch(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED);
    }

    @Test
    @DisplayName("transferMachine holds Workstation+Machine locks -> Execution blocks on holder PID then fails ExecutionDomainException")
    void transferFirst_executionBlocksAndRejectsMissingMachine() throws Exception {
        Operation scheduledOp = createOperation(OperationStatus.SCHEDULED);
        Instant now = Instant.now();
        OperationSchedule sch = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), scheduledOp, ws1, shift, null, LocalDate.now(), 1, user1, now, now, now
        ));
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer before execution",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(ExecutionDomainException.class);

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws2.getId());
        OperationSchedule unchangedSch = operationScheduleRepository.findById(sch.getId()).orElseThrow();
        assertThat(unchangedSch.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(unchangedSch.getWorkstation().getId()).isEqualTo(ws1.getId());
        assertThat(operationExecutionRepository.findAll().stream()
                .filter(e -> e.getOperation().getId().equals(scheduledOp.getId()))
                .toList()).isEmpty();
    }

    @Test
    @DisplayName("Maintenance holds Machine lock -> transferMachine blocks on holder PID then fails ResourceDomainException")
    void maintenanceFirst_transferBlocksAndRejectsBlockedMachine() throws Exception {
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> maintenanceService.reportFailure(new ReportFailureCommand(
                        machine1.getId(), plant.getId(), null, null,
                        "Falla bloqueante concurrente", FailureCategory.MECANICA,
                        FailureSeverity.HIGH, true, user1.getId(), null
                )),
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer during maintenance report",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(ResourceDomainException.class);

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws1.getId());
        assertThat(machineRepository.findById(machine1.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);
        assertThat(failureReportRepository.findActiveBlockingByMachineId(machine1.getId())).isPresent();
    }

    @Test
    @DisplayName("transferMachine holds Machine lock -> Maintenance blocks on holder PID then commits FailureReport")
    void transferFirst_maintenanceBlocksThenReportsFailure() throws Exception {
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer before maintenance",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> maintenanceService.reportFailure(new ReportFailureCommand(
                        machine1.getId(), plant.getId(), null, null,
                        "Falla después de traslado", FailureCategory.MECANICA,
                        FailureSeverity.HIGH, true, user1.getId(), null
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isNull();

        MachineAssignment active = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(active.getWorkstation().getId()).isEqualTo(ws2.getId());
        assertThat(machineRepository.findById(machine1.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);
        assertThat(failureReportRepository.findActiveBlockingByMachineId(machine1.getId())).isPresent();
    }

    @Test
    @DisplayName("DeviceService holds Workstation lock -> transferMachine blocks on holder PID then fails IMPACT_CHANGED")
    void deviceMoveFirst_transferBlocksAndRejectsImpactChanged() throws Exception {
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> deviceService.assignWorkstation(auth1, device1.getId(), new AssignWorkstationRequest(
                        ws2.getId(), "Move device before transfer"
                )),
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer after device move",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(TransferImpactChangedException.class);

        MachineAssignment activeMachine = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(activeMachine.getWorkstation().getId()).isEqualTo(ws1.getId());
        DeviceAssignment activeDevice = deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(device1.getId()).orElseThrow();
        assertThat(activeDevice.getWorkstation().getId()).isEqualTo(ws2.getId());
    }

    @Test
    @DisplayName("transferMachine holds Workstation locks -> DeviceService blocks on holder PID then completes move")
    void transferFirst_deviceMoveBlocksThenCompletes() throws Exception {
        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer before device move",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> deviceService.assignWorkstation(auth1, device1.getId(), new AssignWorkstationRequest(
                        ws2.getId(), "Move device after transfer"
                ))
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isNull();

        MachineAssignment activeMachine = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(activeMachine.getWorkstation().getId()).isEqualTo(ws2.getId());
        DeviceAssignment activeDevice = deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(device1.getId()).orElseThrow();
        assertThat(activeDevice.getWorkstation().getId()).isEqualTo(ws2.getId());
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .anyMatch(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED);
    }

    @Test
    @DisplayName("transferMachine holds ws1/ws2/machine1 -> assignMachineCapabilities blocks on ws1, retries on ws2 -> machine1, and persists")
    void transferFirst_concurrentCapabilityAssignRetriesAndPersists() throws Exception {
        String capCode = "CAP-CONC-" + UUID.randomUUID().toString().substring(0, 6);
        capabilityRepository.save(new Capability(UUID.randomUUID(), capCode, "Concurrent Cap", "Desc", Instant.now()));

        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), ws2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        ws2.getId(), "Transfer before capability assign",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> capabilityAdminService.assignMachineCapabilities(
                        auth1, machine1.getId(), new AssignCapabilitiesRequest(List.of(capCode))
                )
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isNull();

        MachineAssignment activeMachine = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(activeMachine.getWorkstation().getId()).isEqualTo(ws2.getId());

        List<String> persistedCaps = txTemplate.execute(s ->
                machineRepository.findById(machine1.getId()).orElseThrow().getCapabilities().stream()
                        .map(Capability::getCode)
                        .toList()
        );
        assertThat(persistedCaps).containsExactly(capCode);

        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .anyMatch(l -> l.getAction() == AuditAction.MACHINE_CAPABILITIES_UPDATED);
    }

    @Test
    @DisplayName("transferMachine moves machine to plant2 -> plant1-scoped assignMachineCapabilities retries on new station and rejects 403")
    void transferFirst_concurrentCapabilityAssignOutOfScopeRejected() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String capCode = "CAP-OOS-" + suffix;
        capabilityRepository.save(new Capability(UUID.randomUUID(), capCode, "OOS Cap", "Desc", Instant.now()));

        Instant now = Instant.now();
        Plant plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "P2-" + suffix, "Planta 2", "Desc", "Sur", PlantStatus.ACTIVA, now, now
        ));
        Area area2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "A2-" + suffix, "Area 2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        Workstation wsPlant2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area2, "WS-P2-" + suffix, "Estacion P2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        AppUserDetails plant1Details = new AppUserDetails(
                user1.getId(), user1.getUsername(), "pass", true, "Juan Pérez",
                Set.of("SUPERVISOR"),
                Set.of("MAQUINA_GESTIONAR"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.PLANT, null, plant.getId(), null)),
                Collections.emptyList()
        );
        Authentication plant1Auth = new UsernamePasswordAuthenticationToken(plant1Details, null, plant1Details.getAuthorities());

        TransferImpactResponse impact = machineService.getTransferImpact(auth1, machine1.getId(), wsPlant2.getId());

        InterleavingOutcome outcome = runInterleaving(
                () -> machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        wsPlant2.getId(), "Transfer out of plant1 scope",
                        impact.expectUnassigned(), impact.expectedAssignmentId(), impact.impactDigest()
                )),
                () -> capabilityAdminService.assignMachineCapabilities(
                        plant1Auth, machine1.getId(), new AssignCapabilitiesRequest(List.of(capCode))
                )
        );

        assertThat(outcome.holderError()).isNull();
        assertThat(outcome.waiterError()).isInstanceOf(AccessDeniedException.class);

        MachineAssignment activeMachine = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(activeMachine.getWorkstation().getId()).isEqualTo(wsPlant2.getId());

        List<String> persistedCaps = txTemplate.execute(s ->
                machineRepository.findById(machine1.getId()).orElseThrow().getCapabilities().stream()
                        .map(Capability::getCode)
                        .toList()
        );
        assertThat(persistedCaps).isEmpty();
    }

    @Test
    @DisplayName("assignMachineCapabilities rejects existing outer transaction (PROPAGATION_NEVER) so outer rollback leaves no partial capabilities or AuditLog")
    void assignMachineCapabilities_insideOuterTransactionRejectedToPreserveAtomicity() {
        String capCode = "CAP-ATOM-" + UUID.randomUUID().toString().substring(0, 6);
        capabilityRepository.save(new Capability(UUID.randomUUID(), capCode, "Atomicity Cap", "Desc", Instant.now()));

        Throwable caught = null;
        try {
            txTemplate.executeWithoutResult(outerStatus -> {
                capabilityAdminService.assignMachineCapabilities(
                        auth1, machine1.getId(), new AssignCapabilitiesRequest(List.of(capCode))
                );
                outerStatus.setRollbackOnly();
            });
        } catch (Throwable t) {
            caught = t;
        }

        assertThat(caught).isInstanceOf(IllegalTransactionStateException.class);

        List<String> persistedCaps = txTemplate.execute(s ->
                machineRepository.findById(machine1.getId()).orElseThrow().getCapabilities().stream()
                        .map(Capability::getCode)
                        .toList()
        );
        assertThat(persistedCaps).isEmpty();

        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId()))
                .noneMatch(l -> l.getAction() == AuditAction.MACHINE_CAPABILITIES_UPDATED);
    }
}
