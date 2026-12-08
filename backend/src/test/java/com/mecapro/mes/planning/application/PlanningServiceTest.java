package com.mecapro.mes.planning.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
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
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.dto.CancelScheduleCommand;
import com.mecapro.mes.planning.application.dto.ReorderQueueCommand;
import com.mecapro.mes.planning.application.dto.RescheduleOperationCommand;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.ConcurrentMutationException;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningDateException;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException;
import com.mecapro.mes.planning.domain.exception.InvalidQueueOrderException;
import com.mecapro.mes.planning.domain.exception.InvalidQueuePositionException;
import com.mecapro.mes.planning.domain.exception.InvalidShiftException;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
import com.mecapro.mes.planning.domain.exception.WorkstationNotAvailableException;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.NonConformityDisposition;
import com.mecapro.mes.quality.domain.ReworkCycle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PlanningService Unit Tests")
class PlanningServiceTest {

    @Mock private OperationRepository operationRepository;
    @Mock private WorkstationRepository workstationRepository;
    @Mock private ShiftRepository shiftRepository;
    @Mock private UserRepository userRepository;
    @Mock private OperationScheduleRepository operationScheduleRepository;
    @Mock private WorkstationCompatibilityEvaluator compatibilityEvaluator;
    @Mock private QueueService queueService;

    private Clock fixedClock;
    private PlanningService planningService;

    private Company company1;
    private Company company2;
    private Plant plant1;
    private Plant plant2;
    private Area area1;
    private Area area2;
    private Workstation workstation1;
    private Workstation workstation2;
    private Shift shift1;
    private Shift shift2;
    private User user1;
    private WorkOrder workOrder1;
    private Hp hp1;
    private Operation operation1;

    private final LocalDate today = LocalDate.of(2026, 9, 20);
    private final Instant fixedInstant = today.atTime(10, 0).toInstant(ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);
        planningService = new PlanningService(
                operationRepository,
                workstationRepository,
                shiftRepository,
                userRepository,
                operationScheduleRepository,
                compatibilityEvaluator,
                queueService,
                fixedClock
        );

        company1 = new Company(UUID.randomUUID(), "CMP-1", "Company 1", "TAX-1", true, fixedInstant, fixedInstant);
        company2 = new Company(UUID.randomUUID(), "CMP-2", "Company 2", "TAX-2", true, fixedInstant, fixedInstant);

        plant1 = new Plant(UUID.randomUUID(), company1, "PL-1", "Plant 1", "D", "L", PlantStatus.ACTIVA, fixedInstant, fixedInstant);
        plant2 = new Plant(UUID.randomUUID(), company1, "PL-2", "Plant 2", "D", "L", PlantStatus.ACTIVA, fixedInstant, fixedInstant);

