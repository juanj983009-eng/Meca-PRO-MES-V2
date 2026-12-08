package com.mecapro.mes.planning.infrastructure;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.UserRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("Task 3 - Operation Schedule Repository Integration Test")
class OperationScheduleRepositoryIT extends PostgresContainerBase {

    @Autowired private EntityManager entityManager;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstation1;
    private Workstation workstation2;
    private Shift shift1;
    private Shift shift2;
    private User user1;
    private User user2;
    private Hp hp;
    private Operation operation1;
    private Operation operation2;
    private Operation operation3;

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
                UUID.randomUUID(), area, "WS1-" + suffix, "Estacion 1 " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS2-" + suffix, "Estacion 2 " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        shift1 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH1-" + suffix, "Turno Manana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        shift2 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH2-" + suffix, "Turno Tarde",
                LocalTime.of(14, 0), LocalTime.of(22, 0), true, now
        ));

        user1 = userRepository.save(new User(
                UUID.randomUUID(), company, null, "supervisor." + suffix, "pwd_hash",
                UserStatus.ACTIVE, now, now
        ));

        user2 = userRepository.save(new User(
                UUID.randomUUID(), company, null, "planner." + suffix, "pwd_hash",
                UserStatus.ACTIVE, now, now
        ));

        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Sched " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        WorkOrder workOrder = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-" + suffix,
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Orden de Fabricacion",
                new BigDecimal("50.000"), "PIECE", now, null,
                WorkOrderStatus.CONFIRMED, user1, now, now
        ));

        hp = hpRepository.save(new Hp(
                UUID.randomUUID(), workOrder, "HP-" + suffix, 1,
                new BigDecimal("50.000"), "PIECE", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote Principal", user1, now, now
        ));

        operation1 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 1, "OP-01-" + suffix, "CORTE", "Corte en sierra",
                30, OperationStatus.READY, user1, now, now
        ));

        operation2 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 2, "OP-02-" + suffix, "TORNEADO", "Torneado CNC",
                60, OperationStatus.READY, user1, now, now
        ));

        operation3 = operationRepository.save(new Operation(
                UUID.randomUUID(), hp, 3, "OP-03-" + suffix, "FRESADO", "Fresado CNC",
                90, OperationStatus.READY, user1, now, now
        ));

        entityManager.flush();
    }

    @Test
    @DisplayName("1. Persist/read schedule SCHEDULED valido")
    void testPersistAndReadScheduled() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );

        operationScheduleRepository.saveAndFlush(schedule);
        entityManager.clear();

        Optional<OperationSchedule> found = operationScheduleRepository.findById(schedule.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getScheduledDate()).isEqualTo(date);
        assertThat(found.get().getQueuePosition()).isEqualTo(1);
        assertThat(found.get().getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(found.get().getScheduledAt()).isNotNull();
        assertThat(found.get().getCreatedAt()).isNotNull();
        assertThat(found.get().getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("2. Enum mapea correctamente (SCHEDULED, RESCHEDULED, CANCELLED)")
    void testEnumMapping() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        // SCHEDULED
        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(s1);

        // RESCHEDULED
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 2,
                user1, now, now, now
        );
        s2.markRescheduled(user2, now.plusSeconds(60), "Cambio de turno", now.plusSeconds(60));
        operationScheduleRepository.saveAndFlush(s2);

        // CANCELLED
        OperationSchedule s3 = new OperationSchedule(
                UUID.randomUUID(), operation3, workstation1, shift1, null, date, 3,
                user1, now, now, now
        );
        s3.markCancelled(user2, now.plusSeconds(120), "Cancelado por cliente", now.plusSeconds(120));
        operationScheduleRepository.saveAndFlush(s3);

        entityManager.clear();

        assertThat(operationScheduleRepository.findById(s1.getId()).orElseThrow().getStatus())
                .isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(operationScheduleRepository.findById(s2.getId()).orElseThrow().getStatus())
                .isEqualTo(OperationScheduleStatus.RESCHEDULED);
        assertThat(operationScheduleRepository.findById(s3.getId()).orElseThrow().getStatus())
                .isEqualTo(OperationScheduleStatus.CANCELLED);
    }

    @Test
    @DisplayName("3. Relaciones Operation/Workstation/Shift/User se resuelven")
    void testRelationshipsResolved() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(schedule);
        entityManager.clear();

        OperationSchedule found = operationScheduleRepository.findById(schedule.getId()).orElseThrow();
        assertThat(found.getOperation().getId()).isEqualTo(operation1.getId());
        assertThat(found.getOperation().getCode()).isEqualTo(operation1.getCode());
        assertThat(found.getWorkstation().getId()).isEqualTo(workstation1.getId());
        assertThat(found.getWorkstation().getName()).isEqualTo(workstation1.getName());
        assertThat(found.getShift().getId()).isEqualTo(shift1.getId());
        assertThat(found.getShift().getName()).isEqualTo(shift1.getName());
        assertThat(found.getScheduledBy().getId()).isEqualTo(user1.getId());
        assertThat(found.getScheduledBy().getUsername()).isEqualTo(user1.getUsername());
    }

    @Test
    @DisplayName("4. previousSchedule se resuelve unidireccionalmente")
    void testPreviousScheduleResolved() {
        Instant now = Instant.now();
        LocalDate date1 = LocalDate.of(2026, 9, 25);
        LocalDate date2 = LocalDate.of(2026, 9, 26);

        // Schedule inicial A
        OperationSchedule scheduleA = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date1, 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(scheduleA);

        // Reprogramar: A pasa a RESCHEDULED
        scheduleA.markRescheduled(user2, now.plusSeconds(30), "Mover a manana", now.plusSeconds(30));
        operationScheduleRepository.saveAndFlush(scheduleA);

        // Nuevo Schedule B apuntando a A
        OperationSchedule scheduleB = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, scheduleA, date2, 1,
                user2, now.plusSeconds(30), now.plusSeconds(30), now.plusSeconds(30)
        );
        operationScheduleRepository.saveAndFlush(scheduleB);
        entityManager.clear();

        OperationSchedule reloadedB = operationScheduleRepository.findById(scheduleB.getId()).orElseThrow();
        assertThat(reloadedB.getPreviousSchedule()).isNotNull();
        assertThat(reloadedB.getPreviousSchedule().getId()).isEqualTo(scheduleA.getId());
        assertThat(reloadedB.getPreviousSchedule().getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
    }

    @Test
    @DisplayName("5. Historial por operation retorna orden determinista (scheduledAt DESC, createdAt DESC, id DESC)")
    void testHistoryByOperationDeterministicOrder() {
        Instant t1 = Instant.now().minusSeconds(200);
        Instant t2 = Instant.now().minusSeconds(100);
        Instant t3 = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, t1, t1, t1
        );
        s1.markRescheduled(user2, t2, "R1", t2);
        operationScheduleRepository.save(s1);

        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, s1, date, 1,
                user2, t2, t2, t2
        );
        s2.markRescheduled(user2, t3, "R2", t3);
        operationScheduleRepository.save(s2);

        OperationSchedule s3 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation2, shift2, s2, date.plusDays(1), 1,
                user1, t3, t3, t3
        );
        operationScheduleRepository.save(s3);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> history = operationScheduleRepository.findHistoryByOperationId(operation1.getId());
        assertThat(history).hasSize(3);
        assertThat(history.get(0).getId()).isEqualTo(s3.getId());
        assertThat(history.get(1).getId()).isEqualTo(s2.getId());
        assertThat(history.get(2).getId()).isEqualTo(s1.getId());
    }

    @Test
    @DisplayName("6. Active schedule query encuentra SCHEDULED")
    void testActiveScheduleQueryFindsScheduled() {
        Instant now = Instant.now();
        OperationSchedule s = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, LocalDate.of(2026, 9, 25), 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(s);
        entityManager.clear();

        Optional<OperationSchedule> active = operationScheduleRepository.findActiveByOperationId(operation1.getId());
        assertThat(active).isPresent();
        assertThat(active.get().getId()).isEqualTo(s.getId());
        assertThat(active.get().getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
    }

    @Test
    @DisplayName("7. Active schedule query ignora RESCHEDULED y CANCELLED")
    void testActiveScheduleQueryIgnoresRescheduledAndCancelled() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        s1.markRescheduled(user2, now.plusSeconds(10), "Reprogramada", now.plusSeconds(10));
        operationScheduleRepository.save(s1);

        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 2,
                user1, now, now, now
        );
        s2.markCancelled(user2, now.plusSeconds(10), "Cancelada", now.plusSeconds(10));
        operationScheduleRepository.save(s2);

        operationScheduleRepository.flush();
        entityManager.clear();

        assertThat(operationScheduleRepository.findActiveByOperationId(operation1.getId())).isEmpty();
        assertThat(operationScheduleRepository.findActiveByOperationId(operation2.getId())).isEmpty();
    }

    @Test
    @DisplayName("8. Queue query filtra por workstation")
    void testQueueQueryFiltersByWorkstation() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation2, shift1, null, date, 1,
                user1, now, now, now
        );
        operationScheduleRepository.save(s1);
        operationScheduleRepository.save(s2);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> queueWs1 = operationScheduleRepository.findActiveQueue(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(queueWs1).hasSize(1);
        assertThat(queueWs1.get(0).getId()).isEqualTo(s1.getId());
    }

    @Test
    @DisplayName("9. Queue query filtra por date")
    void testQueueQueryFiltersByDate() {
        Instant now = Instant.now();
        LocalDate d1 = LocalDate.of(2026, 9, 25);
        LocalDate d2 = LocalDate.of(2026, 9, 26);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, d1, 1,
                user1, now, now, now
        );
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, d2, 1,
                user1, now, now, now
        );
        operationScheduleRepository.save(s1);
        operationScheduleRepository.save(s2);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> queueD1 = operationScheduleRepository.findActiveQueue(
                workstation1.getId(), d1, shift1.getId()
        );
        assertThat(queueD1).hasSize(1);
        assertThat(queueD1.get(0).getId()).isEqualTo(s1.getId());
    }

    @Test
    @DisplayName("10. Queue query filtra por shift")
    void testQueueQueryFiltersByShift() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift2, null, date, 1,
                user1, now, now, now
        );
        operationScheduleRepository.save(s1);
        operationScheduleRepository.save(s2);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> queueSh1 = operationScheduleRepository.findActiveQueue(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(queueSh1).hasSize(1);
        assertThat(queueSh1.get(0).getId()).isEqualTo(s1.getId());
    }

    @Test
    @DisplayName("11. Queue query solo retorna SCHEDULED")
    void testQueueQueryOnlyReturnsScheduled() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule s1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 2,
                user1, now, now, now
        );
        s2.markRescheduled(user2, now.plusSeconds(10), "Reprogramada", now.plusSeconds(10));

        OperationSchedule s3 = new OperationSchedule(
                UUID.randomUUID(), operation3, workstation1, shift1, null, date, 3,
                user1, now, now, now
        );
        s3.markCancelled(user2, now.plusSeconds(20), "Cancelada", now.plusSeconds(20));

        operationScheduleRepository.save(s1);
        operationScheduleRepository.save(s2);
        operationScheduleRepository.save(s3);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> queue = operationScheduleRepository.findActiveQueue(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(queue).hasSize(1);
        assertThat(queue.get(0).getId()).isEqualTo(s1.getId());
        assertThat(queue.get(0).getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
    }

    @Test
    @DisplayName("12. Queue query ordena queuePosition ASC de forma determinista")
    void testQueueQueryOrdersByQueuePositionAsc() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule sPos3 = new OperationSchedule(
                UUID.randomUUID(), operation3, workstation1, shift1, null, date, 3,
                user1, now, now, now
        );
        OperationSchedule sPos1 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        OperationSchedule sPos2 = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 2,
                user1, now, now, now
        );

        // Guardar desordenados
        operationScheduleRepository.save(sPos3);
        operationScheduleRepository.save(sPos1);
        operationScheduleRepository.save(sPos2);
        operationScheduleRepository.flush();
        entityManager.clear();

        List<OperationSchedule> queue = operationScheduleRepository.findActiveQueue(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(queue).hasSize(3);
        assertThat(queue.get(0).getQueuePosition()).isEqualTo(1);
        assertThat(queue.get(0).getId()).isEqualTo(sPos1.getId());
        assertThat(queue.get(1).getQueuePosition()).isEqualTo(2);
        assertThat(queue.get(1).getId()).isEqualTo(sPos2.getId());
        assertThat(queue.get(2).getQueuePosition()).isEqualTo(3);
        assertThat(queue.get(2).getId()).isEqualTo(sPos3.getId());
    }

    @Test
    @DisplayName("13. Max position devuelve valor correcto para cola no vacia")
    void testMaxPositionReturnsCorrectValue() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        ));
        operationScheduleRepository.save(new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 4,
                user1, now, now, now
        ));
        operationScheduleRepository.flush();

        Integer maxPos = operationScheduleRepository.findMaxQueuePosition(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(maxPos).isEqualTo(4);
    }

    @Test
    @DisplayName("14. Max position de cola vacia devuelve 0")
    void testMaxPositionEmptyQueueReturnsZero() {
        LocalDate date = LocalDate.of(2026, 9, 30);
        Integer maxPos = operationScheduleRepository.findMaxQueuePosition(
                workstation1.getId(), date, shift1.getId()
        );
        assertThat(maxPos).isEqualTo(0);
    }

    @Test
    @DisplayName("15. exists active schedule funciona")
    void testExistsActiveSchedule() {
        Instant now = Instant.now();
        LocalDate date = LocalDate.of(2026, 9, 25);

        OperationSchedule activeSched = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, date, 1,
                user1, now, now, now
        );
        operationScheduleRepository.save(activeSched);

        OperationSchedule cancelledSched = new OperationSchedule(
                UUID.randomUUID(), operation2, workstation1, shift1, null, date, 2,
                user1, now, now, now
        );
        cancelledSched.markCancelled(user1, now, "Cancelado", now);
        operationScheduleRepository.save(cancelledSched);
        operationScheduleRepository.flush();

        assertThat(operationScheduleRepository.existsActiveByOperationId(operation1.getId())).isTrue();
        assertThat(operationScheduleRepository.existsActiveByOperationId(operation2.getId())).isFalse();
        assertThat(operationScheduleRepository.existsActiveByOperationId(operation3.getId())).isFalse();
    }

    @Test
    @DisplayName("16. @Version esta mapeado y cambia tras update")
    void testVersionMappedAndChangesOnUpdate() {
        Instant now = Instant.now();
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, LocalDate.of(2026, 9, 25), 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(schedule);
        assertThat(schedule.getVersion()).isEqualTo(0L);

        // Mutar y verificar incremento de version
        schedule.setQueuePosition(5);
        schedule.setUpdatedAt(Instant.now());
        operationScheduleRepository.saveAndFlush(schedule);

        assertThat(schedule.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("17. Workstation findByIdForUpdate funciona en transaccion")
    void testWorkstationFindByIdForUpdate() {
        Optional<Workstation> locked = workstationRepository.findByIdForUpdate(workstation1.getId());
        assertThat(locked).isPresent();
        assertThat(locked.get().getId()).isEqualTo(workstation1.getId());
    }

    @Test
    @DisplayName("18. Operation findByIdForUpdate funciona en transaccion")
    void testOperationFindByIdForUpdate() {
        Optional<Operation> locked = operationRepository.findByIdForUpdate(operation1.getId());
        assertThat(locked).isPresent();
        assertThat(locked.get().getId()).isEqualTo(operation1.getId());
    }

    @Test
    @DisplayName("19. OperationSchedule findByIdForUpdate funciona en transaccion")
    void testOperationScheduleFindByIdForUpdate() {
        Instant now = Instant.now();
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation1, shift1, null, LocalDate.of(2026, 9, 25), 1,
                user1, now, now, now
        );
        operationScheduleRepository.saveAndFlush(schedule);

        Optional<OperationSchedule> locked = operationScheduleRepository.findByIdForUpdate(schedule.getId());
        assertThat(locked).isPresent();
        assertThat(locked.get().getId()).isEqualTo(schedule.getId());
    }
}
