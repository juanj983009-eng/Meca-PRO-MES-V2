package com.mecapro.mes.planning.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.dto.CancelScheduleCommand;
import com.mecapro.mes.planning.application.dto.ReorderQueueCommand;
import com.mecapro.mes.planning.application.dto.RescheduleOperationCommand;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.ConcurrentMutationException;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningDateException;
import com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException;
import com.mecapro.mes.planning.domain.exception.InvalidShiftException;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
import com.mecapro.mes.planning.domain.exception.WorkstationNotAvailableException;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class PlanningService {

    private final OperationRepository operationRepository;
    private final WorkstationRepository workstationRepository;
    private final ShiftRepository shiftRepository;
    private final UserRepository userRepository;
    private final OperationScheduleRepository operationScheduleRepository;
    private final WorkstationCompatibilityEvaluator compatibilityEvaluator;
    private final QueueService queueService;
    private final Clock clock;

    public PlanningService(
            OperationRepository operationRepository,
            WorkstationRepository workstationRepository,
            ShiftRepository shiftRepository,
            UserRepository userRepository,
            OperationScheduleRepository operationScheduleRepository,
            WorkstationCompatibilityEvaluator compatibilityEvaluator,
            QueueService queueService,
            Clock clock) {
        this.operationRepository = operationRepository;
        this.workstationRepository = workstationRepository;
        this.shiftRepository = shiftRepository;
        this.userRepository = userRepository;
        this.operationScheduleRepository = operationScheduleRepository;
        this.compatibilityEvaluator = compatibilityEvaluator;
        this.queueService = queueService;
        this.clock = clock;
    }

    public OperationSchedule scheduleOperation(ScheduleOperationCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Objects.requireNonNull(cmd.operationId(), "operationId must not be null");
        Objects.requireNonNull(cmd.workstationId(), "workstationId must not be null");
        Objects.requireNonNull(cmd.shiftId(), "shiftId must not be null");
        Objects.requireNonNull(cmd.scheduledDate(), "scheduledDate must not be null");
        Objects.requireNonNull(cmd.actorUserId(), "actorUserId must not be null");

        try {
            // 1. Lock Operation
            Operation operation = operationRepository.findByIdForUpdate(cmd.operationId())
                    .orElseThrow(() -> new NoSuchElementException("Operation not found: " + cmd.operationId()));

            // 2. Exigir status READY
            if (operation.getStatus() != OperationStatus.READY) {
                throw new InvalidPlanningStateException(
                        "Operation must be in READY status to be scheduled, but was: " + operation.getStatus()
                );
            }

            // 3. Comprobar que no existe schedule activo
            if (operationScheduleRepository.existsActiveByOperationId(operation.getId())) {
                throw new InvalidPlanningStateException("Operation already has an active schedule");
            }

            // 4. Validar fecha
            LocalDate today = LocalDate.now(clock);
            if (cmd.scheduledDate().isBefore(today)) {
                throw new InvalidPlanningDateException("Scheduled date cannot be in the past: " + cmd.scheduledDate());
            }

            // 5. Cargar y bloquear Workstation target
            Workstation workstation = workstationRepository.findByIdForUpdate(cmd.workstationId())
                    .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + cmd.workstationId()));

            // 6. Validar estado de Workstation
            if (workstation.getStatus() != WorkstationStatus.ACTIVA) {
                throw new WorkstationNotAvailableException("Workstation is not active: " + workstation.getStatus());
            }

            // 7. Cargar y validar Shift
            Shift shift = shiftRepository.findById(cmd.shiftId())
                    .orElseThrow(() -> new NoSuchElementException("Shift not found: " + cmd.shiftId()));
            if (!shift.isActive()) {
                throw new InvalidShiftException("Shift is inactive: " + cmd.shiftId());
            }

            // 8. Validar Same Plant
            UUID opPlantId = operation.getHp().getWorkOrder().getPlant().getId();
            UUID wsPlantId = workstation.getArea().getPlant().getId();
            if (!opPlantId.equals(wsPlantId)) {
                throw new PlanningOrganizationalConsistencyException(
                        "Operation plant " + opPlantId + " does not match workstation plant " + wsPlantId
                );
            }

            // 9. Validar Shift Company
            UUID woCompanyId = operation.getHp().getWorkOrder().getCompany().getId();
            UUID shiftCompanyId = shift.getCompany().getId();
            if (!woCompanyId.equals(shiftCompanyId)) {
                throw new PlanningOrganizationalConsistencyException(
                        "Shift company " + shiftCompanyId + " does not match work order company " + woCompanyId
                );
            }

            // 10. Validar compatibilidad técnica
            compatibilityEvaluator.validateCompatibility(operation, workstation);

            // 11. Calcular y validar posicion en cola
            List<OperationSchedule> currentQueue = operationScheduleRepository.findActiveQueue(
                    workstation.getId(), cmd.scheduledDate(), shift.getId()
            );
            int currentQueueSize = currentQueue.size();
            int targetPos;
            if (cmd.requestedQueuePosition() == null) {
                targetPos = currentQueueSize + 1;
            } else {
                targetPos = cmd.requestedQueuePosition();
                queueService.validateRequestedPosition(targetPos, currentQueueSize);
            }

            Instant now = Instant.now(clock);

            // 12. Abrir espacio en la cola usando Two-Phase Positive Offset si la insercion no es append
            if (targetPos <= currentQueueSize) {
                queueService.openQueueSlot(workstation.getId(), cmd.scheduledDate(), shift.getId(), targetPos, now);
            }

            // 13. Cargar usuario auditor
            User actor = userRepository.findById(cmd.actorUserId())
                    .orElseThrow(() -> new NoSuchElementException("User not found: " + cmd.actorUserId()));

            // 14. Crear OperationSchedule SCHEDULED
            OperationSchedule schedule = new OperationSchedule(
                    UUID.randomUUID(), operation, workstation, shift, null,
                    cmd.scheduledDate(), targetPos, actor, now, now, now
            );
            operationScheduleRepository.save(schedule);

            // 15. Actualizar status de Operation: READY -> SCHEDULED
            operation.setStatus(OperationStatus.SCHEDULED);
            operation.setUpdatedAt(now);
            operationRepository.save(operation);

            operationScheduleRepository.flush();
            return schedule;
        } catch (OptimisticLockException | OptimisticLockingFailureException e) {
            throw new ConcurrentMutationException("The operation or schedule was modified concurrently", e);
        }
    }

    public OperationSchedule rescheduleOperation(RescheduleOperationCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Objects.requireNonNull(cmd.activeScheduleId(), "activeScheduleId must not be null");
        Objects.requireNonNull(cmd.targetWorkstationId(), "targetWorkstationId must not be null");
        Objects.requireNonNull(cmd.targetShiftId(), "targetShiftId must not be null");
        Objects.requireNonNull(cmd.targetScheduledDate(), "targetScheduledDate must not be null");
        Objects.requireNonNull(cmd.actorUserId(), "actorUserId must not be null");

        if (cmd.reason() == null || cmd.reason().trim().isEmpty()) {
            throw new IllegalArgumentException("Reschedule reason must not be blank");
        }
        String normalizedReason = cmd.reason().trim();
        if (normalizedReason.length() > 255) {
            throw new IllegalArgumentException("Reschedule reason must not exceed 255 characters");
        }

        LocalDate today = LocalDate.now(clock);
        if (cmd.targetScheduledDate().isBefore(today)) {
            throw new InvalidPlanningDateException("Target scheduled date cannot be in the past: " + cmd.targetScheduledDate());
        }

        try {
            // 1. Locator pre-lock unicamente para descubrir el operationId (proyeccion escalar)
            UUID operationId = operationScheduleRepository.findOperationIdByScheduleId(cmd.activeScheduleId())
                    .or(() -> operationScheduleRepository.findById(cmd.activeScheduleId()).map(s -> s.getOperation().getId()))
                    .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + cmd.activeScheduleId()));

            // 2. Lock Operation
            Operation operation = operationRepository.findByIdForUpdate(operationId)
                    .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));

            // 3. Consultar schedule ACTIVO post-lock
            OperationSchedule activeSchedule = operationScheduleRepository.findActiveByOperationId(operationId)
                    .orElseThrow(() -> new InvalidPlanningStateException(
                            "Operation " + operationId + " does not have an active schedule (requested schedule " + cmd.activeScheduleId() + " is not active)"
                    ));

            // 4. Exigir que el schedule activo coincida con el ID solicitado y estados SCHEDULED
            if (!activeSchedule.getId().equals(cmd.activeScheduleId())) {
                throw new InvalidPlanningStateException(
                        "Requested schedule " + cmd.activeScheduleId() + " is no longer active for operation " + operationId
                );
            }
            if (activeSchedule.getStatus() != OperationScheduleStatus.SCHEDULED) {
                throw new InvalidPlanningStateException(
                        "Schedule must be in SCHEDULED status to reschedule, but was: " + activeSchedule.getStatus()
                );
            }
            if (operation.getStatus() != OperationStatus.SCHEDULED) {
                throw new InvalidPlanningStateException(
                        "Operation must be in SCHEDULED status to reschedule, but was: " + operation.getStatus()
                );
            }

            // 5. Determinar Workstations y bloquear en orden determinista de UUID para prevenir deadlocks
            UUID sourceWsId = activeSchedule.getWorkstation().getId();
            UUID targetWsId = cmd.targetWorkstationId();
            lockWorkstationsDeterministically(sourceWsId, targetWsId);

            // 6. Cargar y validar target Workstation
            Workstation targetWorkstation = workstationRepository.findById(targetWsId)
                    .orElseThrow(() -> new NoSuchElementException("Target workstation not found: " + targetWsId));
            if (targetWorkstation.getStatus() != WorkstationStatus.ACTIVA) {
                throw new WorkstationNotAvailableException("Target workstation is not active: " + targetWorkstation.getStatus());
            }

            // 7. Cargar y validar target Shift
            Shift targetShift = shiftRepository.findById(cmd.targetShiftId())
                    .orElseThrow(() -> new NoSuchElementException("Target shift not found: " + cmd.targetShiftId()));
            if (!targetShift.isActive()) {
                throw new InvalidShiftException("Target shift is inactive: " + cmd.targetShiftId());
            }

            // 8. Validar Same Plant
            UUID opPlantId = operation.getHp().getWorkOrder().getPlant().getId();
            UUID targetWsPlantId = targetWorkstation.getArea().getPlant().getId();
            if (!opPlantId.equals(targetWsPlantId)) {
                throw new PlanningOrganizationalConsistencyException(
                        "Operation plant " + opPlantId + " does not match target workstation plant " + targetWsPlantId
                );
            }

            // 9. Validar Shift Company
            UUID woCompanyId = operation.getHp().getWorkOrder().getCompany().getId();
            UUID targetShiftCompanyId = targetShift.getCompany().getId();
            if (!woCompanyId.equals(targetShiftCompanyId)) {
                throw new PlanningOrganizationalConsistencyException(
                        "Target shift company " + targetShiftCompanyId + " does not match work order company " + woCompanyId
                );
            }

            // 10. Validar compatibilidad tecnica
            compatibilityEvaluator.validateCompatibility(operation, targetWorkstation);

            Instant now = Instant.now(clock);
            User actor = userRepository.findById(cmd.actorUserId())
                    .orElseThrow(() -> new NoSuchElementException("User not found: " + cmd.actorUserId()));

            int vacatedPosition = activeSchedule.getQueuePosition();
            LocalDate sourceDate = activeSchedule.getScheduledDate();
            UUID sourceShiftId = activeSchedule.getShift().getId();

            // 11. Cerrar schedule actual: SCHEDULED -> RESCHEDULED
            activeSchedule.markRescheduled(actor, now, normalizedReason, now);
            operationScheduleRepository.save(activeSchedule);
            operationScheduleRepository.flush(); // libera uq_operation_schedules_active_op y posicion en cola origen

            // 12. Compactar cola origen
            queueService.compactQueue(sourceWsId, sourceDate, sourceShiftId, vacatedPosition, now);

            // 13. Determinar posicion en cola destino y abrir espacio
            List<OperationSchedule> targetQueue = operationScheduleRepository.findActiveQueue(
                    targetWsId, cmd.targetScheduledDate(), targetShift.getId()
            );
            int targetQueueSize = targetQueue.size();
            int targetPos;
            if (cmd.targetQueuePosition() == null) {
                targetPos = targetQueueSize + 1;
            } else {
                targetPos = cmd.targetQueuePosition();
                queueService.validateRequestedPosition(targetPos, targetQueueSize);
            }

            if (targetPos <= targetQueueSize) {
                queueService.openQueueSlot(targetWsId, cmd.targetScheduledDate(), targetShift.getId(), targetPos, now);
            }

            // 14. Crear nuevo OperationSchedule SCHEDULED con previousSchedule = activeSchedule
            OperationSchedule newSchedule = new OperationSchedule(
                    UUID.randomUUID(), operation, targetWorkstation, targetShift, activeSchedule,
                    cmd.targetScheduledDate(), targetPos, actor, now, now, now
            );
            operationScheduleRepository.save(newSchedule);

            // 15. Operation permanece SCHEDULED
            operation.setUpdatedAt(now);
            operationRepository.save(operation);

            operationScheduleRepository.flush();
            return newSchedule;
        } catch (OptimisticLockException | OptimisticLockingFailureException e) {
            throw new ConcurrentMutationException("The operation or schedule was modified concurrently", e);
        }
    }

    public OperationSchedule cancelSchedule(CancelScheduleCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Objects.requireNonNull(cmd.scheduleId(), "scheduleId must not be null");
        Objects.requireNonNull(cmd.actorUserId(), "actorUserId must not be null");

        if (cmd.reason() == null || cmd.reason().trim().isEmpty()) {
            throw new IllegalArgumentException("Cancellation reason must not be blank");
        }
        String normalizedReason = cmd.reason().trim();
        if (normalizedReason.length() > 255) {
            throw new IllegalArgumentException("Cancellation reason must not exceed 255 characters");
        }

        try {
            // 1. Locator pre-lock unicamente para descubrir el operationId (proyeccion escalar)
            UUID operationId = operationScheduleRepository.findOperationIdByScheduleId(cmd.scheduleId())
                    .or(() -> operationScheduleRepository.findById(cmd.scheduleId()).map(s -> s.getOperation().getId()))
                    .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + cmd.scheduleId()));

            // 2. Lock Operation
            Operation operation = operationRepository.findByIdForUpdate(operationId)
                    .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));

            // 3. Consultar schedule ACTIVO post-lock
            OperationSchedule activeSchedule = operationScheduleRepository.findActiveByOperationId(operationId)
                    .orElseThrow(() -> new InvalidPlanningStateException(
                            "Operation " + operationId + " does not have an active schedule (requested schedule " + cmd.scheduleId() + " is not active)"
                    ));

            // 4. Exigir que el schedule activo coincida con el ID solicitado y status SCHEDULED
            if (!activeSchedule.getId().equals(cmd.scheduleId())) {
                throw new InvalidPlanningStateException(
                        "Requested schedule " + cmd.scheduleId() + " is no longer active for operation " + operationId
                );
            }
            if (activeSchedule.getStatus() != OperationScheduleStatus.SCHEDULED) {
                throw new InvalidPlanningStateException(
                        "Only SCHEDULED schedules can be cancelled, but was: " + activeSchedule.getStatus()
                );
            }
            if (operation.getStatus() != OperationStatus.SCHEDULED) {
                throw new InvalidPlanningStateException(
                        "Operation must be in SCHEDULED status to cancel schedule, but was: " + operation.getStatus()
                );
            }

            // 5. Lock Workstation
            workstationRepository.findByIdForUpdate(activeSchedule.getWorkstation().getId());

            Instant now = Instant.now(clock);
            User actor = userRepository.findById(cmd.actorUserId())
                    .orElseThrow(() -> new NoSuchElementException("User not found: " + cmd.actorUserId()));

            int vacatedPosition = activeSchedule.getQueuePosition();
            UUID wsId = activeSchedule.getWorkstation().getId();
            LocalDate date = activeSchedule.getScheduledDate();
            UUID shiftId = activeSchedule.getShift().getId();

            // 6. Schedule: SCHEDULED -> CANCELLED
            activeSchedule.markCancelled(actor, now, normalizedReason, now);
            operationScheduleRepository.save(activeSchedule);
            operationScheduleRepository.flush(); // libera queue position y active op

            // 7. Compactar cola origen
            queueService.compactQueue(wsId, date, shiftId, vacatedPosition, now);

            // 8. Operation: SCHEDULED -> READY
            operation.setStatus(OperationStatus.READY);
            operation.setUpdatedAt(now);
            operationRepository.save(operation);

            operationScheduleRepository.flush();
            return activeSchedule;
        } catch (OptimisticLockException | OptimisticLockingFailureException e) {
            throw new ConcurrentMutationException("The operation or schedule was modified concurrently", e);
        }
    }

    public void reorderQueue(ReorderQueueCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        Objects.requireNonNull(cmd.workstationId(), "workstationId must not be null");
        Objects.requireNonNull(cmd.scheduledDate(), "scheduledDate must not be null");
        Objects.requireNonNull(cmd.shiftId(), "shiftId must not be null");

        // 1. Lock Workstation
        workstationRepository.findByIdForUpdate(cmd.workstationId())
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + cmd.workstationId()));

        // 2. Reordenar cola via Two-Phase Positive Offset
        Instant now = Instant.now(clock);
        try {
            queueService.reorderQueue(cmd.workstationId(), cmd.scheduledDate(), cmd.shiftId(), cmd.orderedScheduleIds(), now);
        } catch (OptimisticLockException | OptimisticLockingFailureException e) {
            throw new ConcurrentMutationException("Queue items were modified concurrently during reorder", e);
        }
    }

    void lockWorkstationsDeterministically(UUID wsA, UUID wsB) {
        if (wsA.equals(wsB)) {
            workstationRepository.findByIdForUpdate(wsA);
        } else {
            UUID first = wsA.compareTo(wsB) < 0 ? wsA : wsB;
            UUID second = wsA.compareTo(wsB) < 0 ? wsB : wsA;
            workstationRepository.findByIdForUpdate(first);
            workstationRepository.findByIdForUpdate(second);
        }
    }
}
