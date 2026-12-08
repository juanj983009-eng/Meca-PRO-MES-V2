package com.mecapro.mes.downtime.infrastructure;

import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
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
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("Task 3 - Downtime Domain Entities and Repositories Integration Test")
class DowntimeRepositoryIT extends PostgresContainerBase {

    @Autowired private EntityManager entityManager;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private DeviceRepository deviceRepository;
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
    @Autowired private Clock clock;

    private User user1;
    private User user2;
    private OperationExecution executionWithMachine;
    private OperationExecution executionManual;
    private DowntimeReason toolChangeReason;
    private DowntimeReason machineFailureReason;

    @BeforeEach
    void setUpTestData() {
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        LocalDate today = LocalDate.now(clock);
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        Company company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Empresa " + suffix, "TAX-" + suffix, true, now, now
        ));

        Plant plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta " + suffix, "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        Area area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area Mecanizado " + suffix,
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        Workstation workstationCnc = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS1-" + suffix, "Estación Torno " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        Workstation workstationManual = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "Estación Banco " + suffix,
                WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, now, now
        ));

        Shift shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana " + suffix,
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        Machine machine = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MAQ-" + suffix, "Haas ST-20 " + suffix,
                "CNC", "Haas", "ST-20", "SN-" + suffix,
                OperationalStatus.OPERATIVA, true, now, now
        ));

        Device device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB1-" + suffix, "Tablet 1 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, "token_hash_1_" + suffix, now, now, now
        ));

        Device device2 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB2-" + suffix, "Tablet 2 " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, "token_hash_2_" + suffix, now, now, now
        ));

        Worker worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "WRK1-" + suffix, "Carlos", "Operario",
                "DOC1-" + suffix, true, now, now
        ));

        Worker worker2 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "WRK2-" + suffix, "Ana", "Supervisora",
                "DOC2-" + suffix, true, now, now
        ));

        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, worker1, "carlos." + suffix, "pwd_hash",
                UserStatus.ACTIVE, now, now
        ));

        user2 = userRepository.save(new User(
                UUID.randomUUID(), company, worker2, "ana." + suffix, "pwd_hash",
                UserStatus.ACTIVE, now, now
        ));

        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item DT " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        WorkOrder workOrder = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-" + suffix,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "REF-01", "OT Test",
                new BigDecimal("20.000"), "PIECE", now, today.plusDays(5),
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));

        Hp hp = hpRepository.save(new Hp(
                UUID.randomUUID(), workOrder, "HP-" + suffix, 1,
                new BigDecimal("20.000"), "PIECE", HpPriority.NORMAL, HpStatus.PLANNED,
                "HP Test", user1, now, now
        ));

        Operation operation1 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 10, "OP10-" + suffix, "MECANIZADO_CNC",
                "Torneado CNC", 30, OperationStatus.READY, user1, now, now
        ));

        Operation operation2 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 20, "OP20-" + suffix, "ACABADO",
                "Acabado Banco", 20, OperationStatus.PENDING, user1, now, now
        ));

        OperationSchedule schedule1 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation1, workstationCnc, shift, null,
                today, 1, user1, now, now, now
        ));

        OperationSchedule schedule2 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation2, workstationManual, shift, null,
                today, 1, user1, now, now, now
        ));

        executionWithMachine = operationExecutionRepository.save(OperationExecution.start(
                UUID.randomUUID(), operation1, schedule1, workstationCnc, machine,
                device1, worker1, user1, shift, now
        ));

        executionManual = operationExecutionRepository.save(OperationExecution.start(
                UUID.randomUUID(), operation2, schedule2, workstationManual, null,
                device2, worker2, user2, shift, now
        ));

        toolChangeReason = downtimeReasonRepository.findByCode("CAMBIO_HERRAMIENTA_PROGRAMADO")
                .orElseThrow(() -> new IllegalStateException("Missing seeded reason CAMBIO_HERRAMIENTA_PROGRAMADO"));
        machineFailureReason = downtimeReasonRepository.findByCode("FALLA_MAQUINA")
                .orElseThrow(() -> new IllegalStateException("Missing seeded reason FALLA_MAQUINA"));
    }

    @Test
    @DisplayName("Seeded canonical reasons are present, active and correctly categorized")
    void seededReasonsArePresentAndActive() {
        List<DowntimeReason> reasons = downtimeReasonRepository.findAll();
        assertThat(reasons).hasSize(10);

        assertThat(toolChangeReason.getCategory()).isEqualTo(DowntimeCategory.OPERACIONAL);
        assertThat(toolChangeReason.isPlanned()).isTrue();
        assertThat(toolChangeReason.isActive()).isTrue();

        assertThat(machineFailureReason.getCategory()).isEqualTo(DowntimeCategory.TECNICA);
        assertThat(machineFailureReason.isPlanned()).isFalse();
        assertThat(machineFailureReason.isActive()).isTrue();
    }

    @Test
    @DisplayName("findAllByActiveTrueOrderByNameAsc returns reasons in alphabetical order")
    void findAllByActiveTrueOrderByNameAscReturnsAlphabetical() {
        List<DowntimeReason> reasons = downtimeReasonRepository.findAllByActiveTrueOrderByNameAsc();
        assertThat(reasons).hasSize(10);

        for (int i = 0; i < reasons.size() - 1; i++) {
            String nameA = reasons.get(i).getName();
            String nameB = reasons.get(i + 1).getName();
            assertThat(nameA.compareToIgnoreCase(nameB)).isLessThanOrEqualTo(0);
        }
    }

    @Test
    @DisplayName("Persists and loads active DowntimeEvent with all relations")
    void persistsAndLoadsActiveDowntimeEvent() {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        UUID eventId = UUID.randomUUID();

        DowntimeEvent event = DowntimeEvent.start(
                eventId, executionWithMachine, toolChangeReason, startedAt,
                "Cambio de insertos en herramienta 1", user1
        );

        downtimeEventRepository.saveAndFlush(event);
        entityManager.clear();

        DowntimeEvent loaded = downtimeEventRepository.findById(eventId).orElseThrow();
        assertThat(loaded.getId()).isEqualTo(eventId);
        assertThat(loaded.getOperationExecution().getId()).isEqualTo(executionWithMachine.getId());
        assertThat(loaded.getReason().getId()).isEqualTo(toolChangeReason.getId());
        assertThat(loaded.getStartedByUser().getId()).isEqualTo(user1.getId());
        assertThat(loaded.getStartedAt()).isEqualTo(startedAt);
        assertThat(loaded.getNote()).isEqualTo("Cambio de insertos en herramienta 1");
        assertThat(loaded.getEndedAt()).isNull();
        assertThat(loaded.getDurationSeconds()).isNull();
        assertThat(loaded.getEndedByUser()).isNull();
        assertThat(loaded.getVersion()).isNotNull();
        assertThat(loaded.isActive()).isTrue();
        assertThat(loaded.isClosed()).isFalse();
    }

    @Test
    @DisplayName("findActiveByExecutionId returns active event and empty when closed or none")
    void findActiveByExecutionIdLifecycle() {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        UUID eventId = UUID.randomUUID();

        DowntimeEvent event = DowntimeEvent.start(
                eventId, executionWithMachine, toolChangeReason, startedAt,
                "Parada de prueba", user1
        );
        downtimeEventRepository.saveAndFlush(event);
        entityManager.clear();

        Optional<DowntimeEvent> active = downtimeEventRepository.findActiveByExecutionId(executionWithMachine.getId());
        assertThat(active).isPresent();
        assertThat(active.get().getId()).isEqualTo(eventId);
        assertThat(downtimeEventRepository.existsActiveByExecutionId(executionWithMachine.getId())).isTrue();

        // When ended, it is no longer active
        DowntimeEvent toClose = active.get();
        Instant endedAt = startedAt.plusSeconds(180);
        toClose.end(endedAt, user2);
        downtimeEventRepository.saveAndFlush(toClose);
        entityManager.clear();

        Optional<DowntimeEvent> afterClose = downtimeEventRepository.findActiveByExecutionId(executionWithMachine.getId());
        assertThat(afterClose).isEmpty();
        assertThat(downtimeEventRepository.existsActiveByExecutionId(executionWithMachine.getId())).isFalse();

        // Non-existent execution returns empty
        assertThat(downtimeEventRepository.findActiveByExecutionId(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("History query returns all events ordered by startedAt ASC")
    void historyQueryOrdersByStartedAtAsc() {
        Instant t0 = Instant.now(clock).minusSeconds(3600).truncatedTo(ChronoUnit.MICROS);
        Instant t1 = t0.plusSeconds(300);
        Instant t2 = t0.plusSeconds(1000);
        Instant t3 = t2.plusSeconds(500);

        DowntimeEvent event1 = DowntimeEvent.start(
                UUID.randomUUID(), executionWithMachine, toolChangeReason, t0, "Parada 1", user1
        );
        event1.end(t1, user1);
        downtimeEventRepository.saveAndFlush(event1);

        DowntimeEvent event2 = DowntimeEvent.start(
                UUID.randomUUID(), executionWithMachine, machineFailureReason, t2, "Parada 2", user1
        );
        event2.end(t3, user2);
        downtimeEventRepository.saveAndFlush(event2);
        entityManager.clear();

        List<DowntimeEvent> history = downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(
                executionWithMachine.getId()
        );
        assertThat(history).hasSize(2);
        assertThat(history.get(0).getId()).isEqualTo(event1.getId());
        assertThat(history.get(1).getId()).isEqualTo(event2.getId());
        assertThat(history.get(0).getDurationSeconds()).isEqualTo(300L);
        assertThat(history.get(1).getDurationSeconds()).isEqualTo(500L);
    }

    @Test
    @DisplayName("Optimistic locking version increments upon event close")
    void optimisticLockingVersionIncrementsOnClose() {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        UUID eventId = UUID.randomUUID();

        DowntimeEvent event = DowntimeEvent.start(
                eventId, executionWithMachine, toolChangeReason, startedAt, "Nota", user1
        );
        downtimeEventRepository.saveAndFlush(event);
        Long v1 = event.getVersion();
        assertThat(v1).isNotNull();

        event.end(startedAt.plusSeconds(120), user1);
        downtimeEventRepository.saveAndFlush(event);
        entityManager.clear();

        DowntimeEvent reloaded = downtimeEventRepository.findById(eventId).orElseThrow();
        assertThat(reloaded.getVersion()).isGreaterThan(v1);
        assertThat(reloaded.getDurationSeconds()).isEqualTo(120L);
    }

    @Test
    @DisplayName("Pessimistic lock methods acquire locks successfully")
    void pessimisticLockMethodsWork() {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        UUID eventId = UUID.randomUUID();

        DowntimeEvent event = DowntimeEvent.start(
                eventId, executionWithMachine, toolChangeReason, startedAt, "Nota", user1
        );
        downtimeEventRepository.saveAndFlush(event);
        entityManager.clear();

        Optional<DowntimeEvent> lockedById = downtimeEventRepository.findByIdForUpdate(eventId);
        assertThat(lockedById).isPresent();
        assertThat(lockedById.get().getId()).isEqualTo(eventId);

        Optional<DowntimeEvent> lockedByExec = downtimeEventRepository.findActiveByExecutionIdForUpdate(
                executionWithMachine.getId()
        );
        assertThat(lockedByExec).isPresent();
        assertThat(lockedByExec.get().getId()).isEqualTo(eventId);
    }

    @Test
    @DisplayName("Downtime operates identically on execution without machine (manual workstation)")
    void worksForExecutionWithoutMachine() {
        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        UUID eventId = UUID.randomUUID();

        DowntimeEvent event = DowntimeEvent.start(
                eventId, executionManual, toolChangeReason, startedAt, "Pausa en puesto manual", user1
        );
        downtimeEventRepository.saveAndFlush(event);
        entityManager.clear();

        Optional<DowntimeEvent> loaded = downtimeEventRepository.findActiveByExecutionId(executionManual.getId());
        assertThat(loaded).isPresent();
        assertThat(loaded.get().getOperationExecution().getMachine()).isNull();

        loaded.get().end(startedAt.plusSeconds(60), user1);
        downtimeEventRepository.saveAndFlush(loaded.get());
        entityManager.clear();

        List<DowntimeEvent> history = downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(
                executionManual.getId()
        );
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getDurationSeconds()).isEqualTo(60L);
    }
}
