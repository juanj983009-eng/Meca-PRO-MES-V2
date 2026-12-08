package com.mecapro.mes.execution.infrastructure;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("Task 3 - Operation Execution Repository Integration Test")
class OperationExecutionRepositoryIT extends PostgresContainerBase {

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

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstation1;
    private Workstation workstation2;
    private Shift shift;
    private Machine machine1;
    private Device device1;
    private Worker worker1;
    private User user1;
    private WorkOrder workOrder;
    private Hp hp;
    private Operation operation1;
    private Operation operation2;
    private OperationSchedule schedule1;
    private OperationSchedule schedule2;

    @BeforeEach
    void setUpTestData() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Empresa " + suffix, "TAX-" + suffix, true, now, now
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
                UUID.randomUUID(), area, "WS1-" + suffix, "Estación Torno " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "Estación Banco " + suffix,
                WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, now, now
        ));

        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-" + suffix, "Turno Mañana " + suffix,
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MAQ-" + suffix, "Haas ST-20 " + suffix,
                "CNC", "Haas", "ST-20", "SN-" + suffix,
                OperationalStatus.OPERATIVA, true, now, now
        ));

        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-" + suffix, "Tablet " + suffix,
                DeviceType.TABLET, DeviceStatus.ACTIVE, "token_hash_" + suffix, now, now, now
        ));

        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "WRK-" + suffix, "Carlos", "Operario",
                "DOC-" + suffix, true, now, now
        ));

        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, worker1, "carlos." + suffix, "pwd_hash",
                UserStatus.ACTIVE, now, now
        ));

        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Exe " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        workOrder = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-" + suffix,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "REF-01", "OT Test",
                new BigDecimal("20.000"), "PIECE", now, LocalDate.now().plusDays(5),
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));

        hp = hpRepository.save(new Hp(
                UUID.randomUUID(), workOrder, "HP-" + suffix, 1,
                new BigDecimal("20.000"), "PIECE", HpPriority.NORMAL, HpStatus.PLANNED,
                "HP Test", user1, now, now
        ));

        operation1 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 10, "OP10-" + suffix, "MECANIZADO_CNC",
                "Torneado CNC", 30, OperationStatus.READY, user1, now, now
        ));

        operation2 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 20, "OP20-" + suffix, "ACABADO",
                "Acabado Banco", 20, OperationStatus.PENDING, user1, now, now
        ));

        schedule1 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift, null,
                LocalDate.now(), 1, user1, now, now, now
        ));

        schedule2 = operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation2, workstation2, shift, null,
                LocalDate.now(), 1, user1, now, now, now
        ));
    }

    @Test
    @DisplayName("L. JPA persiste todas las relaciones de OperationExecution correctamente")
    void persistsAndLoadsOperationExecutionWithAllRelations() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );

        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        OperationExecution loaded = operationExecutionRepository.findById(execId).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(execId);
        assertThat(loaded.getOperation().getId()).isEqualTo(operation1.getId());
        assertThat(loaded.getOperationSchedule().getId()).isEqualTo(schedule1.getId());
        assertThat(loaded.getWorkstation().getId()).isEqualTo(workstation1.getId());
        assertThat(loaded.getMachine()).isNotNull();
        assertThat(loaded.getMachine().getId()).isEqualTo(machine1.getId());
        assertThat(loaded.getDevice().getId()).isEqualTo(device1.getId());
        assertThat(loaded.getWorker().getId()).isEqualTo(worker1.getId());
        assertThat(loaded.getUser().getId()).isEqualTo(user1.getId());
        assertThat(loaded.getShift().getId()).isEqualTo(shift.getId());
        assertThat(loaded.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
        assertThat(loaded.getCompletedAt()).isNull();
        assertThat(loaded.getProcessedQty()).isNull();
        assertThat(loaded.getVersion()).isNotNull();
    }

    @Test
    @DisplayName("M. JPA machine nullable funciona correctamente (estación manual sin máquina CNC)")
    void persistsAndLoadsOperationExecutionWithNullableMachine() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation2, schedule2, workstation2, null,
                device1, worker1, user1, shift, startedAt
        );

        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        OperationExecution loaded = operationExecutionRepository.findById(execId).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(execId);
        assertThat(loaded.getMachine()).isNull();
        assertThat(loaded.getWorkstation().getId()).isEqualTo(workstation2.getId());
    }

    @Test
    @DisplayName("N. @Version presente y valida incremento al completar ejecución")
    void optimisticLockingVersionIncrementsOnComplete() {
        Instant startedAt = Instant.now().minus(1, ChronoUnit.HOURS);
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );

        operationExecutionRepository.saveAndFlush(execution);
        Long initialVersion = execution.getVersion();
        assertThat(initialVersion).isNotNull();

        Instant completedAt = Instant.now();
        execution.complete(new BigDecimal("20.000"), completedAt);

        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        OperationExecution completed = operationExecutionRepository.findById(execId).orElseThrow();
        assertThat(completed.getVersion()).isGreaterThan(initialVersion);
        assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
        assertThat(completed.getProcessedQty()).isEqualByComparingTo("20.000");
    }

    @Test
    @DisplayName("O. Repository recupera por operationScheduleId")
    void findByOperationScheduleIdRetrievesExecution() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        Optional<OperationExecution> found = operationExecutionRepository.findByOperationScheduleId(schedule1.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(execId);

        Optional<OperationExecution> notFound = operationExecutionRepository.findByOperationScheduleId(UUID.randomUUID());
        assertThat(notFound).isEmpty();
    }

    @Test
    @DisplayName("P. Repository recupera active por operationId")
    void findByOperationIdAndStatusRetrievesActiveExecution() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        Optional<OperationExecution> active = operationExecutionRepository.findActiveByOperationId(operation1.getId());
        assertThat(active).isPresent();
        assertThat(active.get().getId()).isEqualTo(execId);

        Optional<OperationExecution> completed = operationExecutionRepository.findByOperationIdAndStatus(
                operation1.getId(), OperationExecutionStatus.COMPLETED
        );
        assertThat(completed).isEmpty();
    }

    @Test
    @DisplayName("Q. Repository recupera active por workstationId")
    void findByWorkstationIdAndStatusRetrievesActiveExecution() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        Optional<OperationExecution> active = operationExecutionRepository.findActiveByWorkstationId(workstation1.getId());
        assertThat(active).isPresent();
        assertThat(active.get().getId()).isEqualTo(execId);

        Optional<OperationExecution> otherWs = operationExecutionRepository.findActiveByWorkstationId(workstation2.getId());
        assertThat(otherWs).isEmpty();
    }

    @Test
    @DisplayName("R. Repository recupera active por deviceId")
    void findByDeviceIdAndStatusRetrievesActiveExecution() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        Optional<OperationExecution> active = operationExecutionRepository.findActiveByDeviceId(device1.getId());
        assertThat(active).isPresent();
        assertThat(active.get().getId()).isEqualTo(execId);

        Optional<OperationExecution> otherDev = operationExecutionRepository.findActiveByDeviceId(UUID.randomUUID());
        assertThat(otherDev).isEmpty();
    }

    @Test
    @DisplayName("S & T. Exists active checks para machine, worker y device funcionan")
    void existsActiveChecksForMachineWorkerAndDevice() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        assertThat(operationExecutionRepository.existsActiveByMachineId(machine1.getId())).isTrue();
        assertThat(operationExecutionRepository.existsActiveByWorkerId(worker1.getId())).isTrue();
        assertThat(operationExecutionRepository.existsActiveByDeviceId(device1.getId())).isTrue();

        assertThat(operationExecutionRepository.existsActiveByMachineId(UUID.randomUUID())).isFalse();
        assertThat(operationExecutionRepository.existsActiveByWorkerId(UUID.randomUUID())).isFalse();
        assertThat(operationExecutionRepository.existsActiveByDeviceId(UUID.randomUUID())).isFalse();
    }

    @Test
    @DisplayName("findByIdForUpdate adquiere bloqueo pesimista y recupera ejecución")
    void findByIdForUpdateRetrievesExecution() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        Optional<OperationExecution> locked = operationExecutionRepository.findByIdForUpdate(execId);
        assertThat(locked).isPresent();
        assertThat(locked.get().getId()).isEqualTo(execId);
    }

    @Test
    @DisplayName("U. Relación histórica permanece apuntando a las mismas entidades fijadas en la ejecución")
    void historicalExecutionRetainsImmutableRelations() {
        Instant startedAt = Instant.now();
        UUID execId = UUID.randomUUID();

        OperationExecution execution = OperationExecution.start(
                execId, operation1, schedule1, workstation1, machine1,
                device1, worker1, user1, shift, startedAt
        );
        operationExecutionRepository.saveAndFlush(execution);
        entityManager.clear();

        OperationExecution reloaded = operationExecutionRepository.findById(execId).orElseThrow();
        assertThat(reloaded.getWorkstation().getId()).isEqualTo(workstation1.getId());
        assertThat(reloaded.getMachine().getId()).isEqualTo(machine1.getId());
        assertThat(reloaded.getDevice().getId()).isEqualTo(device1.getId());
        assertThat(reloaded.getWorker().getId()).isEqualTo(worker1.getId());
    }
}
