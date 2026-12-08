package com.mecapro.mes.execution.application;

import com.mecapro.mes.error.ProblemCode;
import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.domain.exception.ExecutionDomainException;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionStateException;
import com.mecapro.mes.execution.domain.exception.WorkstationBusyException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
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
import com.mecapro.mes.planning.application.dto.CancelScheduleCommand;
import com.mecapro.mes.planning.application.dto.RescheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException;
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
import com.mecapro.mes.resources.api.dto.AssignWorkstationRequest;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.api.dto.TransferMachineRequest;
import com.mecapro.mes.resources.application.DeviceService;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.application.MachineService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceAssignmentDomainService;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.MachineAssignmentDomainService;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.domain.ResourceInActiveExecutionException;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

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
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Execution Application Concurrency Integration Tests (PostgreSQL 18)")
class ExecutionConcurrencyIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private MachineAssignmentDomainService machineAssignmentDomainService;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceAssignmentDomainService deviceAssignmentDomainService;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private OperationExecutionRepository operationExecutionRepository;

    @Autowired private ExecutionService executionService;
    @Autowired private PlanningService planningService;
    @Autowired private MachineService machineService;
    @Autowired private DeviceService deviceService;
    @Autowired private DeviceTokenService deviceTokenService;

    private Company company;
    private Item item;
    private Plant plant;
    private Area area;
    private Workstation workstation1;
    private Workstation workstation2;
    private Machine machine1;
    private Machine machine2;
    private Device device1;
    private String token1;
    private Device device2;
    private String token2;
    private Shift shift;
    private Worker worker1;
    private User user1;
    private Authentication auth1;
    private Worker worker2;
    private User user2;
    private Authentication auth2;

    @BeforeEach
    void setUpTestData() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Empresa " + suffix, "TAX-" + suffix, true, now, now
        ));

        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Exe " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PZA", false, BigDecimal.ZERO, true, now, now
        ));

        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta " + suffix, "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area Mecanizado " + suffix,
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        workstation1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS1-" + suffix, "Torno Haas " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "Centro Fresa " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH1-" + suffix, "Torno ST20", "CNC", "Haas", "ST-20",
                "SN1-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine1, workstation1, "Asignación inicial", "admin", now
        ));

        machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH2-" + suffix, "Fresa VF2", "CNC", "Haas", "VF-2",
                "SN2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine2, workstation2, "Asignación inicial", "admin", now
        ));

        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB1-" + suffix, "Tablet 1 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse prov1 = deviceTokenService.provisionToken(device1.getId());
        token1 = prov1.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                device1, workstation1, "Asignación inicial", "admin", now
        ));

        device2 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB2-" + suffix, "Tablet 2 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse prov2 = deviceTokenService.provisionToken(device2.getId());
        token2 = prov2.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                device2, workstation2, "Asignación inicial", "admin", now
        ));

        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP1-" + suffix, "Juan", "Pérez", "11111111", true, now, now
        ));
        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, worker1, "user1." + suffix, "hash", UserStatus.ACTIVE, now, now
        ));
        AppUserDetails userDetails1 = new AppUserDetails(
                user1.getId(), user1.getUsername(), "pass", true, "Juan Pérez",
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR", "EJECUCION_VER"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.PLANT, company.getId(), plant.getId(), null)),
                Collections.emptyList()
        );
        auth1 = new UsernamePasswordAuthenticationToken(userDetails1, null, userDetails1.getAuthorities());

        worker2 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP2-" + suffix, "Pedro", "Gómez", "22222222", true, now, now
        ));
        user2 = userRepository.save(new User(
                UUID.randomUUID(), company, worker2, "user2." + suffix, "hash", UserStatus.ACTIVE, now, now
        ));
        AppUserDetails userDetails2 = new AppUserDetails(
                user2.getId(), user2.getUsername(), "pass", true, "Pedro Gómez",
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR", "EJECUCION_VER"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.PLANT, company.getId(), plant.getId(), null)),
                Collections.emptyList()
        );
        auth2 = new UsernamePasswordAuthenticationToken(userDetails2, null, userDetails2.getAuthorities());
    }

    private OperationSchedule createScheduledOperation(Workstation ws, int sequenceNo, String opCode, int queuePos) {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        WorkOrder wo = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-" + suffix,
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc " + suffix,
                new BigDecimal("10.000"), "PZA", now, LocalDate.now(),
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));

        Hp hp = hpRepository.save(new Hp(
                UUID.randomUUID(), wo, "HP-" + suffix, 1,
                new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote " + suffix, user1, now, now
        ));

        Operation op = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, sequenceNo, opCode + "-" + suffix, "TORNEADO",
                "Op " + opCode, 60, OperationStatus.SCHEDULED, user1, now, now
        ));

        return operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), op, ws, shift, null,
                LocalDate.now(), queuePos, user1, now, now, now
        ));
    }

    @Test
    @DisplayName("Double START on same schedule: exactly 1 succeeds, 1 fails safely, exactly 1 execution in DB")
    void doubleStart_sameSchedule_exactlyOneSucceeds() throws Exception {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable startTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(startTask);
        executor.submit(startTask);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown(); // Release threads simultaneously
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        // Verification in DB
        List<OperationExecution> executions = operationExecutionRepository.findAll().stream()
                .filter(e -> e.getOperationSchedule().getId().equals(sch.getId()))
                .toList();
        assertThat(executions).hasSize(1);
        assertThat(executions.get(0).getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);

        OperationSchedule updatedSchedule = operationScheduleRepository.findById(sch.getId()).orElseThrow();
        assertThat(updatedSchedule.getStatus()).isEqualTo(OperationScheduleStatus.STARTED);
    }

    @Test
    @DisplayName("Double START on same workstation with different schedules: exactly 1 succeeds, 1 fails with WorkstationBusyException")
    void doubleStart_sameWorkstation_differentSchedules_exactlyOneSucceeds() throws Exception {
        OperationSchedule sch1 = createScheduledOperation(workstation1, 10, "OP10", 1);
        OperationSchedule sch2 = createScheduledOperation(workstation1, 20, "OP20", 2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.startExecution(new StartExecutionCommand(sch1.getId(), token1, auth1));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.startExecution(new StartExecutionCommand(sch2.getId(), token1, auth1));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        // Verify that workstation has exactly 1 active execution
        List<OperationExecution> activeExecutions = operationExecutionRepository.findAll().stream()
                .filter(e -> e.getWorkstation().getId().equals(workstation1.getId()) && e.getStatus() == OperationExecutionStatus.IN_PROGRESS)
                .toList();
        assertThat(activeExecutions).hasSize(1);
    }

    @Test
    @DisplayName("Double COMPLETE on same execution: exactly 1 succeeds, 1 fails, execution is COMPLETED")
    void doubleComplete_sameExecution_exactlyOneSucceeds() throws Exception {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);
        OperationExecution execution = executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable completeTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.completeExecution(new CompleteExecutionCommand(
                        execution.getId(), new BigDecimal("10.000"), token1, auth1
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(completeTask);
        executor.submit(completeTask);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        OperationExecution updatedExecution = operationExecutionRepository.findById(execution.getId()).orElseThrow();
        assertThat(updatedExecution.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
        assertThat(updatedExecution.getCompletedAt()).isNotNull();

        Machine updatedMachine = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(updatedMachine.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
    }

    @Test
    @DisplayName("START vs Cancel Schedule: deterministic locking resolves without deadlocks")
    void startVsCancelSchedule_noDeadlocks() throws Exception {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger cancelSuccess = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));
                startSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                planningService.cancelSchedule(new CancelScheduleCommand(sch.getId(), "Cancel concurrent", user1.getId()));
                cancelSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // Exactly one of the mutually exclusive actions succeeded without deadlocks
        assertThat(startSuccess.get() + cancelSuccess.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("START vs Reschedule Schedule: deterministic locking on Operation serializes safely without deadlocks")
    void startVsReschedule_serializesSafely() throws Exception {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger rescheduleSuccess = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));
                startSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                planningService.rescheduleOperation(new RescheduleOperationCommand(
                        sch.getId(), workstation2.getId(), shift.getId(), LocalDate.now().plusDays(1), 1, "Reprogramación concurrente", user1.getId()
                ));
                rescheduleSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // Exactly one of the mutually exclusive actions succeeded without deadlocks
        assertThat(startSuccess.get() + rescheduleSuccess.get()).isEqualTo(1);

        if (startSuccess.get() == 1) {
            OperationSchedule updated = operationScheduleRepository.findById(sch.getId()).orElseThrow();
            assertThat(updated.getStatus()).isEqualTo(OperationScheduleStatus.STARTED);
            List<OperationExecution> execs = operationExecutionRepository.findAll().stream()
                    .filter(e -> e.getOperationSchedule().getId().equals(sch.getId()))
                    .toList();
            assertThat(execs).hasSize(1);
        } else {
            OperationSchedule updated = operationScheduleRepository.findById(sch.getId()).orElseThrow();
            assertThat(updated.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
            List<OperationSchedule> activeSchedules = operationScheduleRepository.findAll().stream()
                    .filter(s -> s.getOperation().getId().equals(sch.getOperation().getId()) && s.getStatus() == OperationScheduleStatus.SCHEDULED)
                    .toList();
            assertThat(activeSchedules).hasSize(1);
            assertThat(activeSchedules.get(0).getWorkstation().getId()).isEqualTo(workstation2.getId());
        }
    }

    @Test
    @DisplayName("START vs Machine Transfer: transfer rejected safely when machine is in active execution")
    void startVsMachineTransfer_serializesSafely() {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);
        var impact = machineService.getTransferImpact(auth1, machine1.getId(), workstation2.getId());
        executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));

        // Attempting to transfer machine1 while in active execution must fail
        TransferMachineRequest transferReq = new TransferMachineRequest(
                workstation2.getId(),
                "Reubicación de mantenimiento",
                impact.expectUnassigned(),
                impact.expectedAssignmentId(),
                impact.impactDigest()
        );

        assertThatThrownBy(() -> machineService.transferMachine(auth1, machine1.getId(), transferReq))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");
    }

    @Test
    @DisplayName("START vs Device Reassignment: reassigning active device rejected with ResourceInActiveExecutionException")
    void startVsDeviceReassignment_rejectsWhenActive() {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);
        executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));

        AssignWorkstationRequest reassignReq = new AssignWorkstationRequest(
                workstation2.getId(), "Reasignación a otro puesto"
        );

        assertThatThrownBy(() -> deviceService.assignWorkstation(auth1, device1.getId(), reassignReq))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");
    }

    @Test
    @DisplayName("START vs Token Revoke: revoking token of active device rejected with ResourceInActiveExecutionException")
    void startVsTokenRevocation_rejectsWhenActive() {
        OperationSchedule sch = createScheduledOperation(workstation1, 10, "OP10", 1);
        executionService.startExecution(new StartExecutionCommand(sch.getId(), token1, auth1));

        assertThatThrownBy(() -> deviceTokenService.revokeToken(device1.getId()))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");

        assertThatThrownBy(() -> deviceTokenService.rotateToken(device1.getId()))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");
    }

    @Test
    @DisplayName("Concurrent Final COMPLETE of 2 HPs in same WorkOrder: both succeed, WorkOrder transitions to COMPLETED")
    void concurrentFinalComplete_twoHps_bothSucceed_workOrderCompleted() throws Exception {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        WorkOrder wo = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-" + suffix,
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc " + suffix,
                new BigDecimal("20.000"), "PZA", now, LocalDate.now(),
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));

        // HP 1 on workstation 1
        Hp hp1 = hpRepository.save(new Hp(
                UUID.randomUUID(), wo, "HP1-" + suffix, 1,
                new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote 1", user1, now, now
        ));
        Operation op1 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp1, 10, "OP1-" + suffix, "TORNEADO",
                "Op 1", 60, OperationStatus.SCHEDULED, user1, now, now
        ));
        OperationSchedule sch1 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), op1, workstation1, shift, null,
                LocalDate.now(), 1, user1, now, now, now
        ));
        OperationExecution exec1 = executionService.startExecution(new StartExecutionCommand(sch1.getId(), token1, auth1));

        // HP 2 on workstation 2
        Hp hp2 = hpRepository.save(new Hp(
                UUID.randomUUID(), wo, "HP2-" + suffix, 2,
                new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote 2", user2, now, now
        ));
        Operation op2 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp2, 10, "OP2-" + suffix, "FRESADO",
                "Op 2", 60, OperationStatus.SCHEDULED, user2, now, now
        ));
        OperationSchedule sch2 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), op2, workstation2, shift, null,
                LocalDate.now(), 1, user2, now, now, now
        ));
        OperationExecution exec2 = executionService.startExecution(new StartExecutionCommand(sch2.getId(), token2, auth2));

        // Concurrently complete both executions
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.completeExecution(new CompleteExecutionCommand(
                        exec1.getId(), new BigDecimal("10.000"), token1, auth1
                ));
                successCount.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                executionService.completeExecution(new CompleteExecutionCommand(
                        exec2.getId(), new BigDecimal("10.000"), token2, auth2
                ));
                successCount.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(15, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(2);

        WorkOrder updatedWo = workOrderRepository.findById(wo.getId()).orElseThrow();
        assertThat(updatedWo.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
    }
}
