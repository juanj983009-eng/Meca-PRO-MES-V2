package com.mecapro.mes.planning.application;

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
import com.mecapro.mes.planning.application.dto.CancelScheduleCommand;
import com.mecapro.mes.planning.application.dto.RescheduleOperationCommand;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException;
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
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Planning Application Concurrency Integration Tests")
class PlanningConcurrencyIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private PlanningService planningService;

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstation1;
    private Workstation workstation2;
    private Machine machine1;
    private Machine machine2;
    private Shift shift1;
    private Shift shift2;
    private User user;
    private WorkOrder workOrder;
    private Hp hp;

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
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area " + suffix,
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

        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH1-" + suffix, "Torno Haas", "CNC", "Haas", "ST-20",
                "SN1-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine1, workstation1, "Asignación inicial", "admin", now
        ));

        machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH2-" + suffix, "Centro Fresa Haas", "CNC", "Haas", "VF-2",
                "SN2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machineAssignmentRepository.save(MachineAssignment.create(
                machine2, workstation2, "Asignación inicial", "admin", now
        ));

        shift1 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH1-" + suffix, "Turno 1",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        shift2 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH2-" + suffix, "Turno 2",
                LocalTime.of(14, 0), LocalTime.of(22, 0), true, now
        ));

        user = userRepository.save(new User(
                UUID.randomUUID(), company, null, "planner." + suffix, "hash",
                UserStatus.ACTIVE, now, now
        ));

        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Plan " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        workOrder = workOrderRepository.save(new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-" + suffix,
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc",
                new BigDecimal("100.000"), "PIECE", now, null,
                WorkOrderStatus.CONFIRMED, user, now, now
        ));

        hp = hpRepository.save(new Hp(
                UUID.randomUUID(), workOrder, "HP-" + suffix, 1,
                new BigDecimal("100.000"), "PIECE", HpPriority.NORMAL, HpStatus.PLANNED,
                "Lote", user, now, now
        ));
    }

    private Operation createOperation(String code, int sequence, OperationStatus status) {
        Instant now = Instant.now();
        return operationRepository.save(new Operation(
                UUID.randomUUID(), hp, sequence, code, "CORTE", "Desc " + code,
                30, status, user, now, now
        ));
    }

    @Test
    @DisplayName("Concurrencia: Doble programación de la misma operación resulta en 1 éxito y 1 conflicto")
    void testDoubleSchedulingSameOperation_oneSucceedsOneFails() throws Exception {
        Operation op = createOperation("OP-DBL-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(2);

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                            op.getId(),
                            workstation1.getId(),
                            shift1.getId(),
                            date,
                            null,
                            user.getId()
                    );
                    planningService.scheduleOperation(cmd);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        // Operación debe estar en SCHEDULED
        Operation updatedOp = operationRepository.findById(op.getId()).orElseThrow();
        assertThat(updatedOp.getStatus()).isEqualTo(OperationStatus.SCHEDULED);

        // Debe haber exactamente un schedule activo
        Optional<OperationSchedule> activeSchedule = operationScheduleRepository.findActiveByOperationId(op.getId());
        assertThat(activeSchedule).isPresent();
        assertThat(activeSchedule.get().getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(activeSchedule.get().getQueuePosition()).isEqualTo(1);
    }

    @Test
    @DisplayName("Concurrencia: Inserción concurrente en la misma posición de cola preserva contigüidad y unicidad")
    void testConcurrentQueueInsertionAtSamePosition_bothSucceedWithContiguousPositions() throws Exception {
        Operation op1 = createOperation("OP-Q1-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        Operation op2 = createOperation("OP-Q2-" + UUID.randomUUID().toString().substring(0, 6), 2, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(3);

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        // Ambos threads solicitan la posición 1 en la misma estación, turno y fecha
        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                        op1.getId(),
                        workstation1.getId(),
                        shift1.getId(),
                        date,
                        1,
                        user.getId()
                );
                planningService.scheduleOperation(cmd);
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
                ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                        op2.getId(),
                        workstation1.getId(),
                        shift1.getId(),
                        date,
                        1,
                        user.getId()
                );
                planningService.scheduleOperation(cmd);
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Ambos deben tener éxito gracias a la serialización pesimista en Workstation
        assertThat(successCount.get()).isEqualTo(2);
        assertThat(failureCount.get()).isEqualTo(0);

        // Verificar cola activa en base de datos
        List<OperationSchedule> queue = operationScheduleRepository
                .findActiveQueue(
                        workstation1.getId(), date, shift1.getId()
                );

        assertThat(queue).hasSize(2);
        assertThat(queue.get(0).getQueuePosition()).isEqualTo(1);
        assertThat(queue.get(1).getQueuePosition()).isEqualTo(2);
    }

    @Test
    @DisplayName("Concurrencia: Doble reprogramación del mismo schedule resulta en 1 éxito y 1 conflicto")
    void testDoubleReschedulingSameSchedule_oneSucceedsOneFails() throws Exception {
        Operation op = createOperation("OP-RS-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(4);

        // Programar inicialmente
        ScheduleOperationCommand scheduleCmd = new ScheduleOperationCommand(
                op.getId(), workstation1.getId(), shift1.getId(), date, 1, user.getId()
        );
        OperationSchedule initialSchedule = planningService.scheduleOperation(scheduleCmd);

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                            initialSchedule.getId(),
                            workstation2.getId(),
                            shift2.getId(),
                            date.plusDays(1),
                            1,
                            "Motivo de reprogramacion",
                            user.getId()
                    );
                    planningService.rescheduleOperation(cmd);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        // Verificar que el schedule original está RESCHEDULED
        OperationSchedule reloadedInitial = operationScheduleRepository.findById(initialSchedule.getId()).orElseThrow();
        assertThat(reloadedInitial.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);

        // Verificar que hay exactamente 1 nuevo schedule activo
        Optional<OperationSchedule> activeSchedule = operationScheduleRepository.findActiveByOperationId(op.getId());
        assertThat(activeSchedule).isPresent();
        assertThat(activeSchedule.get().getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(activeSchedule.get().getPreviousSchedule().getId()).isEqualTo(initialSchedule.getId());
    }

    @Test
    @DisplayName("Concurrencia: Cancelación vs Reprogramación simultánea resulta en exactamente 1 ganador lógico")
    void testCancelVsReschedule_exactlyOneWinner() throws Exception {
        Operation op = createOperation("OP-CR-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(5);

        // Programar inicialmente
        ScheduleOperationCommand scheduleCmd = new ScheduleOperationCommand(
                op.getId(), workstation1.getId(), shift1.getId(), date, 1, user.getId()
        );
        OperationSchedule initialSchedule = planningService.scheduleOperation(scheduleCmd);

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        // Thread 1: Cancel
        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                CancelScheduleCommand cmd = new CancelScheduleCommand(
                        initialSchedule.getId(),
                        "Cancelación concurrente",
                        user.getId()
                );
                planningService.cancelSchedule(cmd);
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        // Thread 2: Reschedule
        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                        initialSchedule.getId(),
                        workstation2.getId(),
                        shift2.getId(),
                        date.plusDays(1),
                        1,
                        "Motivo de reprogramacion",
                        user.getId()
                );
                planningService.rescheduleOperation(cmd);
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Exactamente 1 operación debió ganar
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        // Verificar consistencia final
        Operation reloadedOp = operationRepository.findById(op.getId()).orElseThrow();
        OperationSchedule reloadedInitial = operationScheduleRepository.findById(initialSchedule.getId()).orElseThrow();

        if (reloadedInitial.getStatus() == OperationScheduleStatus.CANCELLED) {
            // Cancel ganó
            assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.READY);
            assertThat(operationScheduleRepository.findActiveByOperationId(op.getId())).isEmpty();
        } else {
            // Reschedule ganó
            assertThat(reloadedInitial.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
            assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
            Optional<OperationSchedule> newActive = operationScheduleRepository.findActiveByOperationId(op.getId());
            assertThat(newActive).isPresent();
            assertThat(newActive.get().getPreviousSchedule().getId()).isEqualTo(initialSchedule.getId());
        }
    }

    @Test
    @DisplayName("Stale Reprogram: Intento de reprogramar schedule historico es rechazado tras lock y schedule activo no se modifica")
    void testStaleReprogramRejected_activeScheduleUntouched() {
        Operation op = createOperation("OP-STALE-RS-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(5);

        // 1. Programar inicialmente -> S1
        ScheduleOperationCommand scheduleCmd = new ScheduleOperationCommand(
                op.getId(), workstation1.getId(), shift1.getId(), date, 1, user.getId()
        );
        OperationSchedule s1 = planningService.scheduleOperation(scheduleCmd);

        // 2. Reprogramar S1 -> S2 (S1 queda RESCHEDULED, S2 queda SCHEDULED activo)
        RescheduleOperationCommand rescheduleCmd = new RescheduleOperationCommand(
                s1.getId(), workstation2.getId(), shift2.getId(), date.plusDays(1), 1, "Primera reprogramacion", user.getId()
        );
        OperationSchedule s2 = planningService.rescheduleOperation(rescheduleCmd);

        // 3. Intento de reprogramar el S1 (stale)
        RescheduleOperationCommand staleCmd = new RescheduleOperationCommand(
                s1.getId(), workstation1.getId(), shift1.getId(), date.plusDays(2), 1, "Reprogramar stale S1", user.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(staleCmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("no longer active");

        // 4. Verificar que S2 sigue SCHEDULED y la operacion permanece SCHEDULED
        OperationSchedule reloadedS2 = operationScheduleRepository.findById(s2.getId()).orElseThrow();
        assertThat(reloadedS2.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);

        Operation reloadedOp = operationRepository.findById(op.getId()).orElseThrow();
        assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.SCHEDULED);

        Optional<OperationSchedule> activeSchedule = operationScheduleRepository.findActiveByOperationId(op.getId());
        assertThat(activeSchedule).isPresent();
        assertThat(activeSchedule.get().getId()).isEqualTo(s2.getId());
    }

    @Test
    @DisplayName("Stale Cancel: Intento de cancelar schedule historico es rechazado tras lock y schedule activo no se modifica")
    void testStaleCancelRejected_activeScheduleUntouched() {
        Operation op = createOperation("OP-STALE-CN-" + UUID.randomUUID().toString().substring(0, 6), 1, OperationStatus.READY);
        LocalDate date = LocalDate.now().plusDays(6);

        // 1. Programar inicialmente -> S1
        ScheduleOperationCommand scheduleCmd = new ScheduleOperationCommand(
                op.getId(), workstation1.getId(), shift1.getId(), date, 1, user.getId()
        );
        OperationSchedule s1 = planningService.scheduleOperation(scheduleCmd);

        // 2. Reprogramar S1 -> S2 (S1 queda RESCHEDULED, S2 queda SCHEDULED activo)
        RescheduleOperationCommand rescheduleCmd = new RescheduleOperationCommand(
                s1.getId(), workstation2.getId(), shift2.getId(), date.plusDays(1), 1, "Primera reprogramacion", user.getId()
        );
        OperationSchedule s2 = planningService.rescheduleOperation(rescheduleCmd);

        // 3. Intento de cancelar el S1 (stale)
        CancelScheduleCommand staleCancelCmd = new CancelScheduleCommand(
                s1.getId(), "Cancelar stale S1", user.getId()
        );

        assertThatThrownBy(() -> planningService.cancelSchedule(staleCancelCmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("no longer active");

        // 4. Verificar que S2 sigue SCHEDULED y la operacion permanece SCHEDULED
        OperationSchedule reloadedS2 = operationScheduleRepository.findById(s2.getId()).orElseThrow();
        assertThat(reloadedS2.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);

        Operation reloadedOp = operationRepository.findById(op.getId()).orElseThrow();
        assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.SCHEDULED);

        Optional<OperationSchedule> activeSchedule = operationScheduleRepository.findActiveByOperationId(op.getId());
        assertThat(activeSchedule).isPresent();
        assertThat(activeSchedule.get().getId()).isEqualTo(s2.getId());
    }
}
