package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.domain.ExecutionPhysicalContext;
import com.mecapro.mes.execution.domain.exception.DeviceInactiveException;
import com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException;
import com.mecapro.mes.execution.domain.exception.ExecutionIncompatibleResourceException;
import com.mecapro.mes.execution.domain.exception.ExecutionTooEarlyException;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionScheduleStateException;
import com.mecapro.mes.execution.domain.exception.MachineNotAvailableException;
import com.mecapro.mes.execution.domain.exception.MachineRequiredException;
import com.mecapro.mes.execution.domain.exception.WorkstationMismatchException;
import com.mecapro.mes.execution.domain.exception.WorkstationNotActiveException;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.planning.application.WorkstationCompatibilityEvaluator;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.planning.domain.exception.InvalidShiftException;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de aplicación responsable de la resolución y revalidación física
 * de DeviceContext y precondiciones operacionales para la ejecución de una
 * programación de operación (OperationSchedule).
 *
 * Totalmente libre de efectos secundarios sobre el estado de entidades o de base de datos.
 */
@Service
@Transactional(readOnly = true)
public class ExecutionPhysicalContextService {

    private final DeviceContextResolver deviceContextResolver;
    private final WorkstationCompatibilityEvaluator compatibilityEvaluator;
    private final Clock clock;

