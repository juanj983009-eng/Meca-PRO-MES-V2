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
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.planning.application.WorkstationCompatibilityEvaluator;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.planning.domain.exception.InvalidShiftException;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExecutionPhysicalContextService Unit Tests")
class ExecutionPhysicalContextServiceTest {

    @Mock
    private DeviceContextResolver deviceContextResolver;

    @Mock
    private WorkstationCompatibilityEvaluator compatibilityEvaluator;

    private Clock clock;
    private ExecutionPhysicalContextService service;

    private final LocalDate today = LocalDate.of(2026, 9, 19);
    private final Instant fixedInstant = today.atStartOfDay().toInstant(ZoneOffset.UTC);

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstationCnc;
    private Workstation workstationManual;
    private Machine machineOperativa;
    private Device deviceActive;
    private DeviceAssignment deviceAssignmentCnc;
    private Shift shift;
    private OperationSchedule schedule;
    private Operation operation;
    private Hp hp;
    private WorkOrder workOrder;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(fixedInstant, ZoneOffset.UTC);
        service = new ExecutionPhysicalContextService(deviceContextResolver, compatibilityEvaluator, clock);

        Instant now = fixedInstant;
        company = new Company(UUID.randomUUID(), "CMP-01", "Company 1", "TAX-1", true, now, now);
        plant = new Plant(UUID.randomUUID(), company, "PL-01", "Plant 1", "Desc", "Loc", com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, now, now);
        area = new Area(UUID.randomUUID(), plant, "ARE-01", "Area 1", com.mecapro.mes.organization.domain.AreaType.MECANIZADO, com.mecapro.mes.organization.domain.AreaStatus.ACTIVA, now, now);

        workstationCnc = new Workstation(
                UUID.randomUUID(), area, "WS-CNC-01", "CNC Station",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        );

        workstationManual = new Workstation(
                UUID.randomUUID(), area, "WS-FIN-01", "Finish Station",
                WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, now, now
        );

        machineOperativa = new Machine(
                UUID.randomUUID(), company, "MAQ-01", "Haas ST-20", "CNC",
                "Haas", "ST-20", "SN-01", OperationalStatus.OPERATIVA, true, now, now
        );

        deviceActive = new Device(
                UUID.randomUUID(), company, "TAB-01", "Tablet 1",
                DeviceType.TABLET, DeviceStatus.ACTIVE, "hash_123", now, now, now
        );

        deviceAssignmentCnc = DeviceAssignment.create(deviceActive, workstationCnc, "Initial", "admin", now);

        shift = new Shift(
                UUID.randomUUID(), company, "SH-01", "Morning Shift",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        );

