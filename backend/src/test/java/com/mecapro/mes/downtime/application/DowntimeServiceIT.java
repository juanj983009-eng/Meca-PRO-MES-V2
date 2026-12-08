package com.mecapro.mes.downtime.application;

import com.mecapro.mes.downtime.application.dto.EndDowntimeCommand;
import com.mecapro.mes.downtime.application.dto.StartDowntimeCommand;
import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.downtime.domain.exception.ActiveDowntimeAlreadyExistsException;
import com.mecapro.mes.downtime.domain.exception.DowntimeReasonNotActiveException;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.application.ExecutionService;
import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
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
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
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
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@DisplayName("Downtime Application Lifecycle Integration Tests (PostgreSQL)")
class DowntimeServiceIT extends PostgresContainerBase {

    @Autowired private EntityManager entityManager;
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
    @Autowired private Clock clock;

    private Company company;
    private Item item;
    private Plant plant;
    private Area area;
    private Workstation workstationWithMachine;
    private Workstation workstationManual;
    private Machine machine;
    private Device deviceWithMachine;
    private String tokenWithMachine;
    private Device deviceManual;
    private String tokenManual;
    private Shift shift;
    private Worker worker;
    private User user;
    private Authentication auth;
    private DowntimeReason activeReason;
    private DowntimeReason inactiveReason;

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