        area1 = new Area(UUID.randomUUID(), plant1, "ARE-1", "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, fixedInstant, fixedInstant);
        area2 = new Area(UUID.randomUUID(), plant2, "ARE-2", "Area 2", AreaType.MECANIZADO, AreaStatus.ACTIVA, fixedInstant, fixedInstant);

        workstation1 = new Workstation(UUID.randomUUID(), area1, "WS-1", "Workstation 1", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, fixedInstant, fixedInstant);
        workstation2 = new Workstation(UUID.randomUUID(), area1, "WS-2", "Workstation 2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, fixedInstant, fixedInstant);

        shift1 = new Shift(UUID.randomUUID(), company1, "SH-1", "Shift 1", LocalTime.of(6, 0), LocalTime.of(14, 0), true, fixedInstant);
        shift2 = new Shift(UUID.randomUUID(), company1, "SH-2", "Shift 2", LocalTime.of(14, 0), LocalTime.of(22, 0), true, fixedInstant);

        user1 = new User(UUID.randomUUID(), company1, null, "user1", "hash", null, fixedInstant, fixedInstant);

        workOrder1 = new WorkOrder(
                UUID.randomUUID(), company1, plant1, null, "WO-1",
                UUID.randomUUID(), WorkOrderOrigin.INTERNAL,
                null, "Desc", new BigDecimal("10.000"), "PIECE", fixedInstant, null,
                WorkOrderStatus.CONFIRMED, user1, fixedInstant, fixedInstant
        );

        hp1 = new Hp(
                UUID.randomUUID(), workOrder1, "HP-1", 1, new BigDecimal("10.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Desc", user1, fixedInstant, fixedInstant
        );

        operation1 = new Operation(
                UUID.randomUUID(), hp1, 1, "OP-1", "CORTE", "Desc", 30,
                OperationStatus.READY, user1, fixedInstant, fixedInstant
        );

        when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
        when(workstationRepository.findByIdForUpdate(workstation1.getId())).thenReturn(Optional.of(workstation1));
        when(workstationRepository.findByIdForUpdate(workstation2.getId())).thenReturn(Optional.of(workstation2));
        when(workstationRepository.findById(workstation1.getId())).thenReturn(Optional.of(workstation1));
        when(workstationRepository.findById(workstation2.getId())).thenReturn(Optional.of(workstation2));
        when(shiftRepository.findById(shift1.getId())).thenReturn(Optional.of(shift1));
        when(shiftRepository.findById(shift2.getId())).thenReturn(Optional.of(shift2));
        when(userRepository.findById(user1.getId())).thenReturn(Optional.of(user1));
    }

    // ==========================================
    // SCHEDULE TESTS (1 - 16)
    // ==========================================

    @Test
    @DisplayName("1. READY schedule valido -> Operation SCHEDULED")
    void validScheduleChangesOperationStatusToScheduled() {
        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        OperationSchedule schedule = planningService.scheduleOperation(cmd);

        assertThat(schedule).isNotNull();
        assertThat(operation1.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
        verify(operationRepository).save(operation1);
        verify(operationScheduleRepository).save(schedule);
    }

    @Test
    @DisplayName("2. Schedule creado con actor, time, previous=null y status SCHEDULED")
    void scheduleCreatedWithActorTimeAndNullPrevious() {
        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        OperationSchedule schedule = planningService.scheduleOperation(cmd);

        assertThat(schedule.getScheduledBy()).isEqualTo(user1);
        assertThat(schedule.getScheduledAt()).isEqualTo(fixedInstant);
        assertThat(schedule.getPreviousSchedule()).isNull();
        assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(schedule.getQueuePosition()).isEqualTo(1);
    }

    @Test
    @DisplayName("3. Append: requestedQueuePosition null asigna queueSize + 1")
    void appendNullRequestedPositionAssignsQueueSizePlusOne() {
        OperationSchedule existing = mock(OperationSchedule.class);
        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(List.of(existing));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, null, user1.getId()
        );

        OperationSchedule schedule = planningService.scheduleOperation(cmd);

        assertThat(schedule.getQueuePosition()).isEqualTo(2);
        verify(queueService, never()).openQueueSlot(any(), any(), any(), eq(2), any());
    }

    @Test
    @DisplayName("4. Insert middle calls openQueueSlot to shift queue")
    void insertMiddleShiftsQueue() {
        OperationSchedule s1 = mock(OperationSchedule.class);
        OperationSchedule s2 = mock(OperationSchedule.class);
        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(List.of(s1, s2));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 2, user1.getId()
        );

        OperationSchedule schedule = planningService.scheduleOperation(cmd);

        assertThat(schedule.getQueuePosition()).isEqualTo(2);
        verify(queueService).openQueueSlot(workstation1.getId(), today, shift1.getId(), 2, fixedInstant);
    }

    @Test
    @DisplayName("5. Position 0 rejected")
    void positionZeroRejected() {
        doThrow(new InvalidQueuePositionException("Position 0 is invalid"))
                .when(queueService).validateRequestedPosition(0, 0);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 0, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidQueuePositionException.class);
    }