    public ExecutionPhysicalContextService(
            DeviceContextResolver deviceContextResolver,
            WorkstationCompatibilityEvaluator compatibilityEvaluator,
            Clock clock
    ) {
        this.deviceContextResolver = Objects.requireNonNull(deviceContextResolver, "deviceContextResolver must not be null");
        this.compatibilityEvaluator = Objects.requireNonNull(compatibilityEvaluator, "compatibilityEvaluator must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Resuelve el contexto físico actual a partir del token del terminal (X-Device-Token).
     *
     * Invariantes validadas:
     * A. Token sintácticamente válido y existente en el sistema.
     * B. Dispositivo en estado ACTIVE.
     * C. Dispositivo con asignación activa (DeviceAssignment vigente) a un puesto de trabajo.
     * D. Estación de trabajo en estado ACTIVA.
     * E. Máquina asignada activa a la estación (si existe).
     *
     * @param rawToken Token en texto plano proveniente de la cabecera X-Device-Token.
     * @return ExecutionPhysicalContext resuelto inmutable.
     */
    public ExecutionPhysicalContext resolveContext(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Device token header X-Device-Token is required");
        }

        Device device = deviceContextResolver.findDeviceByToken(rawToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        if (device.getStatus() != DeviceStatus.ACTIVE) {
            throw new DeviceInactiveException("Device " + device.getCode() + " is inactive (status: " + device.getStatus() + ")");
        }

        Optional<DeviceAssignment> assignmentOpt = deviceContextResolver.findActiveDeviceAssignment(device.getId());
        if (assignmentOpt.isEmpty()) {
            throw new DeviceNotConfiguredException("Device " + device.getCode() + " is not assigned to any workstation");
        }

        Workstation workstation = assignmentOpt.get().getWorkstation();
        if (workstation.getStatus() != WorkstationStatus.ACTIVA) {
            throw new WorkstationNotActiveException("Workstation " + workstation.getCode() + " is not active (status: " + workstation.getStatus() + ")");
        }

        Machine machine = deviceContextResolver.findActiveMachine(workstation.getId()).orElse(null);

        return new ExecutionPhysicalContext(device, workstation, machine);
    }

    /**
     * Valida que el contexto físico resuelto satisfaga todas las precondiciones
     * operacionales requeridas para ejecutar el slot del OperationSchedule.
     *
     * Invariantes validadas:
     * F. schedule.status == SCHEDULED.
     * G. schedule.workstation.id == resolved workstation.id.
     * H. schedule.scheduledDate <= LocalDate.now(clock) (rechaza fechas futuras, permite hoy y vencidas).
     * I. schedule tiene Shift activo y consistente a nivel organizacional (planta y empresa).
     * K. Para workstation dependiente de máquina (MAQUINA_CNC, MAQUINA_CONVENCIONAL):
     *    debe existir Machine activa asignada.
     * L. La Machine asignada debe estar en estado estrictamente OPERATIVA
     *    (se rechazan EN_PRODUCCION, DETENIDA, MANTENIMIENTO, FUERA_DE_SERVICIO).
     * M. Revalida que effectiveCapabilities (workstation + machine) satisfagan todas
     *    las requiredCapabilities de la Operation.
     * N. Para workstation que no requiere máquina: machine puede ser null.
     */
    public void validate(ExecutionPhysicalContext context, OperationSchedule schedule) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(schedule, "schedule must not be null");

        // F. schedule.status == SCHEDULED
        if (schedule.getStatus() != OperationScheduleStatus.SCHEDULED) {
            throw new InvalidExecutionScheduleStateException(
                    "Schedule " + schedule.getId() + " cannot be executed because status is " + schedule.getStatus() + " (expected: SCHEDULED)"
            );
        }

        // G. schedule.workstation.id == resolved workstation.id
        if (!schedule.getWorkstation().getId().equals(context.workstation().getId())) {
            throw new WorkstationMismatchException(
                    "Schedule workstation " + schedule.getWorkstation().getCode() + " does not match device workstation " + context.workstation().getCode()
            );
        }

        // H. schedule.scheduledDate <= LocalDate.now(clock)
        LocalDate today = LocalDate.now(clock);
        if (schedule.getScheduledDate().isAfter(today)) {
            throw new ExecutionTooEarlyException(
                    "Schedule date " + schedule.getScheduledDate() + " is in the future (today is " + today + ")"
            );
        }

        // I. Shift válido y contexto organizacional consistente
        Shift shift = schedule.getShift();
        if (shift == null || !shift.isActive()) {
            throw new InvalidShiftException("Schedule shift is missing or inactive");
        }

        Operation operation = schedule.getOperation();
        UUID opPlantId = operation.getHp().getWorkOrder().getPlant().getId();
        UUID wsPlantId = context.workstation().getArea().getPlant().getId();
        if (!opPlantId.equals(wsPlantId)) {
            throw new PlanningOrganizationalConsistencyException(
                    "Operation plant " + opPlantId + " does not match workstation plant " + wsPlantId
            );
        }

        UUID woCompanyId = operation.getHp().getWorkOrder().getCompany().getId();
        UUID shiftCompanyId = shift.getCompany().getId();
        if (!woCompanyId.equals(shiftCompanyId)) {
            throw new PlanningOrganizationalConsistencyException(
                    "Shift company " + shiftCompanyId + " does not match work order company " + woCompanyId
            );
        }

        // K & L. Validar máquina para estaciones dependientes de máquina
        boolean isMachineDependent = context.workstation().getWorkstationType().isMachineDependent();
        if (isMachineDependent) {
            if (context.machine() == null) {
                throw new MachineRequiredException(
                        "Workstation " + context.workstation().getCode() + " requires an active machine assigned"
                );
            }
            if (!context.machine().isActive()) {
                throw new MachineNotAvailableException(
                        "Machine " + context.machine().getCode() + " is inactive"
                );
            }
            if (context.machine().getOperationalStatus() != OperationalStatus.OPERATIVA) {
                throw new MachineNotAvailableException(
                        "Machine " + context.machine().getCode() + " is not OPERATIVA (current status: " + context.machine().getOperationalStatus() + ")"
                );
            }
        }

        // M. Revalidar capabilities requeridas por la operación
        try {
            compatibilityEvaluator.validateRequiredCapabilities(operation, context.workstation(), context.machine());
        } catch (IncompatibleWorkstationException e) {
            throw new ExecutionIncompatibleResourceException(e.getMessage());
        }
    }

    /**
     * Resuelve el contexto físico y valida todas las precondiciones operacionales
     * en un único paso atómico.
     *
     * @param rawToken Token del dispositivo (X-Device-Token).
     * @param schedule Programación de operación seleccionada.
     * @return ExecutionPhysicalContext validado.
     */
    public ExecutionPhysicalContext validate(String rawToken, OperationSchedule schedule) {
        ExecutionPhysicalContext context = resolveContext(rawToken);
        validate(context, schedule);
        return context;
    }
}