        workOrder = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-01",
                UUID.randomUUID(),
                com.mecapro.mes.production.domain.WorkOrderOrigin.INTERNAL, "REF-1", "Desc",
                java.math.BigDecimal.TEN, "PIECE", now, today.plusDays(2),
                com.mecapro.mes.production.domain.WorkOrderStatus.CONFIRMED, mock(User.class), now, now
        );

        hp = new Hp(
                UUID.randomUUID(), workOrder, "HP-01", 1, java.math.BigDecimal.TEN, "PIECE",
                com.mecapro.mes.production.domain.HpPriority.NORMAL, com.mecapro.mes.production.domain.HpStatus.PLANNED,
                "HP Desc", mock(User.class), now, now
        );

        operation = new Operation(
                UUID.randomUUID(), hp, 1, "OP-01", "TORNEADO", "Desc",
                30, OperationStatus.READY, mock(User.class), now, now
        );

        schedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, shift, null,
                today, 1, mock(User.class), now, now, now
        );
    }

    @Test
    @DisplayName("A. Token válido -> contexto resuelto correctamente")
    void validTokenResolvesCompletePhysicalContext() {
        String token = "sec_dev_token_valid";
        when(deviceContextResolver.findDeviceByToken(token)).thenReturn(Optional.of(deviceActive));
        when(deviceContextResolver.findActiveDeviceAssignment(deviceActive.getId())).thenReturn(Optional.of(deviceAssignmentCnc));
        when(deviceContextResolver.findActiveMachine(workstationCnc.getId())).thenReturn(Optional.of(machineOperativa));

        ExecutionPhysicalContext context = service.resolveContext(token);

        assertThat(context.device()).isSameAs(deviceActive);
        assertThat(context.workstation()).isSameAs(workstationCnc);
        assertThat(context.machine()).isSameAs(machineOperativa);
        assertThat(context.hasMachine()).isTrue();
    }

    @Test
    @DisplayName("B. Token nulo, vacío o no encontrado es rechazado con BadCredentialsException")
    void invalidTokenThrowsBadCredentialsException() {
        assertThatThrownBy(() -> service.resolveContext(null))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("required");

        assertThatThrownBy(() -> service.resolveContext("   "))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("required");

        when(deviceContextResolver.findDeviceByToken("unknown_token")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resolveContext("unknown_token"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("invalid or revoked");
    }

    @Test
    @DisplayName("C. Device sin asignación activa a estación es rechazado con DeviceNotConfiguredException")
    void unassignedDeviceThrowsDeviceNotConfiguredException() {
        String token = "sec_dev_unassigned";
        when(deviceContextResolver.findDeviceByToken(token)).thenReturn(Optional.of(deviceActive));
        when(deviceContextResolver.findActiveDeviceAssignment(deviceActive.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolveContext(token))
                .isInstanceOf(DeviceNotConfiguredException.class)
                .hasMessageContaining("not assigned to any workstation");
    }

    @Test
    @DisplayName("D. Device inactivo es rechazado con DeviceInactiveException")
    void inactiveDeviceThrowsDeviceInactiveException() {
        String token = "sec_dev_inactive";
        Device inactiveDevice = new Device(
                UUID.randomUUID(), company, "TAB-INACTIVE", "Tablet Inactive",
                DeviceType.TABLET, DeviceStatus.INACTIVE, "hash_inact", fixedInstant, fixedInstant, fixedInstant
        );
        when(deviceContextResolver.findDeviceByToken(token)).thenReturn(Optional.of(inactiveDevice));

        assertThatThrownBy(() -> service.resolveContext(token))
                .isInstanceOf(DeviceInactiveException.class)
                .hasMessageContaining("inactive");
    }

    @Test
    @DisplayName("E. Workstation inactiva es rechazada con WorkstationNotActiveException")
    void inactiveWorkstationThrowsWorkstationNotActiveException() {
        String token = "sec_dev_ws_inactive";
        Workstation inactiveWs = new Workstation(
                UUID.randomUUID(), area, "WS-INACT", "Inactive WS",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.INACTIVA, fixedInstant, fixedInstant
        );
        DeviceAssignment assignment = DeviceAssignment.create(deviceActive, inactiveWs, "Initial", "admin", fixedInstant);

        when(deviceContextResolver.findDeviceByToken(token)).thenReturn(Optional.of(deviceActive));
        when(deviceContextResolver.findActiveDeviceAssignment(deviceActive.getId())).thenReturn(Optional.of(assignment));

        assertThatThrownBy(() -> service.resolveContext(token))
                .isInstanceOf(WorkstationNotActiveException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("F. Schedule con estado distinto de SCHEDULED es rechazado con InvalidExecutionScheduleStateException")
    void nonScheduledStatusThrowsInvalidExecutionScheduleStateException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        OperationSchedule startedSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, shift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );
        startedSchedule.markStarted(fixedInstant);

        assertThatThrownBy(() -> service.validate(context, startedSchedule))
                .isInstanceOf(InvalidExecutionScheduleStateException.class)
                .hasMessageContaining("cannot be executed because status is STARTED");
    }

    @Test
    @DisplayName("G. Schedule asignado a otra estación es rechazado con WorkstationMismatchException")
    void scheduleWorkstationMismatchThrowsWorkstationMismatchException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        OperationSchedule otherWsSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationManual, shift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatThrownBy(() -> service.validate(context, otherWsSchedule))
                .isInstanceOf(WorkstationMismatchException.class)
                .hasMessageContaining("does not match device workstation");
    }

    @Test
    @DisplayName("H. Schedule con fecha futura es rechazado con ExecutionTooEarlyException")
    void futureScheduleDateThrowsExecutionTooEarlyException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        OperationSchedule futureSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, shift, null,
                today.plusDays(1), 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatThrownBy(() -> service.validate(context, futureSchedule))
                .isInstanceOf(ExecutionTooEarlyException.class)
                .hasMessageContaining("is in the future");
    }

    @Test
    @DisplayName("I. Schedule con fecha de hoy es permitido")
    void todayScheduleDateIsAllowed() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        assertThatCode(() -> service.validate(context, schedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("J. Schedule con fecha vencida (pasada) es permitido")
    void overdueScheduleDateIsAllowed() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        OperationSchedule pastSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, shift, null,
                today.minusDays(2), 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatCode(() -> service.validate(context, pastSchedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("K. Workstation dependiente de máquina sin máquina activa asignada es rechazada con MachineRequiredException")
    void machineDependentWsWithoutMachineThrowsMachineRequiredException() {
        ExecutionPhysicalContext contextWithoutMachine = new ExecutionPhysicalContext(deviceActive, workstationCnc, null);

        assertThatThrownBy(() -> service.validate(contextWithoutMachine, schedule))
                .isInstanceOf(MachineRequiredException.class)
                .hasMessageContaining("requires an active machine assigned");
    }

    @Test
    @DisplayName("L. Máquina en estado OPERATIVA es permitida")
    void machineOperativaIsAllowed() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        assertThatCode(() -> service.validate(context, schedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("M. Máquina en estado EN_PRODUCCION es rechazada con MachineNotAvailableException")
    void machineEnProduccionThrowsMachineNotAvailableException() {
        Machine mach = new Machine(
                UUID.randomUUID(), company, "MAQ-01", "Haas", "CNC", "H", "M", "SN",
                OperationalStatus.EN_PRODUCCION, true, fixedInstant, fixedInstant
        );
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, mach);

        assertThatThrownBy(() -> service.validate(context, schedule))
                .isInstanceOf(MachineNotAvailableException.class)
                .hasMessageContaining("not OPERATIVA (current status: EN_PRODUCCION)");
    }

    @Test
    @DisplayName("N. Máquina en estado DETENIDA es rechazada con MachineNotAvailableException")
    void machineDetenidaThrowsMachineNotAvailableException() {
        Machine mach = new Machine(
                UUID.randomUUID(), company, "MAQ-01", "Haas", "CNC", "H", "M", "SN",
                OperationalStatus.DETENIDA, true, fixedInstant, fixedInstant
        );
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, mach);

        assertThatThrownBy(() -> service.validate(context, schedule))
                .isInstanceOf(MachineNotAvailableException.class)
                .hasMessageContaining("not OPERATIVA (current status: DETENIDA)");
    }

    @Test
    @DisplayName("O. Máquina en estado MANTENIMIENTO es rechazada con MachineNotAvailableException")
    void machineMantenimientoThrowsMachineNotAvailableException() {
        Machine mach = new Machine(
                UUID.randomUUID(), company, "MAQ-01", "Haas", "CNC", "H", "M", "SN",
                OperationalStatus.MANTENIMIENTO, true, fixedInstant, fixedInstant
        );
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, mach);

        assertThatThrownBy(() -> service.validate(context, schedule))
                .isInstanceOf(MachineNotAvailableException.class)
                .hasMessageContaining("not OPERATIVA (current status: MANTENIMIENTO)");
    }

    @Test
    @DisplayName("P. Máquina en estado FUERA_DE_SERVICIO es rechazada con MachineNotAvailableException")
    void machineFueraDeServicioThrowsMachineNotAvailableException() {
        Machine mach = new Machine(
                UUID.randomUUID(), company, "MAQ-01", "Haas", "CNC", "H", "M", "SN",
                OperationalStatus.FUERA_DE_SERVICIO, true, fixedInstant, fixedInstant
        );
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, mach);

        assertThatThrownBy(() -> service.validate(context, schedule))
                .isInstanceOf(MachineNotAvailableException.class)
                .hasMessageContaining("not OPERATIVA (current status: FUERA_DE_SERVICIO)");
    }

    @Test
    @DisplayName("Q. Required capabilities satisfechas permite la validación")
    void requiredCapabilitiesSatisfiedAllowed() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        assertThatCode(() -> service.validate(context, schedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("R. Required capability faltante es rechazada con ExecutionIncompatibleResourceException")
    void missingRequiredCapabilityThrowsExecutionIncompatibleResourceException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        doThrow(new IncompatibleWorkstationException("Workstation is missing required capabilities: [CAP-EXTRA]"))
                .when(compatibilityEvaluator).validateRequiredCapabilities(any(), any(), any());

        assertThatThrownBy(() -> service.validate(context, schedule))
                .isInstanceOf(ExecutionIncompatibleResourceException.class)
                .hasMessageContaining("missing required capabilities");
    }

    @Test
    @DisplayName("S. Estación no dependiente de máquina con machine null es permitida")
    void nonMachineWorkstationWithNullMachineAllowed() {
        ExecutionPhysicalContext contextManual = new ExecutionPhysicalContext(deviceActive, workstationManual, null);

        OperationSchedule manualSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationManual, shift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatCode(() -> service.validate(contextManual, manualSchedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("T. No confía en parámetros de cliente (la API del servicio recibe solo token y schedule)")
    void serviceReliesExclusivelyOnServerSideContext() {
        String token = "sec_dev_token_valid";
        when(deviceContextResolver.findDeviceByToken(token)).thenReturn(Optional.of(deviceActive));
        when(deviceContextResolver.findActiveDeviceAssignment(deviceActive.getId())).thenReturn(Optional.of(deviceAssignmentCnc));
        when(deviceContextResolver.findActiveMachine(workstationCnc.getId())).thenReturn(Optional.of(machineOperativa));

        ExecutionPhysicalContext resolved = service.validate(token, schedule);
        assertThat(resolved.workstation().getId()).isEqualTo(workstationCnc.getId());
        assertThat(resolved.device().getId()).isEqualTo(deviceActive.getId());
        assertThat(resolved.machine().getId()).isEqualTo(machineOperativa.getId());
    }

    @Test
    @DisplayName("U. Clock inyectado produce evaluación temporal determinista")
    void clockProducesDeterministicEvaluation() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        // Con fecha de reloj en 2026-09-18, el schedule de 2026-09-19 es futuro
        Clock yesterdayClock = Clock.fixed(today.minusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        ExecutionPhysicalContextService yesterdayService = new ExecutionPhysicalContextService(
                deviceContextResolver, compatibilityEvaluator, yesterdayClock
        );

        assertThatThrownBy(() -> yesterdayService.validate(context, schedule))
                .isInstanceOf(ExecutionTooEarlyException.class)
                .hasMessageContaining("is in the future");

        // Con fecha de reloj en 2026-09-20, el schedule de 2026-09-19 es pasado y permitido
        Clock tomorrowClock = Clock.fixed(today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        ExecutionPhysicalContextService tomorrowService = new ExecutionPhysicalContextService(
                deviceContextResolver, compatibilityEvaluator, tomorrowClock
        );

        assertThatCode(() -> tomorrowService.validate(context, schedule)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("V. Shift inactivo o nulo es rechazado con InvalidShiftException")
    void inactiveShiftThrowsInvalidShiftException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        Shift inactiveShift = new Shift(
                UUID.randomUUID(), company, "SH-INACT", "Inactive Shift",
                LocalTime.of(6, 0), LocalTime.of(14, 0), false, fixedInstant
        );

        OperationSchedule badShiftSchedule = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, inactiveShift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatThrownBy(() -> service.validate(context, badShiftSchedule))
                .isInstanceOf(InvalidShiftException.class)
                .hasMessageContaining("missing or inactive");
    }

    @Test
    @DisplayName("W. Discrepancia de planta entre Operation y Workstation lanza PlanningOrganizationalConsistencyException")
    void plantMismatchThrowsPlanningOrganizationalConsistencyException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        Plant otherPlant = new Plant(
                UUID.randomUUID(), company, "PL-OTHER", "Other Plant", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant
        );
        WorkOrder otherWo = new WorkOrder(
                UUID.randomUUID(), company, otherPlant, null, "WO-02",
                UUID.randomUUID(),
                com.mecapro.mes.production.domain.WorkOrderOrigin.INTERNAL, "REF-2", "Desc",
                java.math.BigDecimal.TEN, "PIECE", fixedInstant, today.plusDays(2),
                com.mecapro.mes.production.domain.WorkOrderStatus.CONFIRMED, mock(User.class), fixedInstant, fixedInstant
        );
        Hp otherHp = new Hp(
                UUID.randomUUID(), otherWo, "HP-02", 1, java.math.BigDecimal.TEN, "PIECE",
                com.mecapro.mes.production.domain.HpPriority.NORMAL, com.mecapro.mes.production.domain.HpStatus.PLANNED,
                "HP Desc", mock(User.class), fixedInstant, fixedInstant
        );
        Operation otherOp = new Operation(
                UUID.randomUUID(), otherHp, 1, "OP-02", "TORNEADO", "Desc",
                30, OperationStatus.READY, mock(User.class), fixedInstant, fixedInstant
        );
        OperationSchedule plantMismatchSched = new OperationSchedule(
                UUID.randomUUID(), otherOp, workstationCnc, shift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatThrownBy(() -> service.validate(context, plantMismatchSched))
                .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                .hasMessageContaining("does not match workstation plant");
    }

    @Test
    @DisplayName("X. Discrepancia de compañía entre WorkOrder y Shift lanza PlanningOrganizationalConsistencyException")
    void companyMismatchThrowsPlanningOrganizationalConsistencyException() {
        ExecutionPhysicalContext context = new ExecutionPhysicalContext(deviceActive, workstationCnc, machineOperativa);

        Company otherCompany = new Company(UUID.randomUUID(), "CMP-OTHER", "Other Company", "TAX-OTHER", true, fixedInstant, fixedInstant);
        Shift otherShift = new Shift(
                UUID.randomUUID(), otherCompany, "SH-OTHER", "Shift Other",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, fixedInstant
        );
        OperationSchedule compMismatchSched = new OperationSchedule(
                UUID.randomUUID(), operation, workstationCnc, otherShift, null,
                today, 1, mock(User.class), fixedInstant, fixedInstant, fixedInstant
        );

        assertThatThrownBy(() -> service.validate(context, compMismatchSched))
                .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                .hasMessageContaining("does not match work order company");
    }
}