    @Test
    @DisplayName("6. Position > N+1 rejected")
    void positionGreaterThanQueuePlusOneRejected() {
        doThrow(new InvalidQueuePositionException("Position 3 is invalid for size 1"))
                .when(queueService).validateRequestedPosition(3, 1);

        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(List.of(mock(OperationSchedule.class)));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 3, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidQueuePositionException.class);
    }

    @Test
    @DisplayName("7. Past date rejected (INV-PLAN-001)")
    void pastDateRejected() {
        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today.minusDays(1), 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningDateException.class)
                .hasMessageContaining("past");
    }

    @Test
    @DisplayName("8. Inactive shift rejected")
    void inactiveShiftRejected() {
        shift1.setActive(false);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidShiftException.class)
                .hasMessageContaining("inactive");
    }

    @Test
    @DisplayName("9. Wrong company shift rejected")
    void wrongCompanyShiftRejected() {
        Shift shiftOtherCompany = new Shift(UUID.randomUUID(), company2, "SH-OTHER", "Other", LocalTime.MIN, LocalTime.MAX, true, fixedInstant);
        when(shiftRepository.findById(shiftOtherCompany.getId())).thenReturn(Optional.of(shiftOtherCompany));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shiftOtherCompany.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                .hasMessageContaining("company");
    }

    @Test
    @DisplayName("10. Inactive workstation rejected")
    void inactiveWorkstationRejected() {
        workstation1.setStatus(WorkstationStatus.INACTIVA);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(WorkstationNotAvailableException.class)
                .hasMessageContaining("INACTIVA");
    }

    @Test
    @DisplayName("11. Blocked workstation rejected")
    void blockedWorkstationRejected() {
        workstation1.setStatus(WorkstationStatus.BLOQUEADA);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(WorkstationNotAvailableException.class)
                .hasMessageContaining("BLOQUEADA");
    }

    @Test
    @DisplayName("12. Cross-plant rejected")
    void crossPlantRejected() {
        Workstation workstationPlant2 = new Workstation(UUID.randomUUID(), area2, "WS-PL2", "WS Plant 2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, fixedInstant, fixedInstant);
        when(workstationRepository.findByIdForUpdate(workstationPlant2.getId())).thenReturn(Optional.of(workstationPlant2));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstationPlant2.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                .hasMessageContaining("plant");
    }

    @Test
    @DisplayName("13. Incompatible capabilities rejected")
    void incompatibleCapabilitiesRejected() {
        doThrow(new IncompatibleWorkstationException("Missing capabilities"))
                .when(compatibilityEvaluator).validateCompatibility(operation1, workstation1);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("Missing capabilities");
    }

    @Test
    @DisplayName("14. Active schedule already exists rejected")
    void activeScheduleAlreadyExistsRejected() {
        when(operationScheduleRepository.existsActiveByOperationId(operation1.getId())).thenReturn(true);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("already has an active schedule");
    }

    @Test
    @DisplayName("15. Operation PENDING rejected")
    void operationPendingRejected() {
        operation1.setStatus(OperationStatus.PENDING);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    @DisplayName("16. Operation SCHEDULED rejected")
    void operationScheduledRejected() {
        operation1.setStatus(OperationStatus.SCHEDULED);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("SCHEDULED");
    }

    // ==========================================
    // REPROGRAM TESTS (17 - 30)
    // ==========================================

    private OperationSchedule createActiveSchedule(Operation op, Workstation ws, Shift sh, LocalDate date, int pos) {
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), op, ws, sh, null, date, pos, user1, fixedInstant, fixedInstant, fixedInstant
        );
        when(operationScheduleRepository.findActiveByOperationId(op.getId())).thenReturn(Optional.of(schedule));
        return schedule;
    }

    @Test
    @DisplayName("17. Reprogram valido preserva Operation SCHEDULED")
    void validReprogramPreservesOperationScheduled() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Mover a WS2", user1.getId()
        );

        OperationSchedule newSchedule = planningService.rescheduleOperation(cmd);

        assertThat(newSchedule).isNotNull();
        assertThat(operation1.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
    }

    @Test
    @DisplayName("18. Old schedule transitions to RESCHEDULED")
    void oldScheduleTransitionsToRescheduled() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Mover a WS2", user1.getId()
        );

        planningService.rescheduleOperation(cmd);

        assertThat(current.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
        assertThat(current.getRescheduleReason()).isEqualTo("Mover a WS2");
        assertThat(current.getRescheduledBy()).isEqualTo(user1);
    }

    @Test
    @DisplayName("19. new.previousSchedule == old")
    void newSchedulePointsToOldSchedule() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Mover", user1.getId()
        );

        OperationSchedule newSchedule = planningService.rescheduleOperation(cmd);

        assertThat(newSchedule.getPreviousSchedule()).isEqualTo(current);
    }

    @Test
    @DisplayName("20. Audit reason and actor son correctos")
    void auditReasonAndActorCorrect() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation1.getId(), shift1.getId(), today.plusDays(1), 1, "  Averia mecanica  ", user1.getId()
        );

        planningService.rescheduleOperation(cmd);

        assertThat(current.getRescheduleReason()).isEqualTo("Averia mecanica");
    }

    @Test
    @DisplayName("21. Source queue is compacted")
    void sourceQueueCompacted() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 2);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Mover", user1.getId()
        );

        planningService.rescheduleOperation(cmd);

        verify(queueService).compactQueue(workstation1.getId(), today, shift1.getId(), 2, fixedInstant);
    }

    @Test
    @DisplayName("22. Destination queue is shifted if inserted in middle")
    void destinationQueueShifted() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        OperationSchedule dest1 = mock(OperationSchedule.class);
        when(operationScheduleRepository.findActiveQueue(workstation2.getId(), today.plusDays(1), shift2.getId()))
                .thenReturn(List.of(dest1));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Insert middle", user1.getId()
        );

        planningService.rescheduleOperation(cmd);

        verify(queueService).openQueueSlot(workstation2.getId(), today.plusDays(1), shift2.getId(), 1, fixedInstant);
    }

    @Test
    @DisplayName("23. Same queue move up")
    void sameQueueMoveUp() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 3);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        OperationSchedule s1 = mock(OperationSchedule.class);
        OperationSchedule s2 = mock(OperationSchedule.class);
        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(List.of(s1, s2));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation1.getId(), shift1.getId(), today, 1, "Mover arriba", user1.getId()
        );

        OperationSchedule newSchedule = planningService.rescheduleOperation(cmd);

        assertThat(newSchedule.getQueuePosition()).isEqualTo(1);
        assertThat(newSchedule.getPreviousSchedule()).isEqualTo(current);
        verify(queueService).compactQueue(workstation1.getId(), today, shift1.getId(), 3, fixedInstant);
        verify(queueService).openQueueSlot(workstation1.getId(), today, shift1.getId(), 1, fixedInstant);
    }

    @Test
    @DisplayName("24. Same queue move down")
    void sameQueueMoveDown() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        OperationSchedule s1 = mock(OperationSchedule.class);
        OperationSchedule s2 = mock(OperationSchedule.class);
        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(List.of(s1, s2));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation1.getId(), shift1.getId(), today, 3, "Mover al final", user1.getId()
        );

        OperationSchedule newSchedule = planningService.rescheduleOperation(cmd);

        assertThat(newSchedule.getQueuePosition()).isEqualTo(3);
        assertThat(newSchedule.getPreviousSchedule()).isEqualTo(current);
    }

    @Test
    @DisplayName("25. Same queue same position preserves history (ADR-003)")
    void sameQueueSamePositionPreservesHistory() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        when(operationScheduleRepository.findActiveQueue(workstation1.getId(), today, shift1.getId()))
                .thenReturn(Collections.emptyList());

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation1.getId(), shift1.getId(), today, 1, "Reconfirmar", user1.getId()
        );

        OperationSchedule newSchedule = planningService.rescheduleOperation(cmd);

        assertThat(current.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
        assertThat(newSchedule.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(newSchedule.getPreviousSchedule()).isEqualTo(current);
    }

    @Test
    @DisplayName("26. RESCHEDULED cannot reprogram")
    void rescheduledCannotReprogram() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        current.markRescheduled(user1, fixedInstant, "Old reason", fixedInstant);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Intento 2", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("SCHEDULED");
    }

    @Test
    @DisplayName("27. CANCELLED cannot reprogram")
    void cancelledCannotReprogram() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        current.markCancelled(user1, fixedInstant, "Old reason", fixedInstant);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Intento", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("SCHEDULED");
    }

    @Test
    @DisplayName("28. Past target date rejected")
    void pastTargetDateRejected() {
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.minusDays(1), 1, "Motivo", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningDateException.class)
                .hasMessageContaining("past");
    }

    @Test
    @DisplayName("29. Incompatible target rejected")
    void incompatibleTargetRejected() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        doThrow(new IncompatibleWorkstationException("Target incompatible"))
                .when(compatibilityEvaluator).validateCompatibility(operation1, workstation2);

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), workstation2.getId(), shift2.getId(), today.plusDays(1), 1, "Mover", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(IncompatibleWorkstationException.class);
    }

    @Test
    @DisplayName("30. Cross-plant target rejected")
    void crossPlantTargetRejected() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        Workstation wsPlant2 = new Workstation(UUID.randomUUID(), area2, "WS-PL2", "WS Plant 2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, fixedInstant, fixedInstant);
        when(workstationRepository.findById(wsPlant2.getId())).thenReturn(Optional.of(wsPlant2));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                current.getId(), wsPlant2.getId(), shift1.getId(), today.plusDays(1), 1, "Cross plant", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                .hasMessageContaining("plant");
    }

    // ==========================================
    // CANCEL TESTS (31 - 36)
    // ==========================================

    @Test
    @DisplayName("31. Valid cancel -> schedule CANCELLED")
    void validCancelScheduleCancelled() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        CancelScheduleCommand cmd = new CancelScheduleCommand(current.getId(), "Cancelado por cliente", user1.getId());

        OperationSchedule cancelled = planningService.cancelSchedule(cmd);

        assertThat(cancelled.getStatus()).isEqualTo(OperationScheduleStatus.CANCELLED);
        assertThat(cancelled.getCancellationReason()).isEqualTo("Cancelado por cliente");
        assertThat(cancelled.getCancelledBy()).isEqualTo(user1);
    }

    @Test
    @DisplayName("32. Operation -> READY after cancel")
    void operationRevertsToReadyAfterCancel() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        CancelScheduleCommand cmd = new CancelScheduleCommand(current.getId(), "Cancelacion", user1.getId());

        planningService.cancelSchedule(cmd);

        assertThat(operation1.getStatus()).isEqualTo(OperationStatus.READY);
        verify(operationRepository).save(operation1);
    }

    @Test
    @DisplayName("33. Queue compacted on cancel")
    void queueCompactedOnCancel() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 2);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        CancelScheduleCommand cmd = new CancelScheduleCommand(current.getId(), "Cancelacion", user1.getId());

        planningService.cancelSchedule(cmd);

        verify(queueService).compactQueue(workstation1.getId(), today, shift1.getId(), 2, fixedInstant);
    }

    @Test
    @DisplayName("34. Reason is trimmed")
    void reasonIsTrimmedOnCancel() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        CancelScheduleCommand cmd = new CancelScheduleCommand(current.getId(), "   Motivo con espacios   ", user1.getId());

        OperationSchedule cancelled = planningService.cancelSchedule(cmd);

        assertThat(cancelled.getCancellationReason()).isEqualTo("Motivo con espacios");
    }

    @Test
    @DisplayName("35. Blank reason rejected")
    void blankReasonRejectedOnCancel() {
        CancelScheduleCommand cmd = new CancelScheduleCommand(UUID.randomUUID(), "   ", user1.getId());

        assertThatThrownBy(() -> planningService.cancelSchedule(cmd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    @DisplayName("36. Historical schedule cannot cancel")
    void historicalScheduleCannotCancel() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        OperationSchedule current = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        current.markCancelled(user1, fixedInstant, "Already cancelled", fixedInstant);
        when(operationScheduleRepository.findById(current.getId())).thenReturn(Optional.of(current));

        CancelScheduleCommand cmd = new CancelScheduleCommand(current.getId(), "Re-cancel", user1.getId());

        assertThatThrownBy(() -> planningService.cancelSchedule(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("SCHEDULED");
    }

    // ==========================================
    // REORDER TESTS (37 - 44)
    // ==========================================

    @Test
    @DisplayName("37. Valid reorder delegates to queueService")
    void validReorderDelegatesToQueueService() {
        UUID s1Id = UUID.randomUUID();
        UUID s2Id = UUID.randomUUID();
        List<UUID> orderedIds = List.of(s2Id, s1Id);

        ReorderQueueCommand cmd = new ReorderQueueCommand(
                workstation1.getId(), today, shift1.getId(), orderedIds, user1.getId()
        );

        planningService.reorderQueue(cmd);

        verify(workstationRepository).findByIdForUpdate(workstation1.getId());
        verify(queueService).reorderQueue(workstation1.getId(), today, shift1.getId(), orderedIds, fixedInstant);
    }

    @Test
    @DisplayName("38. Missing ID rejected in reorder")
    void missingIdRejectedInReorder() {
        doThrow(new InvalidQueueOrderException("Size mismatch"))
                .when(queueService).reorderQueue(any(), any(), any(), any(), any());

        ReorderQueueCommand cmd = new ReorderQueueCommand(
                workstation1.getId(), today, shift1.getId(), List.of(UUID.randomUUID()), user1.getId()
        );

        assertThatThrownBy(() -> planningService.reorderQueue(cmd))
                .isInstanceOf(InvalidQueueOrderException.class);
    }

    @Test
    @DisplayName("39. Duplicate ID rejected in reorder")
    void duplicateIdRejectedInReorder() {
        UUID dup = UUID.randomUUID();
        doThrow(new InvalidQueueOrderException("Duplicate ID"))
                .when(queueService).reorderQueue(any(), any(), any(), eq(List.of(dup, dup)), any());

        ReorderQueueCommand cmd = new ReorderQueueCommand(
                workstation1.getId(), today, shift1.getId(), List.of(dup, dup), user1.getId()
        );

        assertThatThrownBy(() -> planningService.reorderQueue(cmd))
                .isInstanceOf(InvalidQueueOrderException.class);
    }

    @Test
    @DisplayName("40. Empty queue + empty list no-op")
    void emptyQueueEmptyListNoOp() {
        ReorderQueueCommand cmd = new ReorderQueueCommand(
                workstation1.getId(), today, shift1.getId(), Collections.emptyList(), user1.getId()
        );

        planningService.reorderQueue(cmd);

        verify(queueService).reorderQueue(workstation1.getId(), today, shift1.getId(), Collections.emptyList(), fixedInstant);
    }

    @Test
    @DisplayName("41. Lock workstations deterministically by UUID")
    void lockWorkstationsDeterministicallyByUuid() {
        UUID low = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID high = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");

        planningService.lockWorkstationsDeterministically(high, low);

        verify(workstationRepository).findByIdForUpdate(low);
        verify(workstationRepository).findByIdForUpdate(high);
    }

    @Test
    @DisplayName("42. Stale reprogram request rejected after lock")
    void staleReprogramRequestRejectedAfterLock() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        // S1 is historical RESCHEDULED
        OperationSchedule s1 = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        s1.markRescheduled(user1, fixedInstant, "Prior reschedule", fixedInstant);

        // S2 is current active SCHEDULED
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation2, shift2, s1, today.plusDays(1), 1, user1, fixedInstant, fixedInstant, fixedInstant
        );

        when(operationScheduleRepository.findById(s1.getId())).thenReturn(Optional.of(s1));
        when(operationScheduleRepository.findActiveByOperationId(operation1.getId())).thenReturn(Optional.of(s2));

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                s1.getId(), workstation2.getId(), shift2.getId(), today.plusDays(2), 1, "Intentar reprogramar S1 stale", user1.getId()
        );

        assertThatThrownBy(() -> planningService.rescheduleOperation(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("no longer active");

        assertThat(s2.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(operation1.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
    }

    @Test
    @DisplayName("43. Stale cancel request rejected after lock")
    void staleCancelRequestRejectedAfterLock() {
        operation1.setStatus(OperationStatus.SCHEDULED);
        // S1 is historical RESCHEDULED
        OperationSchedule s1 = createActiveSchedule(operation1, workstation1, shift1, today, 1);
        s1.markRescheduled(user1, fixedInstant, "Prior reschedule", fixedInstant);

        // S2 is current active SCHEDULED
        OperationSchedule s2 = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation2, shift2, s1, today.plusDays(1), 1, user1, fixedInstant, fixedInstant, fixedInstant
        );

        when(operationScheduleRepository.findById(s1.getId())).thenReturn(Optional.of(s1));
        when(operationScheduleRepository.findActiveByOperationId(operation1.getId())).thenReturn(Optional.of(s2));

        CancelScheduleCommand cmd = new CancelScheduleCommand(s1.getId(), "Cancelar S1 stale", user1.getId());

        assertThatThrownBy(() -> planningService.cancelSchedule(cmd))
                .isInstanceOf(InvalidPlanningStateException.class)
                .hasMessageContaining("no longer active");

        assertThat(s2.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(operation1.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
    }

    @Test
    @DisplayName("44. DataIntegrityViolationException is not wrapped into ConcurrentMutationException")
    void dataIntegrityViolationExceptionNotWrapped() {
        operation1.setStatus(OperationStatus.READY);
        doThrow(new org.springframework.dao.DataIntegrityViolationException("Database constraint failed"))
                .when(operationScheduleRepository).save(any(OperationSchedule.class));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operation1.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        assertThatThrownBy(() -> planningService.scheduleOperation(cmd))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
                .isNotInstanceOf(ConcurrentMutationException.class)
                .hasMessageContaining("Database constraint failed");
    }

    @Test
    @DisplayName("45. OT COMPLETED + Operation REWORK READY -> planificable y visible para Supervisor")
    void scheduleOperation_reworkOperationWithCompletedWorkOrder_succeeds() {
        workOrder1.setStatus(WorkOrderStatus.COMPLETED);
        hp1.setStatus(HpStatus.IN_PRODUCTION);

        NonConformity nc = mock(NonConformity.class);
        when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
        when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
        when(nc.getHp()).thenReturn(hp1);

        ReworkCycle rc = ReworkCycle.create(UUID.randomUUID(), nc, hp1, new BigDecimal("2.000"), 1, user1, fixedInstant);

        Operation reworkOp = new Operation(
                UUID.randomUUID(), hp1, 20, "OP-R20", "REWORK", "Reproceso", 30,
                OperationStatus.READY, user1, fixedInstant, fixedInstant, rc
        );

        when(operationRepository.findByIdForUpdate(reworkOp.getId())).thenReturn(Optional.of(reworkOp));

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                reworkOp.getId(), workstation1.getId(), shift1.getId(), today, 1, user1.getId()
        );

        OperationSchedule schedule = planningService.scheduleOperation(cmd);

        assertThat(schedule).isNotNull();
        assertThat(reworkOp.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
        assertThat(reworkOp.getReworkCycle()).isEqualTo(rc);
        assertThat(workOrder1.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
        verify(operationRepository).save(reworkOp);
        verify(operationScheduleRepository).save(schedule);
    }
}
