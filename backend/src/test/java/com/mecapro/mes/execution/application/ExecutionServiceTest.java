package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.ExecutionPhysicalContext;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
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
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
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
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.QueueService;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException;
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
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.NonConformityDisposition;
import com.mecapro.mes.quality.domain.ReworkCycle;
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
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExecutionServiceTest {

    @Mock private OperationRepository operationRepository;
    @Mock private OperationScheduleRepository operationScheduleRepository;
    @Mock private OperationExecutionRepository operationExecutionRepository;
    @Mock private WorkstationRepository workstationRepository;
    @Mock private MachineRepository machineRepository;
    @Mock private MachineAssignmentRepository machineAssignmentRepository;
    @Mock private DeviceRepository deviceRepository;
    @Mock private HpRepository hpRepository;
    @Mock private WorkOrderRepository workOrderRepository;
    @Mock private UserRepository userRepository;
    @Mock private DeviceContextResolver deviceContextResolver;
    @Mock private ExecutionPhysicalContextService physicalContextService;
    @Mock private QueueService queueService;
    @Mock private PolicyService policyService;
    @Mock private DowntimeEventRepository downtimeEventRepository;

    private Clock clock;
    private ExecutionService executionService;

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
    private WorkOrder workOrder;
    private Hp hp;
    private Operation operation1;
    private Operation operation2;
    private OperationSchedule schedule;
    private Authentication authentication;

    private static final String VALID_TOKEN = "sec_dev_test_fixture_only";
    private static final LocalDate SCHEDULED_DATE = LocalDate.of(2026, 9, 20);
    private static final Instant NOW = Instant.parse("2026-09-20T10:00:00Z");

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneId.of("UTC"));
        executionService = new ExecutionService(
                operationRepository,
                operationScheduleRepository,
                operationExecutionRepository,
                workstationRepository,
                machineRepository,
                machineAssignmentRepository,
                deviceRepository,
                hpRepository,
                workOrderRepository,
                userRepository,
                deviceContextResolver,
                physicalContextService,
                queueService,
                policyService,
                downtimeEventRepository,
                clock
        );

        Instant past = NOW.minusSeconds(86400);

        company = new Company(UUID.randomUUID(), "CMP-01", "MecaPRO Corp", "TAX-01", true, past, past);
        plant = new Plant(UUID.randomUUID(), company, "PL-01", "Planta Principal", "Desc", "Loc", PlantStatus.ACTIVA, past, past);
        area = new Area(UUID.randomUUID(), plant, "ARE-01", "Area Mecanizado", AreaType.MECANIZADO, AreaStatus.ACTIVA, past, past);

        workstation = new Workstation(UUID.randomUUID(), area, "EST-CNC-014", "Torno Haas", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, past, past);
        manualWorkstation = new Workstation(UUID.randomUUID(), area, "EST-MAN-001", "Banco Manual", WorkstationType.PUESTO_ACABADO, WorkstationStatus.ACTIVA, past, past);

        machine = new Machine(UUID.randomUUID(), company, "ST20-01", "Haas ST-20", "CNC", "Haas", "ST-20", "SN-100", OperationalStatus.OPERATIVA, true, past, past);
        device = new Device(UUID.randomUUID(), company, "TAB-017", "Tablet 17", DeviceType.TABLET, DeviceStatus.ACTIVE, "hash", past, past, past);

        worker = new Worker(UUID.randomUUID(), company, "EMP-001", "Carlos", "Mendoza", "12345678", true, past, past);
        user = new User(UUID.randomUUID(), company, worker, "operario.carlos", "hash", UserStatus.ACTIVE, past, past);

        shift = new Shift(UUID.randomUUID(), company, "TURNO-M", "Turno Mañana", LocalTime.of(6, 0), LocalTime.of(14, 0), true, past);

        workOrder = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-2026-001",
                UUID.randomUUID(),
                WorkOrderOrigin.INTERNAL, "PO-001", "Desc",
                new BigDecimal("10.000"), "PZA", past, SCHEDULED_DATE,
                WorkOrderStatus.CONFIRMED, user, past, past
        );
        hp = new Hp(UUID.randomUUID(), workOrder, "HP-001", 1, new BigDecimal("10.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED, "Desc", user, past, past);

        operation1 = new Operation(UUID.randomUUID(), hp, 10, "OP-010", "TORNEADO", "Torneado Frontal", 60, OperationStatus.SCHEDULED, user, past, past);
        operation2 = new Operation(UUID.randomUUID(), hp, 20, "OP-020", "FRESADO", "Fresado Ranuras", 45, OperationStatus.PENDING, user, past, past);

        schedule = new OperationSchedule(UUID.randomUUID(), operation1, workstation, shift, null, SCHEDULED_DATE, 1, user, past, past, past);

        AppUserDetails userDetails = new AppUserDetails(
                user.getId(), user.getUsername(), "pass", true, "Carlos Mendoza",
                Set.of("OPERARIO"), Set.of("EJECUCION_INICIAR", "EJECUCION_FINALIZAR"), Collections.emptyList(), Collections.emptyList()
        );
        authentication = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Nested
    @DisplayName("startExecution tests")
    class StartExecutionTests {

        private void mockBaseStartSuccess() {
            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));

            DeviceAssignment devAssoc = DeviceAssignment.create(device, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));

            when(deviceContextResolver.findActiveMachine(workstation.getId())).thenReturn(Optional.of(machine));
            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));
            MachineAssignment machAssoc = MachineAssignment.create(machine, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveMachineAssignment(workstation.getId())).thenReturn(Optional.of(machAssoc));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())).thenReturn(Optional.of(machAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            when(operationExecutionRepository.findByOperationScheduleId(schedule.getId())).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByOperationIdAndStatus(operation1.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByWorkstationIdAndStatus(workstation.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByDeviceIdAndStatus(device.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.existsByWorkerIdAndStatus(worker.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(false);
            when(operationExecutionRepository.existsByMachineIdAndStatus(machine.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(false);

            when(operationExecutionRepository.save(any(OperationExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("startExecution successful: creates execution, transitions schedule to STARTED, updates machine, compacts queue")
        void startExecution_successful() {
            mockBaseStartSuccess();

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            OperationExecution result = executionService.startExecution(cmd);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
            assertThat(result.getOperation().getId()).isEqualTo(operation1.getId());
            assertThat(result.getOperationSchedule().getId()).isEqualTo(schedule.getId());
            assertThat(result.getWorkstation().getId()).isEqualTo(workstation.getId());
            assertThat(result.getMachine().getId()).isEqualTo(machine.getId());
            assertThat(result.getDevice().getId()).isEqualTo(device.getId());
            assertThat(result.getWorker().getId()).isEqualTo(worker.getId());
            assertThat(result.getUser().getId()).isEqualTo(user.getId());
            assertThat(result.getShift().getId()).isEqualTo(shift.getId());
            assertThat(result.getStartedAt()).isEqualTo(NOW);
            assertThat(result.getCompletedAt()).isNull();
            assertThat(result.getProcessedQty()).isNull();

            // Schedule transitioned to STARTED
            assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.STARTED);
            verify(operationScheduleRepository).save(schedule);
            verify(operationScheduleRepository).flush();

            // Queue compacted
            verify(queueService).compactQueue(workstation.getId(), SCHEDULED_DATE, shift.getId(), 1, NOW);

            // Operation transitioned to IN_PROGRESS
            assertThat(operation1.getStatus()).isEqualTo(OperationStatus.IN_PROGRESS);
            verify(operationRepository).save(operation1);

            // HP transitioned to IN_PRODUCTION
            assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
            verify(hpRepository).save(hp);

            // WorkOrder transitioned to IN_PRODUCTION
            assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.IN_PRODUCTION);
            verify(workOrderRepository).save(workOrder);

            // Machine transitioned to EN_PRODUCCION
            assertThat(machine.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
            verify(machineRepository).save(machine);

            // Physical context validated
            verify(physicalContextService).validate(any(ExecutionPhysicalContext.class), eq(schedule));
        }

        @Test
        @DisplayName("startExecution successful on manual workstation: machine is null, operational status unchanged")
        void startExecution_successful_manualWorkstation() {
            schedule = new OperationSchedule(UUID.randomUUID(), operation1, manualWorkstation, shift, null, SCHEDULED_DATE, 1, user, NOW.minusSeconds(86400), NOW.minusSeconds(86400), NOW.minusSeconds(86400));

            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));
            when(workstationRepository.findByIdForUpdate(manualWorkstation.getId())).thenReturn(Optional.of(manualWorkstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));

            DeviceAssignment devAssoc = DeviceAssignment.create(device, manualWorkstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            when(operationExecutionRepository.findByOperationScheduleId(schedule.getId())).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByOperationIdAndStatus(operation1.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByWorkstationIdAndStatus(manualWorkstation.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.findByDeviceIdAndStatus(device.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(Optional.empty());
            when(operationExecutionRepository.existsByWorkerIdAndStatus(worker.getId(), OperationExecutionStatus.IN_PROGRESS)).thenReturn(false);

            when(operationExecutionRepository.save(any(OperationExecution.class))).thenAnswer(inv -> inv.getArgument(0));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            OperationExecution result = executionService.startExecution(cmd);

            assertThat(result.getMachine()).isNull();
            verify(machineRepository, never()).save(any());
        }

        @Test
        @DisplayName("startExecution throws NoSuchElementException when schedule not found")
        void startExecution_scheduleNotFound() {
            UUID unknownScheduleId = UUID.randomUUID();
            when(operationScheduleRepository.findOperationIdByScheduleId(unknownScheduleId)).thenReturn(Optional.empty());

            StartExecutionCommand cmd = new StartExecutionCommand(unknownScheduleId, VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(NoSuchElementException.class)
                    .hasMessageContaining("Schedule not found");
        }

        @Test
        @DisplayName("startExecution throws InvalidExecutionScheduleStateException when schedule not in SCHEDULED status")
        void startExecution_scheduleNotScheduled() {
            schedule.markCancelled(user, NOW, "test cancel", NOW);
            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(InvalidExecutionScheduleStateException.class)
                    .hasMessageContaining("SCHEDULED");
        }

        @Test
        @DisplayName("startExecution throws InvalidExecutionScheduleStateException when operation not in SCHEDULED status")
        void startExecution_operationNotScheduled() {
            operation1.setStatus(OperationStatus.READY);
            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(InvalidExecutionScheduleStateException.class)
                    .hasMessageContaining("SCHEDULED");
        }

        @Test
        @DisplayName("startExecution throws OperatorWorkerNotFoundException when authenticated user has no active worker")
        void startExecution_userWorkerMissingOrInactive() {
            user.setWorker(null);
            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));
            DeviceAssignment devAssoc = DeviceAssignment.create(device, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));
            when(deviceContextResolver.findActiveMachine(workstation.getId())).thenReturn(Optional.of(machine));
            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));
            MachineAssignment machAssoc = MachineAssignment.create(machine, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveMachineAssignment(workstation.getId())).thenReturn(Optional.of(machAssoc));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())).thenReturn(Optional.of(machAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(OperatorWorkerNotFoundException.class)
                    .hasMessageContaining("worker");
        }

        @Test
        @DisplayName("startExecution throws AccessDeniedException when workstation area is out of user scope")
        void startExecution_userOutOfScope() {
            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));
            DeviceAssignment devAssoc = DeviceAssignment.create(device, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));
            when(deviceContextResolver.findActiveMachine(workstation.getId())).thenReturn(Optional.of(machine));
            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));
            MachineAssignment machAssoc = MachineAssignment.create(machine, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveMachineAssignment(workstation.getId())).thenReturn(Optional.of(machAssoc));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())).thenReturn(Optional.of(machAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(false);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("scope");
        }

        @Test
        @DisplayName("startExecution throws PlanningOrganizationalConsistencyException when worker company does not match order company")
        void startExecution_workerCompanyMismatch() {
            Company otherCompany = new Company(UUID.randomUUID(), "CMP-OTHER", "Other", "TAX-99", true, NOW, NOW);
            worker.setCompany(otherCompany);

            when(operationScheduleRepository.findOperationIdByScheduleId(schedule.getId())).thenReturn(Optional.of(operation1.getId()));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(operationScheduleRepository.findByIdForUpdate(schedule.getId())).thenReturn(Optional.of(schedule));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));
            DeviceAssignment devAssoc = DeviceAssignment.create(device, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));
            when(deviceContextResolver.findActiveMachine(workstation.getId())).thenReturn(Optional.of(machine));
            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));
            MachineAssignment machAssoc = MachineAssignment.create(machine, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveMachineAssignment(workstation.getId())).thenReturn(Optional.of(machAssoc));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())).thenReturn(Optional.of(machAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(PlanningOrganizationalConsistencyException.class)
                    .hasMessageContaining("company");
        }

        @Test
        @DisplayName("startExecution throws WorkstationBusyException when workstation has an active execution")
        void startExecution_workstationBusy() {
            mockBaseStartSuccess();
            OperationExecution activeExecution = OperationExecution.start(
                    UUID.randomUUID(), operation2, schedule, workstation, machine, device, worker, user, shift, NOW.minusSeconds(600)
            );
            when(operationExecutionRepository.findByWorkstationIdAndStatus(workstation.getId(), OperationExecutionStatus.IN_PROGRESS))
                    .thenReturn(Optional.of(activeExecution));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(WorkstationBusyException.class)
                    .hasMessageContaining(workstation.getCode());
        }

        @Test
        @DisplayName("startExecution throws ResourceBusyException when device has an active execution")
        void startExecution_deviceBusy() {
            mockBaseStartSuccess();
            OperationExecution activeExecution = OperationExecution.start(
                    UUID.randomUUID(), operation2, schedule, workstation, machine, device, worker, user, shift, NOW.minusSeconds(600)
            );
            when(operationExecutionRepository.findByDeviceIdAndStatus(device.getId(), OperationExecutionStatus.IN_PROGRESS))
                    .thenReturn(Optional.of(activeExecution));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining(device.getCode());
        }

        @Test
        @DisplayName("startExecution throws ResourceBusyException when machine has an active execution")
        void startExecution_machineBusy() {
            mockBaseStartSuccess();
            when(operationExecutionRepository.existsByMachineIdAndStatus(machine.getId(), OperationExecutionStatus.IN_PROGRESS))
                    .thenReturn(true);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining(machine.getCode());
        }

        @Test
        @DisplayName("startExecution throws ResourceBusyException when worker has an active execution")
        void startExecution_workerBusy() {
            mockBaseStartSuccess();
            when(operationExecutionRepository.existsByWorkerIdAndStatus(worker.getId(), OperationExecutionStatus.IN_PROGRESS))
                    .thenReturn(true);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining(worker.getEmployeeCode());
        }

        @Test
        @DisplayName("startExecution throws InvalidExecutionScheduleStateException when schedule already executed")
        void startExecution_scheduleAlreadyExecuted() {
            mockBaseStartSuccess();
            OperationExecution existing = OperationExecution.start(
                    UUID.randomUUID(), operation1, schedule, workstation, machine, device, worker, user, shift, NOW.minusSeconds(1200)
            );
            when(operationExecutionRepository.findByOperationScheduleId(schedule.getId()))
                    .thenReturn(Optional.of(existing));

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(InvalidExecutionScheduleStateException.class)
                    .hasMessageContaining("already has an execution");
        }

        @Test
        @DisplayName("startExecution throws InvalidExecutionStateException when HP is in CANCELLED status")
        void startExecution_hpCancelled_throwsInvalidExecutionStateException() {
            mockBaseStartSuccess();
            hp.setStatus(HpStatus.CANCELLED);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            assertThatThrownBy(() -> executionService.startExecution(cmd))
                    .isInstanceOf(InvalidExecutionStateException.class)
                    .hasMessageContaining("CANCELLED");
        }

        @Test
        @DisplayName("startExecution preserves HP IN_PRODUCTION status when HP was already IN_PRODUCTION")
        void startExecution_hpInProduction_preservesInProduction() {
            mockBaseStartSuccess();
            hp.setStatus(HpStatus.IN_PRODUCTION);

            StartExecutionCommand cmd = new StartExecutionCommand(schedule.getId(), VALID_TOKEN, authentication);
            OperationExecution exec = executionService.startExecution(cmd);

            assertThat(exec).isNotNull();
            assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
        }
    }

    @Nested
    @DisplayName("completeExecution tests")
    class CompleteExecutionTests {

        private OperationExecution activeExecution;

        @BeforeEach
        void setUpExecution() {
            activeExecution = OperationExecution.start(
                    UUID.randomUUID(), operation1, schedule, workstation, machine, device, worker, user, shift, NOW.minusSeconds(1800)
            );
            machine.setOperationalStatus(OperationalStatus.EN_PRODUCCION);
            operation1.setStatus(OperationStatus.IN_PROGRESS);
            hp.setStatus(HpStatus.IN_PRODUCTION);
            workOrder.setStatus(WorkOrderStatus.IN_PRODUCTION);
        }

        private void mockBaseCompleteSuccess() {
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));
            when(workOrderRepository.findByIdForUpdate(workOrder.getId())).thenReturn(Optional.of(workOrder));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));
            DeviceAssignment devAssoc = DeviceAssignment.create(device, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(devAssoc));

            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));
            MachineAssignment machAssoc = MachineAssignment.create(machine, workstation, "assigned", "admin", NOW.minusSeconds(3600));
            when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())).thenReturn(Optional.of(machAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            when(operationExecutionRepository.save(any(OperationExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("completeExecution successful with next operation: execution COMPLETED, machine OPERATIVA, next op READY")
        void completeExecution_successful_withNextOperation() {
            mockBaseCompleteSuccess();
            when(operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId()))
                    .thenReturn(List.of(operation1, operation2));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            OperationExecution completed = executionService.completeExecution(cmd);

            assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(completed.getCompletedAt()).isEqualTo(NOW);
            assertThat(completed.getProcessedQty()).isEqualByComparingTo("10.000");

            // Machine reverted to OPERATIVA
            assertThat(machine.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);
            verify(machineRepository).save(machine);

            // Operation 1 -> COMPLETED
            assertThat(operation1.getStatus()).isEqualTo(OperationStatus.COMPLETED);
            verify(operationRepository).save(operation1);

            // Next Operation 2 -> READY
            assertThat(operation2.getStatus()).isEqualTo(OperationStatus.READY);
            verify(operationRepository).save(operation2);

            // HP remains IN_PRODUCTION
            assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
            // WorkOrder remains IN_PRODUCTION
            assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.IN_PRODUCTION);
        }

        @Test
        @DisplayName("completeExecution successful on last operation of HP: HP becomes PRODUCTION_COMPLETED, WO stays IN_PRODUCTION if other HPs pending")
        void completeExecution_successful_lastOperation_multipleHps() {
            mockBaseCompleteSuccess();
            when(operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId()))
                    .thenReturn(List.of(operation1)); // operation1 is the only active op

            Hp hp2 = new Hp(UUID.randomUUID(), workOrder, "HP-002", 2, new BigDecimal("5.000"), "PZA", HpPriority.NORMAL, HpStatus.PLANNED, "Desc", user, NOW, NOW);
            when(hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(workOrder.getId()))
                    .thenReturn(List.of(hp, hp2));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            OperationExecution completed = executionService.completeExecution(cmd);

            assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(hp.getStatus()).isEqualTo(HpStatus.PRODUCTION_COMPLETED);
            verify(hpRepository).save(hp);

            // WorkOrder stays IN_PRODUCTION because hp2 is PLANNED
            assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.IN_PRODUCTION);
            verify(workOrderRepository, never()).save(workOrder);
        }

        @Test
        @DisplayName("completeExecution successful on last operation when all non-cancelled HPs completed: WorkOrder becomes COMPLETED")
        void completeExecution_successful_lastOperation_allHpsCompleted() {
            mockBaseCompleteSuccess();
            when(operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId()))
                    .thenReturn(List.of(operation1));

            Hp hp2 = new Hp(UUID.randomUUID(), workOrder, "HP-002", 2, new BigDecimal("5.000"), "PZA", HpPriority.NORMAL, HpStatus.PRODUCTION_COMPLETED, "Desc", user, NOW, NOW);
            Hp hp3Cancelled = new Hp(UUID.randomUUID(), workOrder, "HP-003", 3, new BigDecimal("2.000"), "PZA", HpPriority.NORMAL, HpStatus.CANCELLED, "Desc", user, NOW, NOW);
            when(hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(workOrder.getId()))
                    .thenReturn(List.of(hp, hp2, hp3Cancelled));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            OperationExecution completed = executionService.completeExecution(cmd);

            assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(hp.getStatus()).isEqualTo(HpStatus.PRODUCTION_COMPLETED);
            verify(hpRepository).save(hp);

            // WorkOrder transitions to COMPLETED (productive close)
            assertThat(workOrder.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
            verify(workOrderRepository).save(workOrder);
        }

        @Test
        @DisplayName("completeExecution throws NoSuchElementException when execution does not exist")
        void completeExecution_executionNotFound() {
            UUID unknownId = UUID.randomUUID();
            when(operationExecutionRepository.findByIdForUpdate(unknownId)).thenReturn(Optional.empty());

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    unknownId, new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(NoSuchElementException.class)
                    .hasMessageContaining("Execution not found");
        }

        @Test
        @DisplayName("completeExecution throws InvalidExecutionStateException when execution already COMPLETED")
        void completeExecution_notInProgress() {
            activeExecution.complete(new BigDecimal("10.000"), NOW.minusSeconds(60));
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(InvalidExecutionStateException.class)
                    .hasMessageContaining("IN_PROGRESS");
        }

        @Test
        @DisplayName("completeExecution throws InvalidProcessedQuantityException when processedQty != plannedQty")
        void completeExecution_quantityMismatch() {
            mockBaseCompleteSuccess();

            // Case A: processedQty less than planned
            CompleteExecutionCommand cmdUnder = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("9.999"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmdUnder))
                    .isInstanceOf(InvalidProcessedQuantityException.class)
                    .hasMessageContaining("10.000");

            // Case B: processedQty greater than planned
            CompleteExecutionCommand cmdOver = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.001"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmdOver))
                    .isInstanceOf(InvalidProcessedQuantityException.class)
                    .hasMessageContaining("10.000");
        }

        @Test
        @DisplayName("completeExecution throws ResourceBusyException when token does not match execution device")
        void completeExecution_deviceMismatch() {
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));
            when(workOrderRepository.findByIdForUpdate(workOrder.getId())).thenReturn(Optional.of(workOrder));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            Device otherDevice = new Device(UUID.randomUUID(), company, "TAB-999", "Other Tablet", DeviceType.TABLET, DeviceStatus.ACTIVE, "hash", NOW, NOW, NOW);
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(otherDevice));
            when(deviceRepository.findByIdForUpdate(otherDevice.getId())).thenReturn(Optional.of(otherDevice));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining("device");
        }

        @Test
        @DisplayName("completeExecution throws AccessDeniedException when authenticated worker does not match execution worker")
        void completeExecution_workerMismatch() {
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));
            when(workOrderRepository.findByIdForUpdate(workOrder.getId())).thenReturn(Optional.of(workOrder));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));
            when(machineRepository.findByIdForUpdate(machine.getId())).thenReturn(Optional.of(machine));

            Worker otherWorker = new Worker(UUID.randomUUID(), company, "EMP-099", "Mario", "Rossi", "87654321", true, NOW, NOW);
            User otherUser = new User(user.getId(), company, otherWorker, user.getUsername(), "hash", UserStatus.ACTIVE, NOW, NOW);
            when(userRepository.findById(user.getId())).thenReturn(Optional.of(otherUser));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("worker");
        }

        @Test
        @DisplayName("completeExecution throws AccessDeniedException when authenticated user does not match execution user")
        void completeExecution_userMismatch_throwsAccessDeniedException() {
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));
            when(workOrderRepository.findByIdForUpdate(workOrder.getId())).thenReturn(Optional.of(workOrder));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));

            User otherUser = new User(UUID.randomUUID(), company, worker, "different.user", "hash", UserStatus.ACTIVE, NOW, NOW);
            when(userRepository.findById(user.getId())).thenReturn(Optional.of(otherUser));

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("user");
        }

        @Test
        @DisplayName("completeExecution throws WorkstationMismatchException when device is reassigned to another workstation")
        void completeExecution_deviceReassignedToDifferentWorkstation_throwsWorkstationMismatchException() {
            when(operationExecutionRepository.findByIdForUpdate(activeExecution.getId())).thenReturn(Optional.of(activeExecution));
            when(workOrderRepository.findByIdForUpdate(workOrder.getId())).thenReturn(Optional.of(workOrder));
            when(operationRepository.findByIdForUpdate(operation1.getId())).thenReturn(Optional.of(operation1));
            when(workstationRepository.findByIdForUpdate(workstation.getId())).thenReturn(Optional.of(workstation));
            when(deviceContextResolver.findDeviceByToken(VALID_TOKEN)).thenReturn(Optional.of(device));
            when(deviceRepository.findByIdForUpdate(device.getId())).thenReturn(Optional.of(device));

            // Device is actively assigned to manualWorkstation instead of workstation
            DeviceAssignment otherDevAssoc = DeviceAssignment.create(device, manualWorkstation, "reassigned", "admin", NOW.minusSeconds(100));
            when(deviceContextResolver.findActiveDeviceAssignment(device.getId())).thenReturn(Optional.of(otherDevAssoc));

            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
            when(policyService.isAreaInScope(authentication, area.getId())).thenReturn(true);

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(WorkstationMismatchException.class)
                    .hasMessageContaining("Device is assigned to workstation");
        }

        @Test
        @DisplayName("completeExecution throws MachineNotAvailableException when machine status is not EN_PRODUCCION")
        void completeExecution_machineNotEnProduccion_throwsMachineNotAvailableException() {
            mockBaseCompleteSuccess();
            machine.setOperationalStatus(OperationalStatus.OPERATIVA); // Wrong status for complete

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(MachineNotAvailableException.class)
                    .hasMessageContaining("status");
        }

        @Test
        @DisplayName("completeExecution throws ResourceBusyException when active downtime exists")
        void completeExecution_activeDowntimeExists_throwsResourceBusyException() {
            UUID execId = activeExecution.getId();
            when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
            when(operationExecutionRepository.findByIdForUpdate(execId)).thenReturn(Optional.of(activeExecution));
            when(downtimeEventRepository.existsActiveByExecutionId(execId)).thenReturn(true);

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    execId, new BigDecimal("10.000"), VALID_TOKEN, authentication
            );

            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(ResourceBusyException.class)
                    .hasMessageContaining("parada activa");
        }

        @Test
        @DisplayName("completeExecution successful on rework operation when processedQty matches reworkQty (not plannedQty)")
        void completeExecution_reworkOperation_successfulWithReworkQty() {
            mockBaseCompleteSuccess();
            when(operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId()))
                    .thenReturn(List.of(operation1));

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);

            ReworkCycle rc = ReworkCycle.create(
                    UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, user, NOW
            );
            operation1.setReworkCycle(rc);

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("2.000"), VALID_TOKEN, authentication
            );
            OperationExecution completed = executionService.completeExecution(cmd);

            assertThat(completed.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
            assertThat(completed.getProcessedQty()).isEqualByComparingTo("2.000");
            assertThat(hp.getStatus()).isEqualTo(HpStatus.PRODUCTION_COMPLETED);
        }

        @Test
        @DisplayName("completeExecution throws InvalidProcessedQuantityException when rework operation processedQty matches plannedQty instead of reworkQty")
        void completeExecution_reworkOperation_throwsWhenProcessedMatchesPlannedInsteadOfRework() {
            mockBaseCompleteSuccess();

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);

            ReworkCycle rc = ReworkCycle.create(
                    UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, user, NOW
            );
            operation1.setReworkCycle(rc);

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("10.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(InvalidProcessedQuantityException.class)
                    .hasMessageContaining("2.000");
        }

        @Test
        @DisplayName("completeExecution throws InvalidProcessedQuantityException when rework operation processedQty does not match target")
        void completeExecution_reworkOperation_throwsWhenProcessedQtyMismatch() {
            mockBaseCompleteSuccess();

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);

            ReworkCycle rc = ReworkCycle.create(
                    UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, user, NOW
            );
            operation1.setReworkCycle(rc);

            CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                    activeExecution.getId(), new BigDecimal("1.000"), VALID_TOKEN, authentication
            );
            assertThatThrownBy(() -> executionService.completeExecution(cmd))
                    .isInstanceOf(InvalidProcessedQuantityException.class)
                    .hasMessageContaining("2.000");
        }
    }
}
