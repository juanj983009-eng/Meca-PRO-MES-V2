package com.mecapro.mes.downtime.application;

import com.mecapro.mes.downtime.application.dto.EndDowntimeCommand;
import com.mecapro.mes.downtime.application.dto.StartDowntimeCommand;
import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.downtime.domain.exception.ActiveDowntimeAlreadyExistsException;
import com.mecapro.mes.downtime.domain.exception.DowntimeReasonNotActiveException;
import com.mecapro.mes.downtime.domain.exception.NoActiveDowntimeException;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.application.ExecutionPhysicalContextService;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.exception.InvalidExecutionStateException;
import com.mecapro.mes.execution.domain.exception.MachineNotAvailableException;
import com.mecapro.mes.execution.domain.exception.ResourceBusyException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DowntimeServiceTest {

    @Mock private OperationExecutionRepository operationExecutionRepository;
    @Mock private DowntimeEventRepository downtimeEventRepository;
    @Mock private DowntimeReasonRepository downtimeReasonRepository;
    @Mock private WorkstationRepository workstationRepository;
    @Mock private MachineRepository machineRepository;
    @Mock private MachineAssignmentRepository machineAssignmentRepository;
    @Mock private DeviceRepository deviceRepository;
    @Mock private UserRepository userRepository;
    @Mock private DeviceContextResolver deviceContextResolver;
    @Mock private PolicyService policyService;

    private Clock clock;
    private DowntimeService downtimeService;

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstation;
    private Workstation manualWorkstation;
    private Machine machine;
    private Device device;
    private Worker worker;
    private User user;
    private Shift shift;
    private OperationExecution executionWithMachine;
    private OperationExecution executionWithoutMachine;
    private DowntimeReason activeReason;
    private DowntimeReason inactiveReason;
    private Authentication authentication;

    private static final String VALID_TOKEN = "sec_dev_valid_token_abc_123";
    private static final Instant NOW = Instant.parse("2026-09-20T10:00:00Z");
    private static final LocalDate SCHEDULED_DATE = LocalDate.of(2026, 9, 20);

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneId.of("UTC"));
        downtimeService = new DowntimeService(
                operationExecutionRepository,
                downtimeEventRepository,
                downtimeReasonRepository,
                workstationRepository,
                deviceRepository,
                machineRepository,
                machineAssignmentRepository,
                userRepository,
                deviceContextResolver,
                policyService,
                clock
        );

        Instant past = NOW.minusSeconds(86400);

        company = new Company(UUID.randomUUID(), "CMP-01", "MecaPRO Corp", "TAX-01", true, past, past);
        plant = new Plant(UUID.randomUUID(), company, "PL-01", "Planta Principal", "Desc", "Loc", PlantStatus.ACTIVA, past, past);
        area = new Area(UUID.randomUUID(), plant, "ARE-01", "Area Mecanizado", AreaType.MECANIZADO, AreaStatus.ACTIVA, past, past);

        workstation = new Workstation(UUID.randomUUID(), area, "EST-CNC-014", "Torno Haas", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, past, past);
        manualWorkstation = new Workstation(UUID.randomUUID(), area, "EST-MAN-001", "Banco Manual", WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, past, past);

        machine = new Machine(UUID.randomUUID(), company, "ST20-01", "Haas ST-20", "CNC", "Haas", "ST-20", "SN-100", OperationalStatus.EN_PRODUCCION, true, past, past);
        device = new Device(UUID.randomUUID(), company, "TAB-017", "Tablet 17", DeviceType.TABLET, DeviceStatus.ACTIVE, "hash", past, past, past);

        worker = new Worker(UUID.randomUUID(), company, "EMP-001", "Carlos", "Mendoza", "12345678", true, past, past);
        user = new User(UUID.randomUUID(), company, worker, "operario.carlos", "hash", UserStatus.ACTIVE, past, past);

        shift = new Shift(UUID.randomUUID(), company, "TURNO-M", "Turno Mañana", LocalTime.of(6, 0), LocalTime.of(14, 0), true, past);

        WorkOrder workOrder = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-2026-001",
                UUID.randomUUID(),
                WorkOrderOrigin.INTERNAL, "PO-001", "Desc",
                new BigDecimal("10.000"), "PZA", past, SCHEDULED_DATE,
                WorkOrderStatus.CONFIRMED, user, past, past
        );
        Hp hp = new Hp(UUID.randomUUID(), workOrder, "HP-001", 1, new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED, "Desc", user, past, past);
        Operation operation = new Operation(UUID.randomUUID(), hp, 10, "OP-010", "TORNEADO", "Torneado Frontal", 60, OperationStatus.SCHEDULED, user, past, past);
        OperationSchedule schedule = new OperationSchedule(UUID.randomUUID(), operation, workstation, shift, null, SCHEDULED_DATE, 1, user, past, past, past);

        executionWithMachine = OperationExecution.start(
                UUID.randomUUID(), operation, schedule, workstation, machine, device, worker, user, shift, past
        );

        OperationSchedule manualSchedule = new OperationSchedule(UUID.randomUUID(), operation, manualWorkstation, shift, null, SCHEDULED_DATE, 1, user, past, past, past);
        executionWithoutMachine = OperationExecution.start(
                UUID.randomUUID(), operation, manualSchedule, manualWorkstation, null, device, worker, user, shift, past
        );

        activeReason = new DowntimeReason(UUID.randomUUID(), "FALLA_HERRAMIENTA", "Falla de herramienta de corte", DowntimeCategory.TECNICA, false, true, past);
        inactiveReason = new DowntimeReason(UUID.randomUUID(), "OBSOLETO", "Motivo obsoleto", DowntimeCategory.OPERACIONAL, false, false, past);

        AppUserDetails principal = new AppUserDetails(
                user.getId(), user.getUsername(), "hash", true, "Carlos Mendoza",
                Set.of("OPERARIO"), Set.of("PARADA_INICIAR", "PARADA_FINALIZAR"), Collections.emptyList(), Collections.emptyList()
        );
        authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);
        when(downtimeEventRepository.save(any(DowntimeEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void mockPhysicalContext(Workstation ws, Machine m, Device dev) {
        when(workstationRepository.findByIdForUpdate(ws.getId())).thenReturn(Optional.of(ws));
        when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(dev));
        when(deviceRepository.findByIdForUpdate(dev.getId())).thenReturn(Optional.of(dev));
        DeviceAssignment devAssoc = DeviceAssignment.create(dev, ws, "assigned", "admin", NOW.minusSeconds(3600));
        when(deviceContextResolver.findActiveDeviceAssignment(dev.getId())).thenReturn(Optional.of(devAssoc));

        if (m != null) {
            when(machineRepository.findByIdForUpdate(m.getId())).thenReturn(Optional.of(m));
            MachineAssignment machAssoc = MachineAssignment.create(m, ws, "assigned", "admin", NOW.minusSeconds(3600));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(m.getId())).thenReturn(Optional.of(machAssoc));
        }
    }

    @Nested
    @DisplayName("startDowntime tests")
    class StartDowntimeTests {

        @Test
        @DisplayName("startDowntime successful with machine: event created, machine DETENIDA")
        void startDowntime_successful_withMachine() {
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(activeReason.getId())).thenReturn(Optional.of(activeReason));
            mockPhysicalContext(workstation, machine, device);

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), "Se rompió la plaquita", VALID_TOKEN, authentication);
            DowntimeEvent event = downtimeService.startDowntime(cmd);

            assertThat(event).isNotNull();
            assertThat(event.getOperationExecution()).isEqualTo(executionWithMachine);
            assertThat(event.getReason()).isEqualTo(activeReason);
            assertThat(event.getNote()).isEqualTo("Se rompió la plaquita");
            assertThat(event.getStartedAt()).isEqualTo(NOW);
            assertThat(event.getEndedAt()).isNull();
            assertThat(event.getStartedByUser()).isEqualTo(user);
            assertThat(event.isActive()).isTrue();

            assertThat(machine.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);
            assertThat(machine.getUpdatedAt()).isEqualTo(NOW);
            verify(machineRepository).save(machine);
            verify(downtimeEventRepository).save(any(DowntimeEvent.class));
        }

        @Test
        @DisplayName("startDowntime successful without machine: event created, machineRepository not called")
        void startDowntime_successful_withoutMachine() {
            UUID execId = executionWithoutMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithoutMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(activeReason.getId())).thenReturn(Optional.of(activeReason));
            mockPhysicalContext(manualWorkstation, null, device);

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, VALID_TOKEN, authentication);
            DowntimeEvent event = downtimeService.startDowntime(cmd);

            assertThat(event).isNotNull();
            assertThat(event.getOperationExecution()).isEqualTo(executionWithoutMachine);
            assertThat(event.isActive()).isTrue();
            verify(machineRepository, never()).findByIdForUpdate(any());
            verify(machineRepository, never()).save(any());
        }

        @Test
        @DisplayName("startDowntime throws ActiveDowntimeAlreadyExistsException when active downtime exists")
        void startDowntime_alreadyActive_throwsConflict() {
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(true);

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(ActiveDowntimeAlreadyExistsException.class)
                    .hasMessageContaining("already has an active downtime in progress");
        }

        @Test
        @DisplayName("startDowntime throws DowntimeReasonNotActiveException when reason is inactive")
        void startDowntime_inactiveReason_throwsConflict() {
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(inactiveReason.getId())).thenReturn(Optional.of(inactiveReason));

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, inactiveReason.getId(), null, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(DowntimeReasonNotActiveException.class)
                    .hasMessageContaining("is inactive");
        }

        @Test
        @DisplayName("startDowntime throws InvalidExecutionStateException when execution is not IN_PROGRESS")
        void startDowntime_wrongExecutionState_throwsConflict() {
            executionWithMachine.complete(new BigDecimal("10.000"), NOW);
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(InvalidExecutionStateException.class)
                    .hasMessageContaining("expected: IN_PROGRESS");
        }

        @Test
        @DisplayName("startDowntime throws MachineNotAvailableException when machine is not EN_PRODUCCION")
        void startDowntime_machineNotEnProduccion_throwsMachineNotAvailableException() {
            machine.setOperationalStatus(OperationalStatus.OPERATIVA);
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(activeReason.getId())).thenReturn(Optional.of(activeReason));
            mockPhysicalContext(workstation, machine, device);

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(MachineNotAvailableException.class)
                    .hasMessageContaining("EN_PRODUCCION");
        }

        @Test
        @DisplayName("startDowntime throws AccessDeniedException when authenticated user is not execution owner")
        void startDowntime_userMismatch_throwsAccessDenied() {
            User otherUser = new User(UUID.randomUUID(), company, worker, "other.user", "hash", UserStatus.ACTIVE, NOW.minusSeconds(100), NOW.minusSeconds(100));
            when(userRepository.findByUsername("other.user")).thenReturn(Optional.of(otherUser));
            when(userRepository.findById(otherUser.getId())).thenReturn(Optional.of(otherUser));
            AppUserDetails otherPrincipal = new AppUserDetails(
                    otherUser.getId(), "other.user", "hash", true, "Other",
                    Set.of("OPERARIO"), Set.of("PARADA_INICIAR"), Collections.emptyList(), Collections.emptyList()
            );
            Authentication otherAuth = new UsernamePasswordAuthenticationToken(otherPrincipal, null, Collections.emptyList());

            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(activeReason.getId())).thenReturn(Optional.of(activeReason));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(policyService.isAreaInScope(otherAuth, area.getId())).thenReturn(true);

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, VALID_TOKEN, otherAuth);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Only the user who started the execution");
        }

        @Test
        @DisplayName("startDowntime throws ResourceBusyException when device token does not match execution device")
        void startDowntime_deviceMismatch_throwsResourceBusyException() {
            UUID execId = executionWithMachine.getId();
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(false);
            when(downtimeReasonRepository.findById(activeReason.getId())).thenReturn(Optional.of(activeReason));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));

            Device otherDevice = new Device(UUID.randomUUID(), company, "TAB-999", "Tablet 999", DeviceType.TABLET, DeviceStatus.ACTIVE, "hash", NOW, NOW, NOW);
            when(deviceContextResolver.findDeviceByToken("other-token")).thenReturn(Optional.of(otherDevice));
            when(deviceRepository.findByIdForUpdate(otherDevice.getId())).thenReturn(Optional.of(otherDevice));

            StartDowntimeCommand cmd = new StartDowntimeCommand(execId, activeReason.getId(), null, "other-token", authentication);
            assertThatThrownBy(() -> downtimeService.startDowntime(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining("does not match execution device");
        }
    }

    @Nested
    @DisplayName("endDowntime tests")
    class EndDowntimeTests {

        private DowntimeEvent activeEventWithMachine;
        private DowntimeEvent activeEventWithoutMachine;

        @BeforeEach
        void setUpEvents() {
            activeEventWithMachine = DowntimeEvent.start(
                    UUID.randomUUID(), executionWithMachine, activeReason, NOW.minusSeconds(600), "Comentario de inicio", user
            );
            machine.setOperationalStatus(OperationalStatus.DETENIDA);

            activeEventWithoutMachine = DowntimeEvent.start(
                    UUID.randomUUID(), executionWithoutMachine, activeReason, NOW.minusSeconds(600), null, user
            );
        }

        @Test
        @DisplayName("endDowntime successful with machine: event closed, machine EN_PRODUCCION")
        void endDowntime_successful_withMachine() {
            UUID downtimeId = activeEventWithMachine.getId();
            UUID execId = executionWithMachine.getId();

            when(downtimeEventRepository.findOperationExecutionIdById(downtimeId)).thenReturn(Optional.of(execId));
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.findByIdForUpdate(downtimeId)).thenReturn(Optional.of(activeEventWithMachine));
            mockPhysicalContext(workstation, machine, device);

            EndDowntimeCommand cmd = new EndDowntimeCommand(downtimeId, VALID_TOKEN, authentication);
            DowntimeEvent endedEvent = downtimeService.endDowntime(cmd);

            assertThat(endedEvent).isNotNull();
            assertThat(endedEvent.isActive()).isFalse();
            assertThat(endedEvent.getEndedAt()).isEqualTo(NOW);
            assertThat(endedEvent.getDurationSeconds()).isEqualTo(600);

            assertThat(machine.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
            assertThat(machine.getUpdatedAt()).isEqualTo(NOW);
            verify(machineRepository).save(machine);
            verify(downtimeEventRepository).save(endedEvent);
        }

        @Test
        @DisplayName("endDowntime successful without machine: event closed, machineRepository not called")
        void endDowntime_successful_withoutMachine() {
            UUID downtimeId = activeEventWithoutMachine.getId();
            UUID execId = executionWithoutMachine.getId();

            when(downtimeEventRepository.findOperationExecutionIdById(downtimeId)).thenReturn(Optional.of(execId));
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithoutMachine));
            when(downtimeEventRepository.findByIdForUpdate(downtimeId)).thenReturn(Optional.of(activeEventWithoutMachine));
            mockPhysicalContext(manualWorkstation, null, device);

            EndDowntimeCommand cmd = new EndDowntimeCommand(downtimeId, VALID_TOKEN, authentication);
            DowntimeEvent endedEvent = downtimeService.endDowntime(cmd);

            assertThat(endedEvent).isNotNull();
            assertThat(endedEvent.isActive()).isFalse();
            assertThat(endedEvent.getEndedAt()).isEqualTo(NOW);
            verify(machineRepository, never()).findByIdForUpdate(any());
            verify(machineRepository, never()).save(any());
        }

        @Test
        @DisplayName("endDowntime throws NoActiveDowntimeException when event already closed")
        void endDowntime_alreadyClosed_throwsNoActiveDowntimeException() {
            activeEventWithMachine.end(NOW.minusSeconds(100), user);
            UUID downtimeId = activeEventWithMachine.getId();
            UUID execId = executionWithMachine.getId();

            when(downtimeEventRepository.findOperationExecutionIdById(downtimeId)).thenReturn(Optional.of(execId));
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.findByIdForUpdate(downtimeId)).thenReturn(Optional.of(activeEventWithMachine));

            EndDowntimeCommand cmd = new EndDowntimeCommand(downtimeId, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.endDowntime(cmd))
                    .isInstanceOf(NoActiveDowntimeException.class)
                    .hasMessageContaining("is already closed");
        }

        @Test
        @DisplayName("endDowntime throws MachineNotAvailableException when machine is not DETENIDA")
        void endDowntime_machineNotDetenida_throwsMachineNotAvailableException() {
            machine.setOperationalStatus(OperationalStatus.OPERATIVA);
            UUID downtimeId = activeEventWithMachine.getId();
            UUID execId = executionWithMachine.getId();

            when(downtimeEventRepository.findOperationExecutionIdById(downtimeId)).thenReturn(Optional.of(execId));
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(executionWithMachine));
            when(downtimeEventRepository.findByIdForUpdate(downtimeId)).thenReturn(Optional.of(activeEventWithMachine));
            mockPhysicalContext(workstation, machine, device);

            EndDowntimeCommand cmd = new EndDowntimeCommand(downtimeId, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> downtimeService.endDowntime(cmd))
                    .isInstanceOf(MachineNotAvailableException.class)
                    .hasMessageContaining("DETENIDA");
        }
    }
}
