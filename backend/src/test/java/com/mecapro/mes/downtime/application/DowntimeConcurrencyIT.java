package com.mecapro.mes.downtime.application;

import com.mecapro.mes.downtime.application.dto.EndDowntimeCommand;
import com.mecapro.mes.downtime.application.dto.StartDowntimeCommand;
import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.downtime.domain.exception.ActiveDowntimeAlreadyExistsException;
import com.mecapro.mes.downtime.domain.exception.NoActiveDowntimeException;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.application.ExecutionService;
import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionStateException;
import com.mecapro.mes.execution.domain.exception.ResourceBusyException;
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
import com.mecapro.mes.planning.domain.OperationSchedule;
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
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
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
import java.time.Clock;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Downtime Concurrency & Multi-Resource Locking Integration Tests (PostgreSQL 18)")
class DowntimeConcurrencyIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceTokenService deviceTokenService;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private OperationExecutionRepository operationExecutionRepository;
    @Autowired private DowntimeReasonRepository downtimeReasonRepository;
    @Autowired private DowntimeEventRepository downtimeEventRepository;
    @Autowired private ExecutionService executionService;
    @Autowired private DowntimeService downtimeService;
    @Autowired private MachineService machineService;
    @Autowired private DeviceService deviceService;
    @Autowired private Clock clock;

    private Company company;
    private Item item;
    private Plant plant;
    private Area area;
    private Workstation workstation1;
    private Workstation workstation2;
    private Workstation workstationManual;
    private Machine machine1;
    private Machine machine2;
    private Device device1;
    private String token1;
    private Device device2;
    private String token2;
    private Device deviceManual;
    private String tokenManual;
    private Shift shift;
    private Worker worker1;
    private User user1;
    private Authentication auth1;
    private Worker worker2;
    private User user2;
    private Authentication auth2;
    private DowntimeReason activeReason;

    @BeforeEach
    void setUpTestData() {
        Instant now = Instant.now(clock);
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Empresa " + suffix, "TAX-" + suffix, true, now, now
        ));

        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item DT " + suffix, "Desc",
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
                UUID.randomUUID(), area, "WS2-" + suffix, "Fresa Haas " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        workstationManual = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS-MAN-" + suffix, "Puesto Manual " + suffix,
                WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, now, now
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

        deviceManual = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-MAN-" + suffix, "Tablet Manual " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse provManual = deviceTokenService.provisionToken(deviceManual.getId());
        tokenManual = provManual.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                deviceManual, workstationManual, "Asignación inicial", "admin", now
        ));

        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP1-" + suffix, "Carlos", "Mendoza", "11111111", true, now, now
        ));
        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, worker1, "user1." + suffix, "hash", UserStatus.ACTIVE, now, now
        ));
        AppUserDetails userDetails1 = new AppUserDetails(
                user1.getId(), user1.getUsername(), "pass", true, "Carlos Mendoza",
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR", "PARADA_INICIAR", "PARADA_FINALIZAR"),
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
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR", "PARADA_INICIAR", "PARADA_FINALIZAR"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.PLANT, company.getId(), plant.getId(), null)),
                Collections.emptyList()
        );
        auth2 = new UsernamePasswordAuthenticationToken(userDetails2, null, userDetails2.getAuthorities());

        activeReason = downtimeReasonRepository.findByCode("FALLA_MAQUINA")
                .orElseThrow(() -> new IllegalStateException("Missing seeded reason FALLA_MAQUINA"));
    }

    private OperationExecution startNewExecution(Workstation ws, String token, User user, Authentication auth) {
        Instant now = Instant.now(clock);
        LocalDate scheduledDate = LocalDate.now(clock);
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        WorkOrder wo = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-" + suffix,
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc " + suffix,
                new BigDecimal("10.000"), "PZA", now, scheduledDate,
                WorkOrderStatus.CONFIRMED, user, now, now
        ));

        Hp hp = hpRepository.save(new Hp(
                UUID.randomUUID(), wo, "HP-" + suffix, 1,
                new BigDecimal("10.000"), "PZA", HpPriority.NORMAL,
                HpStatus.PLANNED, null, user, now, now
        ));

        Operation op = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 10, "OP-" + suffix, "Torneado",
                "Op " + suffix, 60, OperationStatus.SCHEDULED, user, now, now
        ));

        OperationSchedule schedule = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), op, ws, shift, null,
                scheduledDate, 1, user, now, now, now
        ));

        return executionService.startExecution(new StartExecutionCommand(schedule.getId(), token, auth));
    }

    // =========================================================================
    // 5. START vs START (Same Execution)
    // =========================================================================
    @Test
    @DisplayName("START vs START on same execution: exactly 1 succeeds, 1 rejected, 1 active downtime, machine DETENIDA")
    void startVsStart_sameExecution_exactlyOneSucceeds() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicReference<Throwable> failureReason = new AtomicReference<>();

        Runnable startTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        execution.getId(), activeReason.getId(), "Concurrent Start", token1, auth1
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
                failureReason.set(e);
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(startTask);
        executor.submit(startTask);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);
        assertThat(failureReason.get()).isInstanceOf(ActiveDowntimeAlreadyExistsException.class);

        // Verify DB State
        List<DowntimeEvent> events = downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(execution.getId());
        assertThat(events).hasSize(1);
        assertThat(events.get(0).isActive()).isTrue();

        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);

        OperationExecution executionInDb = operationExecutionRepository.findById(execution.getId()).orElseThrow();
        assertThat(executionInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
    }

    // =========================================================================
    // 6. START vs COMPLETE (Same Execution)
    // =========================================================================
    @Test
    @DisplayName("START vs COMPLETE on same execution: exactly 1 succeeds without deadlock, never COMPLETED with active downtime")
    void startVsComplete_sameExecution_serializesDeterministically() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger completeSuccess = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        execution.getId(), activeReason.getId(), "Concurrent Start", token1, auth1
                ));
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
                executionService.completeExecution(new CompleteExecutionCommand(
                        execution.getId(), new BigDecimal("10.000"), token1, auth1
                ));
                completeSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // Exactly one must succeed
        assertThat(startSuccess.get() + completeSuccess.get()).isEqualTo(1);

        OperationExecution executionInDb = operationExecutionRepository.findById(execution.getId()).orElseThrow();
        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        boolean hasActiveDowntime = downtimeEventRepository.existsActiveByExecutionId(execution.getId());

        if (startSuccess.get() == 1) {
            assertThat(executionInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
            assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
            assertThat(hasActiveDowntime).isTrue();
        } else {
            assertThat(executionInDb.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
            assertThat(hasActiveDowntime).isFalse();
        }

        // Invariant: Never COMPLETED + active downtime
        assertThat(executionInDb.getStatus() == OperationExecutionStatus.COMPLETED && hasActiveDowntime).isFalse();
    }

    @Test
    @DisplayName("START vs COMPLETE: complete is rejected when downtime is active (Case A)")
    void startWins_completeRejectedWithResourceBusy() {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime active", token1, auth1
        ));

        assertThatThrownBy(() -> executionService.completeExecution(new CompleteExecutionCommand(
                execution.getId(), new BigDecimal("10.000"), token1, auth1
        )))
                .isInstanceOf(ResourceBusyException.class)
                .hasMessageContaining("parada activa");

        OperationExecution executionInDb = operationExecutionRepository.findById(execution.getId()).orElseThrow();
        assertThat(executionInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
    }

    @Test
    @DisplayName("START vs COMPLETE: start is rejected when execution is completed (Case B)")
    void completeWins_startRejectedWithInvalidExecutionState() {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        executionService.completeExecution(new CompleteExecutionCommand(
                execution.getId(), new BigDecimal("10.000"), token1, auth1
        ));

        assertThatThrownBy(() -> downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Late start", token1, auth1
        )))
                .isInstanceOf(InvalidExecutionStateException.class)
                .hasMessageContaining("expected: IN_PROGRESS");

        assertThat(downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(execution.getId())).isEmpty();
        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
    }

    // =========================================================================
    // 7. END vs COMPLETE (Same Execution)
    // =========================================================================
    @Test
    @DisplayName("END vs COMPLETE concurrent race: safe resolution without deadlocks or inconsistent states")
    void endVsComplete_sameExecution_concurrentRace() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        DowntimeEvent event = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Pre-existing downtime", token1, auth1
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger endSuccess = new AtomicInteger(0);
        AtomicInteger completeSuccess = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.endDowntime(new EndDowntimeCommand(event.getId(), token1, auth1));
                endSuccess.incrementAndGet();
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
                        execution.getId(), new BigDecimal("10.000"), token1, auth1
                ));
                completeSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // At least END should succeed; if END gets root lock first, COMPLETE may also succeed.
        // If COMPLETE gets root lock first, COMPLETE fails (active downtime) and END succeeds.
        assertThat(endSuccess.get()).isEqualTo(1);

        DowntimeEvent eventInDb = downtimeEventRepository.findById(event.getId()).orElseThrow();
        assertThat(eventInDb.isActive()).isFalse();

        OperationExecution execInDb = operationExecutionRepository.findById(execution.getId()).orElseThrow();
        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();

        if (completeSuccess.get() == 1) {
            assertThat(execInDb.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
        } else {
            assertThat(execInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
            assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
        }

        // Invariant: Never COMPLETED with active downtime
        assertThat(execInDb.getStatus() == OperationExecutionStatus.COMPLETED && downtimeEventRepository.existsActiveByExecutionId(execution.getId())).isFalse();
        // Invariant: Machine is never DETENIDA after successful END
        assertThat(machineInDb.getOperationalStatus()).isNotEqualTo(OperationalStatus.DETENIDA);
    }

    // =========================================================================
    // 8. END vs END (Same Active Downtime)
    // =========================================================================
    @Test
    @DisplayName("END vs END on same downtime: exactly 1 succeeds, 1 rejected with NoActiveDowntimeException, machine EN_PRODUCCION")
    void endVsEnd_sameDowntime_exactlyOneSucceeds() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        DowntimeEvent event = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime to close", token1, auth1
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicReference<Throwable> failureReason = new AtomicReference<>();

        Runnable endTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.endDowntime(new EndDowntimeCommand(event.getId(), token1, auth1));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
                failureReason.set(e);
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(endTask);
        executor.submit(endTask);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);
        assertThat(failureReason.get()).isInstanceOf(NoActiveDowntimeException.class);

        DowntimeEvent eventInDb = downtimeEventRepository.findById(event.getId()).orElseThrow();
        assertThat(eventInDb.isActive()).isFalse();
        assertThat(eventInDb.getEndedAt()).isNotNull();
        assertThat(eventInDb.getEndedByUser().getId()).isEqualTo(user1.getId());
        assertThat(eventInDb.getDurationSeconds()).isNotNull();

        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
    }

    // =========================================================================
    // 9. START vs MACHINE TRANSFER
    // =========================================================================
    @Test
    @DisplayName("START vs Machine Transfer: transfer rejected by ActiveExecutionResourceGuard, machine stays in workstation")
    void startVsMachineTransfer_transferRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger transferSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> transferError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        execution.getId(), activeReason.getId(), "Downtime during transfer", token1, auth1
                ));
                startSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        var impact = machineService.getTransferImpact(auth1, machine1.getId(), workstation2.getId());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        workstation2.getId(),
                        "Transfer concurrent",
                        impact.expectUnassigned(),
                        impact.expectedAssignmentId(),
                        impact.impactDigest()
                ));
                transferSuccess.incrementAndGet();
            } catch (Exception e) {
                transferError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(startSuccess.get()).isEqualTo(1);
        assertThat(transferSuccess.get()).isEqualTo(0);
        assertThat(transferError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        // Verify machine assignment is unchanged
        MachineAssignment currentAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(currentAssignment.getWorkstation().getId()).isEqualTo(workstation1.getId());

        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
    }

    // =========================================================================
    // 10. END vs MACHINE TRANSFER
    // =========================================================================
    @Test
    @DisplayName("END vs Machine Transfer: transfer rejected while execution is IN_PROGRESS, END completes normally")
    void endVsMachineTransfer_transferRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        DowntimeEvent event = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime before transfer", token1, auth1
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger endSuccess = new AtomicInteger(0);
        AtomicInteger transferSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> transferError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.endDowntime(new EndDowntimeCommand(event.getId(), token1, auth1));
                endSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        var impact = machineService.getTransferImpact(auth1, machine1.getId(), workstation2.getId());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                machineService.transferMachine(auth1, machine1.getId(), new TransferMachineRequest(
                        workstation2.getId(),
                        "Transfer concurrent",
                        impact.expectUnassigned(),
                        impact.expectedAssignmentId(),
                        impact.impactDigest()
                ));
                transferSuccess.incrementAndGet();
            } catch (Exception e) {
                transferError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(endSuccess.get()).isEqualTo(1);
        assertThat(transferSuccess.get()).isEqualTo(0);
        assertThat(transferError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        MachineAssignment currentAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machine1.getId()).orElseThrow();
        assertThat(currentAssignment.getWorkstation().getId()).isEqualTo(workstation1.getId());

        Machine machineInDb = machineRepository.findById(machine1.getId()).orElseThrow();
        assertThat(machineInDb.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
    }

    // =========================================================================
    // 11. START vs DEVICE ASSIGN
    // =========================================================================
    @Test
    @DisplayName("START vs Device Assign: reassignment rejected while execution is active, START succeeds")
    void startVsDeviceAssign_assignRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger assignSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> assignError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        execution.getId(), activeReason.getId(), "Downtime during assign", token1, auth1
                ));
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
                deviceService.assignWorkstation(auth1, device1.getId(), new AssignWorkstationRequest(
                        workstation2.getId(), "Reassign concurrent"
                ));
                assignSuccess.incrementAndGet();
            } catch (Exception e) {
                assignError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(startSuccess.get()).isEqualTo(1);
        assertThat(assignSuccess.get()).isEqualTo(0);
        assertThat(assignError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        DeviceAssignment currentAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(device1.getId()).orElseThrow();
        assertThat(currentAssignment.getWorkstation().getId()).isEqualTo(workstation1.getId());
    }

    // =========================================================================
    // 12. END vs DEVICE ASSIGN
    // =========================================================================
    @Test
    @DisplayName("END vs Device Assign: reassignment rejected while execution is active, END succeeds")
    void endVsDeviceAssign_assignRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        DowntimeEvent event = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime before assign", token1, auth1
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger endSuccess = new AtomicInteger(0);
        AtomicInteger assignSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> assignError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.endDowntime(new EndDowntimeCommand(event.getId(), token1, auth1));
                endSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                deviceService.assignWorkstation(auth1, device1.getId(), new AssignWorkstationRequest(
                        workstation2.getId(), "Reassign concurrent"
                ));
                assignSuccess.incrementAndGet();
            } catch (Exception e) {
                assignError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(endSuccess.get()).isEqualTo(1);
        assertThat(assignSuccess.get()).isEqualTo(0);
        assertThat(assignError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        DeviceAssignment currentAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(device1.getId()).orElseThrow();
        assertThat(currentAssignment.getWorkstation().getId()).isEqualTo(workstation1.getId());
    }

    // =========================================================================
    // 13. START vs TOKEN REVOKE
    // =========================================================================
    @Test
    @DisplayName("START vs Token Revoke: revoking token rejected while execution active, START succeeds")
    void startVsTokenRevoke_revokeRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger revokeSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> revokeError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        execution.getId(), activeReason.getId(), "Downtime during revoke", token1, auth1
                ));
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
                deviceTokenService.revokeToken(device1.getId());
                revokeSuccess.incrementAndGet();
            } catch (Exception e) {
                revokeError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(startSuccess.get()).isEqualTo(1);
        assertThat(revokeSuccess.get()).isEqualTo(0);
        assertThat(revokeError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        Device deviceInDb = deviceRepository.findById(device1.getId()).orElseThrow();
        assertThat(deviceInDb.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
    }

    // =========================================================================
    // 14. END vs TOKEN REVOKE
    // =========================================================================
    @Test
    @DisplayName("END vs Token Revoke: revoking token rejected while execution active, END succeeds")
    void endVsTokenRevoke_revokeRejected() throws Exception {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        DowntimeEvent event = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime before revoke", token1, auth1
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger endSuccess = new AtomicInteger(0);
        AtomicInteger revokeSuccess = new AtomicInteger(0);
        AtomicReference<Throwable> revokeError = new AtomicReference<>();

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.endDowntime(new EndDowntimeCommand(event.getId(), token1, auth1));
                endSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                deviceTokenService.revokeToken(device1.getId());
                revokeSuccess.incrementAndGet();
            } catch (Exception e) {
                revokeError.set(e);
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(endSuccess.get()).isEqualTo(1);
        assertThat(revokeSuccess.get()).isEqualTo(0);
        assertThat(revokeError.get()).isInstanceOf(ResourceInActiveExecutionException.class);

        Device deviceInDb = deviceRepository.findById(device1.getId()).orElseThrow();
        assertThat(deviceInDb.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
    }

    // =========================================================================
    // 15. ROTATE & PROVISION TOKEN RACES
    // =========================================================================
    @Test
    @DisplayName("Token Rotate and Provision: rejected with ResourceInActiveExecutionException while execution is active")
    void rotateAndProvision_rejectedDuringExecution() {
        OperationExecution execution = startNewExecution(workstation1, token1, user1, auth1);
        downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Downtime active", token1, auth1
        ));

        // Rotate token must be rejected
        assertThatThrownBy(() -> deviceTokenService.rotateToken(device1.getId()))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");

        // Provision token on device in active execution must also be rejected
        assertThatThrownBy(() -> deviceTokenService.provisionToken(device1.getId()))
                .isInstanceOf(ResourceInActiveExecutionException.class)
                .hasMessageContaining("active execution");
    }

    // =========================================================================
    // 16. DIFFERENT EXECUTIONS (Control Test)
    // =========================================================================
    @Test
    @DisplayName("Different Executions: concurrent START on different executions both succeed without cross-interference")
    void differentExecutions_concurrentStart_bothSucceed() throws Exception {
        OperationExecution exec1 = startNewExecution(workstation1, token1, user1, auth1);
        OperationExecution exec2 = startNewExecution(workstation2, token2, user2, auth2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        exec1.getId(), activeReason.getId(), "Start Exec 1", token1, auth1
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
                downtimeService.startDowntime(new StartDowntimeCommand(
                        exec2.getId(), activeReason.getId(), "Start Exec 2", token2, auth2
                ));
                successCount.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(2);

        Machine m1 = machineRepository.findById(machine1.getId()).orElseThrow();
        Machine m2 = machineRepository.findById(machine2.getId()).orElseThrow();
        assertThat(m1.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
        assertThat(m2.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);

        assertThat(downtimeEventRepository.existsActiveByExecutionId(exec1.getId())).isTrue();
        assertThat(downtimeEventRepository.existsActiveByExecutionId(exec2.getId())).isTrue();
    }

    // =========================================================================
    // 17. MACHINE-LESS CONCURRENCY
    // =========================================================================
    @Test
    @DisplayName("Machine-less execution: START vs START preserves all invariants without machine lock")
    void machineLess_startVsStart_exactlyOneSucceeds() throws Exception {
        OperationExecution manualExec = startNewExecution(workstationManual, tokenManual, user1, auth1);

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
                downtimeService.startDowntime(new StartDowntimeCommand(
                        manualExec.getId(), activeReason.getId(), "Manual Start", tokenManual, auth1
                ));
                successCount.incrementAndGet();
            } catch (Exception ignored) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(startTask);
        executor.submit(startTask);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        List<DowntimeEvent> events = downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(manualExec.getId());
        assertThat(events).hasSize(1);
        assertThat(events.get(0).isActive()).isTrue();

        OperationExecution execInDb = operationExecutionRepository.findById(manualExec.getId()).orElseThrow();
        assertThat(execInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
        assertThat(execInDb.getMachine()).isNull();
    }

    @Test
    @DisplayName("Machine-less execution: START vs COMPLETE serializes safely without machine lock")
    void machineLess_startVsComplete_serializesSafely() throws Exception {
        OperationExecution manualExec = startNewExecution(workstationManual, tokenManual, user1, auth1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger startSuccess = new AtomicInteger(0);
        AtomicInteger completeSuccess = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                downtimeService.startDowntime(new StartDowntimeCommand(
                        manualExec.getId(), activeReason.getId(), "Manual Start", tokenManual, auth1
                ));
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
                executionService.completeExecution(new CompleteExecutionCommand(
                        manualExec.getId(), new BigDecimal("10.000"), tokenManual, auth1
                ));
                completeSuccess.incrementAndGet();
            } catch (Exception ignored) {
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(startSuccess.get() + completeSuccess.get()).isEqualTo(1);

        OperationExecution execInDb = operationExecutionRepository.findById(manualExec.getId()).orElseThrow();
        boolean hasActiveDowntime = downtimeEventRepository.existsActiveByExecutionId(manualExec.getId());

        if (startSuccess.get() == 1) {
            assertThat(execInDb.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
            assertThat(hasActiveDowntime).isTrue();
        } else {
            assertThat(execInDb.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(hasActiveDowntime).isFalse();
        }
    }
}
