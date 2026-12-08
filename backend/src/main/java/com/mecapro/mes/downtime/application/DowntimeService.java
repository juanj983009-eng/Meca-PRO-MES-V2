package com.mecapro.mes.downtime.application;

import com.mecapro.mes.downtime.application.dto.EndDowntimeCommand;
import com.mecapro.mes.downtime.application.dto.StartDowntimeCommand;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.downtime.domain.exception.ActiveDowntimeAlreadyExistsException;
import com.mecapro.mes.downtime.domain.exception.DowntimeReasonNotActiveException;
import com.mecapro.mes.downtime.domain.exception.NoActiveDowntimeException;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionStateException;
import com.mecapro.mes.execution.domain.exception.MachineNotAvailableException;
import com.mecapro.mes.execution.domain.exception.OperatorWorkerNotFoundException;
import com.mecapro.mes.execution.domain.exception.ResourceBusyException;
import com.mecapro.mes.execution.domain.exception.WorkstationMismatchException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class DowntimeService {

    private final OperationExecutionRepository operationExecutionRepository;
    private final DowntimeEventRepository downtimeEventRepository;
    private final DowntimeReasonRepository downtimeReasonRepository;
    private final WorkstationRepository workstationRepository;
    private final DeviceRepository deviceRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final UserRepository userRepository;
    private final DeviceContextResolver deviceContextResolver;
    private final PolicyService policyService;
    private final Clock clock;

    public DowntimeService(
            OperationExecutionRepository operationExecutionRepository,
            DowntimeEventRepository downtimeEventRepository,
            DowntimeReasonRepository downtimeReasonRepository,
            WorkstationRepository workstationRepository,
            DeviceRepository deviceRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            UserRepository userRepository,
            DeviceContextResolver deviceContextResolver,
            PolicyService policyService,
            Clock clock
    ) {
        this.operationExecutionRepository = Objects.requireNonNull(operationExecutionRepository, "operationExecutionRepository must not be null");
        this.downtimeEventRepository = Objects.requireNonNull(downtimeEventRepository, "downtimeEventRepository must not be null");
        this.downtimeReasonRepository = Objects.requireNonNull(downtimeReasonRepository, "downtimeReasonRepository must not be null");
        this.workstationRepository = Objects.requireNonNull(workstationRepository, "workstationRepository must not be null");
        this.deviceRepository = Objects.requireNonNull(deviceRepository, "deviceRepository must not be null");
        this.machineRepository = Objects.requireNonNull(machineRepository, "machineRepository must not be null");
        this.machineAssignmentRepository = Objects.requireNonNull(machineAssignmentRepository, "machineAssignmentRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.deviceContextResolver = Objects.requireNonNull(deviceContextResolver, "deviceContextResolver must not be null");
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public DowntimeEvent startDowntime(StartDowntimeCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID executionId = cmd.executionId();
        UUID reasonId = cmd.reasonId();
        String note = cmd.note();
        String rawToken = cmd.rawDeviceToken();
        Authentication auth = cmd.authentication();
        Instant startedAt = clock.instant();

        // 0. Resolver identidad del operario server-side
        OperatorContext operator = resolveOperator(auth);

        // 1. ROOT LOCK: Lock OperationExecution (PESSIMISTIC_WRITE)
        OperationExecution execution = operationExecutionRepository.findByIdForUpdate(executionId)
                .orElseThrow(() -> new NoSuchElementException("Execution not found: " + executionId));

        if (execution.getStatus() != OperationExecutionStatus.IN_PROGRESS) {
            throw new InvalidExecutionStateException(
                    "Execution " + executionId + " cannot start downtime because status is " + execution.getStatus() + " (expected: IN_PROGRESS)"
            );
        }

        // 2. Active downtime guard
        if (downtimeEventRepository.existsActiveByExecutionId(executionId)) {
            throw new ActiveDowntimeAlreadyExistsException(
                    "Execution " + executionId + " already has an active downtime in progress"
            );
        }

        // 3. Validar DowntimeReason
        DowntimeReason reason = downtimeReasonRepository.findById(reasonId)
                .orElseThrow(() -> new NoSuchElementException("Downtime reason not found: " + reasonId));

        if (!reason.isActive()) {
            throw new DowntimeReasonNotActiveException(
                    "Downtime reason " + reason.getCode() + " is inactive"
            );
        }

        // 4. Lock Workstation (PESSIMISTIC_WRITE) y validaciones de scope / ownership
        Workstation workstation = lockAndValidateWorkstation(execution, operator.user(), operator.worker(), auth, "start downtime");

        // 5. Lock y revalidar Device
        lockAndValidateDevice(execution, rawToken, workstation);

        // 6. Lock y transicionar Machine (si la ejecución tiene máquina)
        lockAndTransitionMachine(execution, OperationalStatus.EN_PRODUCCION, OperationalStatus.DETENIDA, startedAt);

        // 7. Crear y persistir DowntimeEvent
        DowntimeEvent event = DowntimeEvent.start(
                UUID.randomUUID(),
                execution,
                reason,
                startedAt,
                note,
                operator.user()
        );
        return downtimeEventRepository.save(event);
    }

    public DowntimeEvent startDowntime(UUID executionId, UUID reasonId, String note, String rawDeviceToken, Authentication authentication) {
        return startDowntime(new StartDowntimeCommand(executionId, reasonId, note, rawDeviceToken, authentication));
    }

    public DowntimeEvent endDowntime(EndDowntimeCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID downtimeId = cmd.downtimeId();
        String rawToken = cmd.rawDeviceToken();
        Authentication auth = cmd.authentication();
        Instant endedAt = clock.instant();

        // 0. Resolver usuario autenticado
        OperatorContext operator = resolveOperator(auth);

        // 1. Lectura inicial NO MUTANTE para resolver executionId sin adjuntar la entidad a la sesión
        UUID executionId = downtimeEventRepository.findOperationExecutionIdById(downtimeId)
                .orElseThrow(() -> new NoSuchElementException("Downtime event not found: " + downtimeId));

        // 2. ROOT LOCK: Lock OperationExecution (PESSIMISTIC_WRITE)
        OperationExecution execution = operationExecutionRepository.findByIdForUpdate(executionId)
                .orElseThrow(() -> new NoSuchElementException("Execution not found: " + executionId));

        if (execution.getStatus() != OperationExecutionStatus.IN_PROGRESS) {
            throw new InvalidExecutionStateException(
                    "Execution " + executionId + " cannot end downtime because status is " + execution.getStatus() + " (expected: IN_PROGRESS)"
            );
        }

        // 3. Re-leer y bloquear DowntimeEvent bajo el root lock
        DowntimeEvent event = downtimeEventRepository.findByIdForUpdate(downtimeId)
                .orElseThrow(() -> new NoSuchElementException("Downtime event not found: " + downtimeId));

        if (!event.getOperationExecution().getId().equals(executionId)) {
            throw new InvalidExecutionStateException("Downtime event " + downtimeId + " does not belong to execution " + executionId);
        }

        if (!event.isActive()) {
            throw new NoActiveDowntimeException("Downtime event " + downtimeId + " is already closed");
        }

        // 4. Lock Workstation (PESSIMISTIC_WRITE) y validaciones de scope / ownership
        Workstation workstation = lockAndValidateWorkstation(execution, operator.user(), operator.worker(), auth, "end downtime");

        // 5. Lock y revalidar Device
        lockAndValidateDevice(execution, rawToken, workstation);

        // 6. Lock y transicionar Machine (si la ejecución tiene máquina)
        lockAndTransitionMachine(execution, OperationalStatus.DETENIDA, OperationalStatus.EN_PRODUCCION, endedAt);

        // 7. Cerrar y persistir DowntimeEvent
        event.end(endedAt, operator.user());
        DowntimeEvent savedEvent = downtimeEventRepository.save(event);

        // Initialize lazy associations while transaction is open
        savedEvent.getReason().getCode();
        savedEvent.getStartedByUser().getUsername();

        return savedEvent;
    }

    public DowntimeEvent endDowntime(UUID downtimeId, String rawDeviceToken, Authentication authentication) {
        return endDowntime(new EndDowntimeCommand(downtimeId, rawDeviceToken, authentication));
    }

    private record OperatorContext(User user, Worker worker) {}

    private OperatorContext resolveOperator(Authentication auth) {
        User user = resolveAuthenticatedUser(auth);
        Worker worker = user.getWorker();
        if (worker == null || !worker.isActive()) {
            throw new OperatorWorkerNotFoundException(
                    "Authenticated user " + user.getUsername() + " does not have an active worker assigned"
            );
        }
        return new OperatorContext(user, worker);
    }

    private Workstation lockAndValidateWorkstation(
            OperationExecution execution,
            User user,
            Worker worker,
            Authentication auth,
            String actionDescription
    ) {
        Workstation workstation = workstationRepository.findByIdForUpdate(execution.getWorkstation().getId())
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + execution.getWorkstation().getId()));

        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        if (!execution.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException(
                    "Only the user who started the execution (" + execution.getUser().getUsername() + ") can " + actionDescription
            );
        }

        if (!execution.getWorker().getId().equals(worker.getId())) {
            throw new AccessDeniedException(
                    "Only the worker who started the execution (" + execution.getWorker().getEmployeeCode() + ") can " + actionDescription
            );
        }

        return workstation;
    }

    private Device lockAndValidateDevice(OperationExecution execution, String rawToken, Workstation workstation) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Device token header X-Device-Token is required");
        }

        Device callerDevice = deviceContextResolver.findDeviceByToken(rawToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Device lockedDevice = deviceRepository.findByIdForUpdate(callerDevice.getId())
                .orElseThrow(() -> new NoSuchElementException("Device not found: " + callerDevice.getId()));

        if (!execution.getDevice().getId().equals(lockedDevice.getId())) {
            throw new ResourceBusyException(
                    "Device presented (" + lockedDevice.getCode() + ") does not match execution device (" + execution.getDevice().getCode() + ")"
            );
        }

        DeviceAssignment devAssignment = deviceContextResolver.findActiveDeviceAssignment(lockedDevice.getId())
                .orElseThrow(() -> new DeviceNotConfiguredException("Device " + lockedDevice.getCode() + " is not assigned to any workstation"));

        if (!devAssignment.getWorkstation().getId().equals(workstation.getId())) {
            throw new WorkstationMismatchException(
                    "Device is assigned to workstation " + devAssignment.getWorkstation().getCode() + " but execution belongs to " + workstation.getCode()
            );
        }

        return lockedDevice;
    }

    private Machine lockAndTransitionMachine(
            OperationExecution execution,
            OperationalStatus expectedStatus,
            OperationalStatus targetStatus,
            Instant timestamp
    ) {
        if (execution.getMachine() == null) {
            return null;
        }

        Machine lockedMachine = machineRepository.findByIdForUpdate(execution.getMachine().getId())
                .orElseThrow(() -> new NoSuchElementException("Machine not found: " + execution.getMachine().getId()));

        MachineAssignment machAssignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(lockedMachine.getId())
                .orElseThrow(() -> new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " is no longer assigned to any workstation"));

        if (!machAssignment.getWorkstation().getId().equals(execution.getWorkstation().getId())) {
            throw new MachineNotAvailableException(
                    "Machine " + lockedMachine.getCode() + " is assigned to workstation " + machAssignment.getWorkstation().getCode() + " (expected: " + execution.getWorkstation().getCode() + ")"
            );
        }

        if (!lockedMachine.isActive()) {
            throw new MachineNotAvailableException("Machine " + lockedMachine.getCode() + " is inactive");
        }

        if (lockedMachine.getOperationalStatus() != expectedStatus) {
            throw new MachineNotAvailableException(
                    "Machine " + lockedMachine.getCode() + " status is " + lockedMachine.getOperationalStatus() + " (expected: " + expectedStatus + ")"
            );
        }

        lockedMachine.setOperationalStatus(targetStatus);
        lockedMachine.setUpdatedAt(timestamp);
        return machineRepository.save(lockedMachine);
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
