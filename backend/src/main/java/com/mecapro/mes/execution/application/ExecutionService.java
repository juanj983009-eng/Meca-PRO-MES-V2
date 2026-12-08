package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.ExecutionPhysicalContext;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionScheduleStateException;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionStateException;
import com.mecapro.mes.execution.domain.exception.InvalidProcessedQuantityException;
import com.mecapro.mes.execution.domain.exception.MachineNotAvailableException;
import com.mecapro.mes.execution.domain.exception.OperatorWorkerNotFoundException;
import com.mecapro.mes.execution.domain.exception.ResourceBusyException;
import com.mecapro.mes.execution.domain.exception.WorkstationBusyException;
import com.mecapro.mes.execution.domain.exception.WorkstationMismatchException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.QueueService;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class ExecutionService {

    private final OperationRepository operationRepository;
    private final OperationScheduleRepository operationScheduleRepository;
    private final OperationExecutionRepository operationExecutionRepository;
    private final WorkstationRepository workstationRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final DeviceRepository deviceRepository;
    private final HpRepository hpRepository;
    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;
    private final DeviceContextResolver deviceContextResolver;
    private final ExecutionPhysicalContextService physicalContextService;
    private final QueueService queueService;
    private final PolicyService policyService;
    private final DowntimeEventRepository downtimeEventRepository;
    private final Clock clock;

    public ExecutionService(
            OperationRepository operationRepository,
            OperationScheduleRepository operationScheduleRepository,
            OperationExecutionRepository operationExecutionRepository,
            WorkstationRepository workstationRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            DeviceRepository deviceRepository,
            HpRepository hpRepository,
            WorkOrderRepository workOrderRepository,
            UserRepository userRepository,
            DeviceContextResolver deviceContextResolver,
            ExecutionPhysicalContextService physicalContextService,
            QueueService queueService,
            PolicyService policyService,
            DowntimeEventRepository downtimeEventRepository,
            Clock clock
    ) {
        this.operationRepository = Objects.requireNonNull(operationRepository, "operationRepository must not be null");
        this.operationScheduleRepository = Objects.requireNonNull(operationScheduleRepository, "operationScheduleRepository must not be null");
        this.operationExecutionRepository = Objects.requireNonNull(operationExecutionRepository, "operationExecutionRepository must not be null");
        this.workstationRepository = Objects.requireNonNull(workstationRepository, "workstationRepository must not be null");
        this.machineRepository = Objects.requireNonNull(machineRepository, "machineRepository must not be null");
        this.machineAssignmentRepository = Objects.requireNonNull(machineAssignmentRepository, "machineAssignmentRepository must not be null");
        this.deviceRepository = Objects.requireNonNull(deviceRepository, "deviceRepository must not be null");
        this.hpRepository = Objects.requireNonNull(hpRepository, "hpRepository must not be null");
        this.workOrderRepository = Objects.requireNonNull(workOrderRepository, "workOrderRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.deviceContextResolver = Objects.requireNonNull(deviceContextResolver, "deviceContextResolver must not be null");
        this.physicalContextService = Objects.requireNonNull(physicalContextService, "physicalContextService must not be null");
        this.queueService = Objects.requireNonNull(queueService, "queueService must not be null");
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.downtimeEventRepository = Objects.requireNonNull(downtimeEventRepository, "downtimeEventRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public OperationExecution startExecution(StartExecutionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID scheduleId = cmd.scheduleId();
        String rawToken = cmd.rawDeviceToken();
        Authentication auth = cmd.authentication();
        Instant now = Instant.now(clock);

        // 0. Resolver identidad del operario server-side
        User user = resolveAuthenticatedUser(auth);
        Worker worker = user.getWorker();
        if (worker == null || !worker.isActive()) {
            throw new OperatorWorkerNotFoundException("Authenticated user " + user.getUsername() + " does not have an active worker assigned");
        }

        // 1. Locator pre-lock (proyección escalar) para no cachear entidad desactualizada
        UUID operationId = operationScheduleRepository.findOperationIdByScheduleId(scheduleId)
                .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + scheduleId));

        // 2. Lock Operation (PESSIMISTIC_WRITE)
        Operation operation = operationRepository.findByIdForUpdate(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));

        // 3. Lock OperationSchedule (PESSIMISTIC_WRITE) y revalidar status
        OperationSchedule schedule = operationScheduleRepository.findByIdForUpdate(scheduleId)
                .orElseThrow(() -> new NoSuchElementException("Schedule not found: " + scheduleId));

        if (schedule.getStatus() != OperationScheduleStatus.SCHEDULED) {
            throw new InvalidExecutionScheduleStateException(
                    "Schedule " + scheduleId + " cannot be executed because status is " + schedule.getStatus() + " (expected: SCHEDULED)"
            );
        }
        if (operation.getStatus() != OperationStatus.SCHEDULED) {
            throw new InvalidExecutionScheduleStateException(
                    "Operation " + operationId + " cannot be executed because status is " + operation.getStatus() + " (expected: SCHEDULED)"
            );
        }

        Hp hp = operation.getHp();
        if (hp.getStatus() != HpStatus.PLANNED && hp.getStatus() != HpStatus.IN_PRODUCTION) {
            throw new InvalidExecutionStateException(
                    "Hp " + hp.getCode() + " status is " + hp.getStatus() + " (expected: PLANNED or IN_PRODUCTION)"
            );
        }

        // 4. Lock Workstation (PESSIMISTIC_WRITE)
        Workstation workstation = workstationRepository.findByIdForUpdate(schedule.getWorkstation().getId())
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + schedule.getWorkstation().getId()));

        // Validación de scope y consistencia organizacional
        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        UUID woCompanyId = operation.getHp().getWorkOrder().getCompany().getId();
        if (!worker.getCompany().getId().equals(woCompanyId)) {
            throw new PlanningOrganizationalConsistencyException(
                    "Worker company " + worker.getCompany().getId() + " does not match work order company " + woCompanyId
            );
        }

        // 5. Lock y revalidar Device
        Device resolvedDevice = deviceContextResolver.findDeviceByToken(rawToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Device device = deviceRepository.findByIdForUpdate(resolvedDevice.getId())
                .orElseThrow(() -> new NoSuchElementException("Device not found: " + resolvedDevice.getId()));

        DeviceAssignment devAssignment = deviceContextResolver.findActiveDeviceAssignment(device.getId())
                .orElseThrow(() -> new DeviceNotConfiguredException("Device " + device.getCode() + " is not assigned to any workstation"));

        if (!devAssignment.getWorkstation().getId().equals(workstation.getId())) {
            throw new WorkstationMismatchException(
                    "Device is assigned to workstation " + devAssignment.getWorkstation().getCode() + " but schedule belongs to " + workstation.getCode()
            );
        }

        // 6. Lock y revalidar Machine (si corresponde)
        Machine machine = null;
        if (workstation.getWorkstationType().isMachineDependent()) {
            Machine activeMachine = deviceContextResolver.findActiveMachine(workstation.getId()).orElse(null);
            if (activeMachine != null) {
                machine = machineRepository.findByIdForUpdate(activeMachine.getId()).orElse(null);
                if (machine != null) {
                    MachineAssignment machAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId()).orElse(null);
                    if (machAssignment == null || !machAssignment.getWorkstation().getId().equals(workstation.getId())) {
                        throw new MachineNotAvailableException("Machine is no longer assigned to workstation " + workstation.getCode());
                    }
                }
            }
        }

        // 7. Validación de invariantes de unicidad activa (Partial unique index guards)
        // Recurso realmente ocupado por active execution -> 409 Conflict
        if (operationExecutionRepository.findByOperationScheduleId(scheduleId).isPresent()) {
            throw new InvalidExecutionScheduleStateException("Schedule " + scheduleId + " already has an execution recorded");
        }
        if (operationExecutionRepository.findByOperationIdAndStatus(operation.getId(), OperationExecutionStatus.IN_PROGRESS).isPresent()) {
            throw new ResourceBusyException("Operation " + operation.getCode() + " already has an active execution in progress");
        }
        if (operationExecutionRepository.findByWorkstationIdAndStatus(workstation.getId(), OperationExecutionStatus.IN_PROGRESS).isPresent()) {
            throw new WorkstationBusyException("Workstation " + workstation.getCode() + " already has an active execution in progress");
        }
        if (operationExecutionRepository.findByDeviceIdAndStatus(device.getId(), OperationExecutionStatus.IN_PROGRESS).isPresent()) {
            throw new ResourceBusyException("Device " + device.getCode() + " is already in an active execution");
        }
        if (operationExecutionRepository.existsByWorkerIdAndStatus(worker.getId(), OperationExecutionStatus.IN_PROGRESS)) {
            throw new ResourceBusyException("Worker " + worker.getEmployeeCode() + " is already in an active execution");
        }
        if (machine != null && operationExecutionRepository.existsByMachineIdAndStatus(machine.getId(), OperationExecutionStatus.IN_PROGRESS)) {
            throw new ResourceBusyException("Machine " + machine.getCode() + " is already in an active execution");
        }

        // 8. Revalidación física en caliente
        // Máquina físicamente no apta (DETENIDA, EN_PRODUCCION sin active execution, MANTENIMIENTO, etc.) -> 422 Unprocessable Entity
        ExecutionPhysicalContext physicalContext = new ExecutionPhysicalContext(device, workstation, machine);
        physicalContextService.validate(physicalContext, schedule);

        // 9. Mutaciones atómicas
        int oldQueuePosition = schedule.getQueuePosition();
        schedule.markStarted(now);
        operationScheduleRepository.save(schedule);
        operationScheduleRepository.flush(); // Sale de la cola activa (status != SCHEDULED)

        queueService.compactQueue(workstation.getId(), schedule.getScheduledDate(), schedule.getShift().getId(), oldQueuePosition, now);

        OperationExecution execution = OperationExecution.start(
                UUID.randomUUID(), operation, schedule, workstation, machine, device, worker, user, schedule.getShift(), now
        );
        operationExecutionRepository.save(execution);

        operation.setStatus(OperationStatus.IN_PROGRESS);
        operation.setUpdatedAt(now);
        operationRepository.save(operation);

        if (hp.getStatus() == HpStatus.PLANNED) {
            hp.setStatus(HpStatus.IN_PRODUCTION);
            hp.setUpdatedAt(now);
            hpRepository.save(hp);
        }

        WorkOrder workOrder = hp.getWorkOrder();
        if (workOrder.getStatus() == WorkOrderStatus.CONFIRMED) {
            workOrder.setStatus(WorkOrderStatus.IN_PRODUCTION);
            workOrder.setUpdatedAt(now);
            workOrderRepository.save(workOrder);
        }

        if (machine != null) {
            machine.setOperationalStatus(OperationalStatus.EN_PRODUCCION);
            machine.setUpdatedAt(now);
            machineRepository.save(machine);
        }

        return execution;
    }

    public OperationExecution startExecution(UUID scheduleId, String rawDeviceToken, Authentication authentication) {
        return startExecution(new StartExecutionCommand(scheduleId, rawDeviceToken, authentication));
    }

    public OperationExecution completeExecution(CompleteExecutionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID executionId = cmd.executionId();
        BigDecimal processedQty = cmd.processedQty();
        String rawToken = cmd.rawDeviceToken();
        Authentication auth = cmd.authentication();
        Instant now = Instant.now(clock);

        // 0. Resolver usuario autenticado
        User user = resolveAuthenticatedUser(auth);
        Worker worker = user.getWorker();
        if (worker == null || !worker.isActive()) {
            throw new OperatorWorkerNotFoundException("Authenticated user " + user.getUsername() + " does not have an active worker assigned");
        }

        // 1. Lock OperationExecution (PESSIMISTIC_WRITE)
        OperationExecution execution = operationExecutionRepository.findByIdForUpdate(executionId)
                .orElseThrow(() -> new NoSuchElementException("Execution not found: " + executionId));

        if (execution.getStatus() != OperationExecutionStatus.IN_PROGRESS) {
            throw new InvalidExecutionStateException(
                    "Execution " + executionId + " cannot be completed because status is " + execution.getStatus() + " (expected: IN_PROGRESS)"
            );
        }

        if (downtimeEventRepository.existsActiveByExecutionId(executionId)) {
            throw new ResourceBusyException(
                    "No se puede completar una ejecución con una parada activa. Finalice la parada antes de completar la operación."
            );
        }

        // 2. Lock determinista en cascada: WorkOrder -> Operation -> Workstation
        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(execution.getOperation().getHp().getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("WorkOrder not found"));

        Operation operation = operationRepository.findByIdForUpdate(execution.getOperation().getId())
                .orElseThrow(() -> new NoSuchElementException("Operation not found"));

        Workstation workstation = workstationRepository.findByIdForUpdate(execution.getWorkstation().getId())
                .orElseThrow(() -> new NoSuchElementException("Workstation not found"));

        // 3. Verificaciones de identidad, scope y dispositivo
        if (!execution.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the user who started the execution (" + execution.getUser().getUsername() + ") can complete it");
        }

        if (!execution.getWorker().getId().equals(worker.getId())) {
            throw new AccessDeniedException("Only the worker who started the execution (" + execution.getWorker().getEmployeeCode() + ") can complete it");
        }

        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Device token header X-Device-Token is required");
        }

        Device callerDevice = deviceContextResolver.findDeviceByToken(rawToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Device lockedDevice = deviceRepository.findByIdForUpdate(callerDevice.getId())
                .orElseThrow(() -> new NoSuchElementException("Device not found"));

        if (!execution.getDevice().getId().equals(lockedDevice.getId())) {
            throw new ResourceBusyException("Device presented (" + lockedDevice.getCode() + ") does not match execution device (" + execution.getDevice().getCode() + ")");
        }

        DeviceAssignment devAssignment = deviceContextResolver.findActiveDeviceAssignment(lockedDevice.getId())
                .orElseThrow(() -> new DeviceNotConfiguredException("Device " + lockedDevice.getCode() + " is not assigned to any workstation"));

        if (!devAssignment.getWorkstation().getId().equals(workstation.getId())) {
            throw new WorkstationMismatchException(
                    "Device is assigned to workstation " + devAssignment.getWorkstation().getCode() + " but execution belongs to " + workstation.getCode()
            );
        }

        // 4. Lock Machine (si la ejecución tuvo máquina)
        Machine machine = null;
        if (execution.getMachine() != null) {
            Machine lockedMachine = machineRepository.findByIdForUpdate(execution.getMachine().getId())
                    .orElseThrow(() -> new NoSuchElementException("Machine not found"));

            MachineAssignment machAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(lockedMachine.getId())
                    .orElseThrow(() -> new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " is no longer assigned to any workstation"));

            if (!machAssignment.getWorkstation().getId().equals(execution.getWorkstation().getId())) {
                throw new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " is assigned to workstation " + machAssignment.getWorkstation().getCode() + " (expected: " + execution.getWorkstation().getCode() + ")");
            }

            if (!lockedMachine.isActive()) {
                throw new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " is inactive");
            }

            if (lockedMachine.getOperationalStatus() != OperationalStatus.EN_PRODUCCION) {
                throw new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " status is " + lockedMachine.getOperationalStatus() + " (expected: EN_PRODUCCION)");
            }

            machine = lockedMachine;
        }

        // 5. Validación contractual de cantidad procesada (targetQty: regular = hp.plannedQty, rework = reworkCycle.reworkQty)
        Hp hp = operation.getHp();
        BigDecimal targetQty = operation.getReworkCycle() != null
                ? operation.getReworkCycle().getReworkQty()
                : hp.getPlannedQty();

        if (processedQty == null || processedQty.compareTo(targetQty) != 0) {
            throw new InvalidProcessedQuantityException(
                    "Processed quantity (" + processedQty + ") must exactly match target quantity (" + targetQty + ")"
            );
        }

        // 6. Mutaciones atómicas de finalización
        execution.complete(processedQty, now);
        operationExecutionRepository.save(execution);

        if (machine != null) {
            machine.setOperationalStatus(OperationalStatus.OPERATIVA);
            machine.setUpdatedAt(now);
            machineRepository.save(machine);
        }

        operation.setStatus(OperationStatus.COMPLETED);
        operation.setUpdatedAt(now);
        operationRepository.save(operation);

        // 7. Progresión de ruta (Route progression)
        List<Operation> activeOperations = operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId());
        Optional<Operation> nextOpOpt = activeOperations.stream()
                .filter(op -> op.getSequenceNo() > operation.getSequenceNo())
                .findFirst();

        if (nextOpOpt.isPresent()) {
            Operation nextOp = nextOpOpt.get();
            if (nextOp.getStatus() == OperationStatus.PENDING) {
                nextOp.setStatus(OperationStatus.READY);
                nextOp.setUpdatedAt(now);
                operationRepository.save(nextOp);
            }
        } else {
            // Última operación de la HP concluida
            hp.setStatus(HpStatus.PRODUCTION_COMPLETED);
            hp.setUpdatedAt(now);
            hpRepository.save(hp);

            // Regla de cierre de WorkOrder con agregación de HPs no canceladas
            List<Hp> allHpsOfOrder = hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(workOrder.getId());
            List<Hp> nonCancelledHps = allHpsOfOrder.stream()
                    .filter(h -> h.getStatus() != HpStatus.CANCELLED)
                    .toList();

            boolean hasNonCancelled = !nonCancelledHps.isEmpty();
            boolean allNonCancelledCompleted = hasNonCancelled && nonCancelledHps.stream()
                    .allMatch(h -> h.getId().equals(hp.getId()) || h.getStatus() == HpStatus.PRODUCTION_COMPLETED);

            if (allNonCancelledCompleted) {
                workOrder.setStatus(WorkOrderStatus.COMPLETED);
                workOrder.setUpdatedAt(now);
                workOrderRepository.save(workOrder);
            }
        }

        if (execution.getShift() != null) {
            execution.getShift().getCode();
        }

        return execution;
    }

    public OperationExecution completeExecution(UUID executionId, BigDecimal processedQty, String rawDeviceToken, Authentication authentication) {
        return completeExecution(new CompleteExecutionCommand(executionId, processedQty, rawDeviceToken, authentication));
    }

    private User resolveAuthenticatedUser(Authentication auth) {
        if (auth == null) {
            throw new BadCredentialsException("Authentication is required");
        }
        if (auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userRepository.findById(userDetails.getId())
                    .orElseThrow(() -> new NoSuchElementException("User not found: " + userDetails.getId()));
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new NoSuchElementException("User not found: " + auth.getName()));
    }
}