        workstationWithMachine = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS1-" + suffix, "Torno Haas " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        workstationManual = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "Banco Acabado " + suffix,
                WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, now, now
        ));

        machine = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH-" + suffix, "Torno ST20", "CNC", "Haas", "ST-20",
                "SN-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine, workstationWithMachine, "Asignación inicial", "admin", now
        ));

        deviceWithMachine = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB1-" + suffix, "Tablet 1 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse prov1 = deviceTokenService.provisionToken(deviceWithMachine.getId());
        tokenWithMachine = prov1.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                deviceWithMachine, workstationWithMachine, "Asignación inicial", "admin", now
        ));

        deviceManual = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB2-" + suffix, "Tablet 2 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));
        DeviceProvisionResponse prov2 = deviceTokenService.provisionToken(deviceManual.getId());
        tokenManual = prov2.deviceToken();
        deviceAssignmentRepository.save(DeviceAssignment.create(
                deviceManual, workstationManual, "Asignación inicial", "admin", now
        ));

        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-" + suffix, "Carlos", "Mendoza", "12345678", true, now, now
        ));

        user = userRepository.save(new User(
                UUID.randomUUID(), company, worker, "user." + suffix, "hash", UserStatus.ACTIVE, now, now
        ));

        AppUserDetails userDetails = new AppUserDetails(
                user.getId(), user.getUsername(), "pass", true, "Carlos Mendoza",
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR", "PARADA_INICIAR", "PARADA_FINALIZAR"),
                List.of(new UserScopeDto(UUID.randomUUID(), ScopeType.PLANT, company.getId(), plant.getId(), null)),
                Collections.emptyList()
        );
        auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

        activeReason = downtimeReasonRepository.save(new DowntimeReason(
                UUID.randomUUID(), "REASON-ACT-" + suffix, "Falla de herramienta " + suffix,
                DowntimeCategory.TECNICA, false, true, now
        ));

        inactiveReason = downtimeReasonRepository.save(new DowntimeReason(
                UUID.randomUUID(), "REASON-INACT-" + suffix, "Motivo obsoleto " + suffix,
                DowntimeCategory.OPERACIONAL, false, false, now
        ));

        entityManager.flush();
    }

    private OperationExecution startNewExecution(Workstation ws, String token) {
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
                "Torneado " + suffix, 60, OperationStatus.SCHEDULED, user, now, now
        ));

        OperationSchedule schedule = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), op, ws, shift, null,
                scheduledDate, 1, user, now, now, now
        ));

        entityManager.flush();

        return executionService.startExecution(new StartExecutionCommand(schedule.getId(), token, auth));
    }

    @Test
    @DisplayName("startDowntime with machine: transitions machine from EN_PRODUCCION to DETENIDA and creates active event")
    void startDowntime_withMachine_transitionsMachineToDetenida() {
        OperationExecution execution = startNewExecution(workstationWithMachine, tokenWithMachine);
        entityManager.flush();

        Machine mBefore = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(mBefore.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);

        StartDowntimeCommand cmd = new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Parada por desgaste de cuchilla", tokenWithMachine, auth
        );
        DowntimeEvent event = downtimeService.startDowntime(cmd);
        entityManager.flush();

        assertThat(event).isNotNull();
        assertThat(event.getId()).isNotNull();
        assertThat(event.getOperationExecution().getId()).isEqualTo(execution.getId());
        assertThat(event.getReason().getId()).isEqualTo(activeReason.getId());
        assertThat(event.getNote()).isEqualTo("Parada por desgaste de cuchilla");
        assertThat(event.getStartedByUser().getId()).isEqualTo(user.getId());
        assertThat(event.getStartedAt()).isNotNull();
        assertThat(event.getEndedAt()).isNull();
        assertThat(event.getDurationSeconds()).isNull();
        assertThat(event.isActive()).isTrue();

        Machine mAfter = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(mAfter.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
    }

    @Test
    @DisplayName("endDowntime with machine: transitions machine from DETENIDA to EN_PRODUCCION and closes event")
    void endDowntime_withMachine_transitionsMachineToEnProduccion() {
        OperationExecution execution = startNewExecution(workstationWithMachine, tokenWithMachine);
        StartDowntimeCommand startCmd = new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Parada de prueba", tokenWithMachine, auth
        );
        DowntimeEvent startedEvent = downtimeService.startDowntime(startCmd);
        entityManager.flush();

        Machine mDuring = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(mDuring.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);

        EndDowntimeCommand endCmd = new EndDowntimeCommand(startedEvent.getId(), tokenWithMachine, auth);
        DowntimeEvent endedEvent = downtimeService.endDowntime(endCmd);
        entityManager.flush();

        assertThat(endedEvent).isNotNull();
        assertThat(endedEvent.getEndedAt()).isNotNull();
        assertThat(endedEvent.getEndedByUser().getId()).isEqualTo(user.getId());
        assertThat(endedEvent.getDurationSeconds()).isNotNull().isGreaterThanOrEqualTo(0L);
        assertThat(endedEvent.isActive()).isFalse();

        Machine mAfter = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(mAfter.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
    }

    @Test
    @DisplayName("start and end downtime without machine succeeds without altering machine repository")
    void downtimeLifecycle_withoutMachine_succeeds() {
        OperationExecution execution = startNewExecution(workstationManual, tokenManual);
        entityManager.flush();

        StartDowntimeCommand startCmd = new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Puesto manual en pausa", tokenManual, auth
        );
        DowntimeEvent startedEvent = downtimeService.startDowntime(startCmd);
        entityManager.flush();

        assertThat(startedEvent.isActive()).isTrue();
        assertThat(startedEvent.getOperationExecution().getMachine()).isNull();

        EndDowntimeCommand endCmd = new EndDowntimeCommand(startedEvent.getId(), tokenManual, auth);
        DowntimeEvent endedEvent = downtimeService.endDowntime(endCmd);
        entityManager.flush();

        assertThat(endedEvent.isActive()).isFalse();
        assertThat(endedEvent.getDurationSeconds()).isNotNull().isGreaterThanOrEqualTo(0L);
    }

    @Test
    @DisplayName("multiple sequential downtimes cycle machine EN_PRODUCCION -> DETENIDA -> EN_PRODUCCION -> DETENIDA -> EN_PRODUCCION")
    void multipleSequentialDowntimes_cycleMachineCorrectly() {
        OperationExecution execution = startNewExecution(workstationWithMachine, tokenWithMachine);

        // DT 1
        DowntimeEvent dt1 = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Parada 1", tokenWithMachine, auth
        ));
        entityManager.flush();
        assertThat(machineRepository.findById(machine.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.DETENIDA);

        downtimeService.endDowntime(new EndDowntimeCommand(dt1.getId(), tokenWithMachine, auth));
        entityManager.flush();
        assertThat(machineRepository.findById(machine.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.EN_PRODUCCION);

        // DT 2
        DowntimeEvent dt2 = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Parada 2", tokenWithMachine, auth
        ));
        entityManager.flush();
        assertThat(machineRepository.findById(machine.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.DETENIDA);

        downtimeService.endDowntime(new EndDowntimeCommand(dt2.getId(), tokenWithMachine, auth));
        entityManager.flush();
        assertThat(machineRepository.findById(machine.getId()).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.EN_PRODUCCION);

        List<DowntimeEvent> events = downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(execution.getId());
        assertThat(events).hasSize(2);
        assertThat(events).allMatch(DowntimeEvent::isClosed);
    }

    @Test
    @DisplayName("completeExecution is blocked while downtime is active, and succeeds after downtime is ended")
    void completeExecution_blockedWhenDowntimeActive_andSucceedsAfterEnd() {
        OperationExecution execution = startNewExecution(workstationWithMachine, tokenWithMachine);

        DowntimeEvent dt = downtimeService.startDowntime(new StartDowntimeCommand(
                execution.getId(), activeReason.getId(), "Bloqueante", tokenWithMachine, auth
        ));
        entityManager.flush();

        CompleteExecutionCommand completeCmd = new CompleteExecutionCommand(
                execution.getId(), new BigDecimal("10.000"), tokenWithMachine, auth
        );

        assertThatThrownBy(() -> executionService.completeExecution(completeCmd))
                .isInstanceOf(ResourceBusyException.class)
                .hasMessageContaining("parada activa");

        // End the downtime
        downtimeService.endDowntime(new EndDowntimeCommand(dt.getId(), tokenWithMachine, auth));
        entityManager.flush();

        // Now completeExecution succeeds
        OperationExecution completed = executionService.completeExecution(completeCmd);
        entityManager.flush();

        assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
        Machine mAfterComplete = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(mAfterComplete.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
    }

    @Test
    @DisplayName("startDowntime with inactive reason throws DowntimeReasonNotActiveException and leaves machine in EN_PRODUCCION")
    void startDowntime_inactiveReason_throwsConflictAndDoesNotMutateMachine() {
        OperationExecution execution = startNewExecution(workstationWithMachine, tokenWithMachine);

        StartDowntimeCommand cmd = new StartDowntimeCommand(
                execution.getId(), inactiveReason.getId(), "Motivo inactivo", tokenWithMachine, auth
        );

        assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                .isInstanceOf(DowntimeReasonNotActiveException.class);

        Machine m = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(m.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
    }
}
