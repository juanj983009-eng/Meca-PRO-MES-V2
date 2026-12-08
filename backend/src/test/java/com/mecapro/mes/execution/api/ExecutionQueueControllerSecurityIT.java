package com.mecapro.mes.execution.api;

import com.mecapro.mes.execution.api.dto.ExecutionQueueItemResponse;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.api.dto.FloorQueueItemDto;
import com.mecapro.mes.planning.application.PlanningService;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.api.ProductionApiBaseIT;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Execution Queue Controller Security Integration Tests (PostgreSQL 18)")
class ExecutionQueueControllerSecurityIT extends ProductionApiBaseIT {

    @Autowired private WorkerRepository workerRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceTokenService deviceTokenService;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private PlanningService planningService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Worker worker1;

    private String operarioPl2Username;
    private String operarioPl4Username;
    private String readOnlyUsername;
    private String noPermUsername;

    private Workstation workstation1;
    private Workstation workstation2;
    private Machine machine1;
    private Machine machine2;
    private Device device1;
    private String token1;
    private Device device2;
    private String token2;
    private Device deviceRevoked;
    private String tokenRevoked;
    private Device deviceUnassigned;
    private String tokenUnassigned;
    private Shift shift1;
    private Shift shift2;
    private Role roleOperario;

    @BeforeEach
    void setUpExecutionQueueFixtures() {
        Instant now = Instant.now();
        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // 1. Permissions
        Permission pExecIniciar = getOrCreatePermission("EJECUCION_INICIAR", "Iniciar Ejecución", "EXECUTION");
        Permission pExecFinalizar = getOrCreatePermission("EJECUCION_FINALIZAR", "Finalizar Ejecución", "EXECUTION");
        Permission pExecVer = getOrCreatePermission("EJECUCION_VER", "Ver Ejecución", "EXECUTION");
        Permission pProgVer = getOrCreatePermission("PROGRAMACION_VER", "Ver Programación", "PLANNING");
        Permission pProgCrear = getOrCreatePermission("PROGRAMACION_CREAR", "Crear Programación", "PLANNING");

        // 2. Roles
        roleOperario = new Role(UUID.randomUUID(), "ROLE_OP_EQ_" + suffix, "Operator", null, now);
        roleOperario.addPermission(pExecIniciar);
        roleOperario.addPermission(pExecFinalizar);
        roleOperario.addPermission(pExecVer);
        roleOperario.addPermission(pProgVer);
        roleOperario.addPermission(pProgCrear);
        roleOperario = roleRepository.save(roleOperario);

        Role roleReadOnly = new Role(UUID.randomUUID(), "ROLE_RO_EQ_" + suffix, "Read Only", null, now);
        roleReadOnly.addPermission(pExecVer);
        roleReadOnly = roleRepository.save(roleReadOnly);

        Role roleNoPerm = new Role(UUID.randomUUID(), "ROLE_NONE_EQ_" + suffix, "No Perm", null, now);
        roleNoPerm = roleRepository.save(roleNoPerm);

        // 3. Worker
        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-EQ-" + suffix, "Carlos", "Operario", "12345678", true, now, now
        ));

        // 4. Users
        operarioPl2Username = "op.pl2.eq." + suffix;
        User uOp1 = new User(UUID.randomUUID(), company, worker1, operarioPl2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp1.addRole(roleOperario);
        uOp1 = userRepository.save(uOp1);
        userScopeRepository.save(UserScope.ofArea(uOp1, areaMec2, now));

        Area areaP4 = areaRepository.save(new Area(
                UUID.randomUUID(), plant4, "ARE-EQ-P4-" + suffix, "Area P4", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        operarioPl4Username = "op.pl4.eq." + suffix;
        User uOp4 = new User(UUID.randomUUID(), company, worker1, operarioPl4Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp4.addRole(roleOperario);
        uOp4 = userRepository.save(uOp4);
        userScopeRepository.save(UserScope.ofPlant(uOp4, plant4, now));

        readOnlyUsername = "ro.eq." + suffix;
        User uRo = new User(UUID.randomUUID(), company, worker1, readOnlyUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uRo.addRole(roleReadOnly);
        uRo = userRepository.save(uRo);
        userScopeRepository.save(UserScope.ofArea(uRo, areaMec2, now));

        noPermUsername = "noperm.eq." + suffix;
        User uNone = new User(UUID.randomUUID(), company, worker1, noPermUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uNone.addRole(roleNoPerm);
        uNone = userRepository.save(uNone);
        userScopeRepository.save(UserScope.ofArea(uNone, areaMec2, now));

        // 5. Shifts (shift1: morning 07:00, shift2: afternoon 15:30)
        shift1 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH1-EQ-" + suffix, "Turno Mañana",
                LocalTime.of(7, 0), LocalTime.of(15, 30), true, now
        ));
        shift2 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH2-EQ-" + suffix, "Turno Tarde",
                LocalTime.of(15, 30), LocalTime.of(23, 0), true, now
        ));

        // 6. Workstations & Machines & Devices
        workstation1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS1-EQ-" + suffix, "Torno Haas 1",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "M1-EQ-" + suffix, "Haas ST20", "CNC", "Haas", "ST-20",
                "SN1-EQ-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine1.getCapabilities().add(capTorno);
        machine1 = machineRepository.save(machine1);
        machineAssignmentRepository.save(MachineAssignment.create(machine1, workstation1, "Assigned", "admin", now));

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS2-EQ-" + suffix, "Torno Haas 2",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "M2-EQ-" + suffix, "Haas VF2", "CNC", "Haas", "VF-2",
                "SN2-EQ-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine2.getCapabilities().add(capTorno);
        machine2 = machineRepository.save(machine2);
        machineAssignmentRepository.save(MachineAssignment.create(machine2, workstation2, "Assigned", "admin", now));

        // Device 1 -> Workstation 1
        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB1-EQ-" + suffix, "Tablet 1", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash1-eq-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device1, workstation1, "Assigned", "admin", now));
        token1 = deviceTokenService.provisionToken(device1.getId()).deviceToken();

        // Device 2 -> Workstation 2
        device2 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB2-EQ-" + suffix, "Tablet 2", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash2-eq-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device2, workstation2, "Assigned", "admin", now));
        token2 = deviceTokenService.provisionToken(device2.getId()).deviceToken();

        // Device Revoked
        Workstation wsRev = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WSREV-EQ-" + suffix, "Workstation Revoked",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        deviceRevoked = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TABREV-EQ-" + suffix, "Tablet Rev", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashRev-eq-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(deviceRevoked, wsRev, "Assigned", "admin", now));
        tokenRevoked = deviceTokenService.provisionToken(deviceRevoked.getId()).deviceToken();
        deviceTokenService.revokeToken(deviceRevoked.getId());

        // Device Unassigned
        deviceUnassigned = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TABUNASS-EQ-" + suffix, "Tablet Unass", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashUnass-eq-" + suffix, now, now, now
        ));
        tokenUnassigned = deviceTokenService.provisionToken(deviceUnassigned.getId()).deviceToken();
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), code, name, null, module, Instant.now()
                )));
    }

    private OperationSchedule createScheduledOperation(Workstation ws, Shift sh, LocalDate date, int queuePos) {
        User creator = userRepository.findByUsername(adminUsername).orElseThrow();
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant2.getId(), customer.getId(), "WO-EQ-" + UUID.randomUUID().toString().substring(0, 6),
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc", new BigDecimal("10.000"), "PZA",
                null, LocalDate.now(clock).plusDays(10), creator.getId()
        );
        Hp hp = hpService.createHp(
                wo.getId(), "HP-EQ-" + UUID.randomUUID().toString().substring(0, 6), 1, new BigDecimal("10.000"), "PZA",
                HpPriority.NORMAL, "Desc HP", creator.getId()
        );
        Operation op = operationService.addOperation(
                hp.getId(), 10, "OP10", "TORNEADO", "Torneado CNC", 60, Set.of(capTorno.getId()), creator.getId()
        );
        workOrderService.confirmWorkOrder(wo.getId());

        return planningService.scheduleOperation(new ScheduleOperationCommand(
                op.getId(), ws.getId(), sh.getId(), date, queuePos, creator.getId()
        ));
    }

    private ResultActions getExecutionQueue(SessionHolder session, String token) throws Exception {
        var builder = get("/api/v1/execution-queue");
        if (session != null) {
            builder.session(session.session())
                    .cookie(session.sessionCookie());
        }
        if (token != null) {
            builder.header("X-Device-Token", token);
        }
        return mockMvc.perform(builder);
    }

    // =========================================================================
    // 1. Core Security & Authentication Pipeline
    // =========================================================================
    @Nested
    @DisplayName("1. Security & Authentication Pipeline")
    class SecurityPipelineTests {

        @Test
        @DisplayName("1. Anonymous request returns 401 UNAUTHENTICATED")
        void anonymousRequest_returns401() throws Exception {
            getExecutionQueue(null, token1)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("2. User without EJECUCION_VER returns 403 ACCESS_DENIED")
        void userWithoutPermission_returns403() throws Exception {
            SessionHolder session = login(noPermUsername);
            getExecutionQueue(session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("3. Missing X-Device-Token header returns 401 UNAUTHENTICATED")
        void missingDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getExecutionQueue(session, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("4. Invalid device token returns 401 UNAUTHENTICATED")
        void invalidDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getExecutionQueue(session, "invalid_random_token_xyz")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("5. Revoked device token returns 401 UNAUTHENTICATED")
        void revokedDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getExecutionQueue(session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("6. Device without active assignment returns 422 UNPROCESSABLE_ENTITY")
        void unassignedDevice_returns422() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getExecutionQueue(session, tokenUnassigned)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("7. Device assigned to Workstation outside user scope returns 403 ACCESS_DENIED")
        void workstationOutOfScope_returns403() throws Exception {
            SessionHolder session = login(operarioPl4Username); // Scoped to Plant 4, Workstation 1 is in Plant 2
            getExecutionQueue(session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("8. Valid token + permission (read-only) + scope returns 200 OK")
        void readOnlyUser_returns200() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            SessionHolder session = login(readOnlyUsername);
            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("9. Endpoint does not accept or require workstationId parameter")
        void endpointDoesNotAcceptWorkstationId() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            SessionHolder session = login(operarioPl2Username);
            // Even if an attacker passes workstationId of workstation 2, the backend ignores it and resolves workstation 1
            mockMvc.perform(get("/api/v1/execution-queue?workstationId=" + workstation2.getId())
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .header("X-Device-Token", token1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].workstationCode").value(workstation1.getCode()));
        }
    }

    // =========================================================================
    // 2. Queue Semantics & Productive Consistency
    // =========================================================================
    @Nested
    @DisplayName("2. Queue Semantics & Productive Consistency")
    class QueueSemanticsTests {

        @Test
        @DisplayName("10. Queue item contains scheduleId, operationId and all required fields")
        void queueItemContainsRequiredFields() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].scheduleId").value(sch.getId().toString()))
                    .andExpect(jsonPath("$[0].operationId").value(sch.getOperation().getId().toString()))
                    .andExpect(jsonPath("$[0].queuePosition").value(1))
                    .andExpect(jsonPath("$[0].workOrderCode").value(sch.getOperation().getHp().getWorkOrder().getCode()))
                    .andExpect(jsonPath("$[0].hpCode").value(sch.getOperation().getHp().getCode()))
                    .andExpect(jsonPath("$[0].hpPriority").value("NORMAL"))
                    .andExpect(jsonPath("$[0].plannedQty").value(10.0))
                    .andExpect(jsonPath("$[0].unitOfMeasure").value("PZA"))
                    .andExpect(jsonPath("$[0].operationCode").value(sch.getOperation().getCode()))
                    .andExpect(jsonPath("$[0].operationType").value("TORNEADO"))
                    .andExpect(jsonPath("$[0].estimatedDurationMinutes").value(60))
                    .andExpect(jsonPath("$[0].scheduledDate").value(LocalDate.now(clock).toString()))
                    .andExpect(jsonPath("$[0].shiftId").value(shift1.getId().toString()))
                    .andExpect(jsonPath("$[0].shiftCode").value(shift1.getCode()))
                    .andExpect(jsonPath("$[0].shiftName").value(shift1.getName()))
                    .andExpect(jsonPath("$[0].workstationCode").value(workstation1.getCode()))
                    .andExpect(jsonPath("$[0].workstationName").value(workstation1.getName()));
        }

        @Test
        @DisplayName("11. Device only sees its assigned workstation schedules (isolation)")
        void deviceOnlySeesAssignedWorkstation() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            createScheduledOperation(workstation2, shift1, LocalDate.now(clock), 1);

            SessionHolder session = login(operarioPl2Username);

            // Device 1 -> only workstation 1
            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].workstationCode").value(workstation1.getCode()));

            // Device 2 -> only workstation 2
            getExecutionQueue(session, token2)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].workstationCode").value(workstation2.getCode()));
        }

        @Test
        @DisplayName("12. SCHEDULED of today appears in queue")
        void scheduledToday_appears() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("13. SCHEDULED overdue (past date) appears in queue")
        void scheduledOverdue_appears() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            // Simulate overdue by updating scheduled_date in DB
            jdbcTemplate.update("UPDATE app.operation_schedules SET scheduled_date = ? WHERE id = ?",
                    Date.valueOf(LocalDate.now(clock).minusDays(1)), sch.getId());

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("14. SCHEDULED future (tomorrow) does NOT appear in queue")
        void scheduledFuture_doesNotAppear() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock).plusDays(1), 1);
            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("15. Schedule with status STARTED does NOT appear in queue")
        void startedSchedule_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            jdbcTemplate.update("UPDATE app.operation_schedules SET status = 'STARTED' WHERE id = ?", sch.getId());

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("16. Schedule with status CANCELLED does NOT appear in queue")
        void cancelledSchedule_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            jdbcTemplate.update(
                    "UPDATE app.operation_schedules SET status = 'CANCELLED', cancelled_by_user_id = ?, cancelled_at = ?, cancellation_reason = ? WHERE id = ?",
                    admin.getId(), java.sql.Timestamp.from(Instant.now()), "Cancellation test", sch.getId()
            );

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("17. Schedule with status RESCHEDULED does NOT appear in queue")
        void rescheduledSchedule_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            jdbcTemplate.update(
                    "UPDATE app.operation_schedules SET status = 'RESCHEDULED', rescheduled_by_user_id = ?, rescheduled_at = ?, reschedule_reason = ? WHERE id = ?",
                    admin.getId(), java.sql.Timestamp.from(Instant.now()), "Rescheduling test", sch.getId()
            );

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("18. Operation not in SCHEDULED status does NOT appear in queue")
        void operationNotScheduled_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            jdbcTemplate.update("UPDATE app.operations SET status = 'PENDING' WHERE id = ?", sch.getOperation().getId());

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("19. Incompatible HP status (CANCELLED / PRODUCTION_COMPLETED) does NOT appear in queue")
        void incompatibleHp_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            jdbcTemplate.update("UPDATE app.hps SET status = 'CANCELLED' WHERE id = ?", sch.getOperation().getHp().getId());

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("20. Incompatible WorkOrder status (CANCELLED / COMPLETED) does NOT appear in queue")
        void incompatibleWorkOrder_doesNotAppear() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            jdbcTemplate.update("UPDATE app.work_orders SET status = 'CANCELLED' WHERE id = ?",
                    sch.getOperation().getHp().getWorkOrder().getId());

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("21. Deterministic ordering: scheduledDate ASC, shift startTime ASC, queuePosition ASC, id ASC")
        void deterministicOrdering() throws Exception {
            LocalDate today = LocalDate.now(clock);
            LocalDate yesterday = today.minusDays(1);

            // S1: yesterday, shift1 (07:00), pos 1
            OperationSchedule s1 = createScheduledOperation(workstation1, shift1, today, 1);
            jdbcTemplate.update("UPDATE app.operation_schedules SET scheduled_date = ? WHERE id = ?",
                    Date.valueOf(yesterday), s1.getId());

            // S2: today, shift1 (07:00), pos 1
            OperationSchedule s2 = createScheduledOperation(workstation1, shift1, today, 1);

            // S3: today, shift1 (07:00), pos 2
            OperationSchedule s3 = createScheduledOperation(workstation1, shift1, today, 2);

            // S4: today, shift2 (15:30), pos 1
            OperationSchedule s4 = createScheduledOperation(workstation1, shift2, today, 1);

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(4)))
                    .andExpect(jsonPath("$[0].scheduleId").value(s1.getId().toString()))
                    .andExpect(jsonPath("$[1].scheduleId").value(s2.getId().toString()))
                    .andExpect(jsonPath("$[2].scheduleId").value(s3.getId().toString()))
                    .andExpect(jsonPath("$[3].scheduleId").value(s4.getId().toString()));
        }

        @Test
        @DisplayName("22. Two shifts on executable date appear without current shift inference")
        void twoShiftsAppearWithoutCurrentShiftInference() throws Exception {
            LocalDate today = LocalDate.now(clock);
            OperationSchedule sMorning = createScheduledOperation(workstation1, shift1, today, 1);
            OperationSchedule sAfternoon = createScheduledOperation(workstation1, shift2, today, 1);

            SessionHolder session = login(operarioPl2Username);

            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].scheduleId").value(sMorning.getId().toString()))
                    .andExpect(jsonPath("$[1].scheduleId").value(sAfternoon.getId().toString()));
        }

        @Test
        @DisplayName("23. Active execution in progress does NOT eliminate remaining SCHEDULED items")
        void activeExecutionDoesNotEliminateRemainingScheduledItems() throws Exception {
            OperationSchedule sch1 = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            OperationSchedule sch2 = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 2);

            SessionHolder session = login(operarioPl2Username);

            // Start schedule 1
            postWithAuthAndDevice("/api/v1/schedules/" + sch1.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated());

            // Queue should still show schedule 2
            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].scheduleId").value(sch2.getId().toString()));
        }

        @Test
        @DisplayName("24. Machine in maintenance does NOT hide scheduled queue item")
        void machineInMaintenance_doesNotHideScheduledQueueItem() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);

            // Put machine 1 in MANTENIMIENTO
            jdbcTemplate.update("UPDATE app.machines SET operational_status = 'MANTENIMIENTO' WHERE id = ?", machine1.getId());

            try {
                SessionHolder session = login(operarioPl2Username);

                getExecutionQueue(session, token1)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)))
                        .andExpect(jsonPath("$[0].scheduleId").value(sch.getId().toString()))
                        .andExpect(jsonPath("$[0].operationCode").value(sch.getOperation().getCode()));
            } finally {
                // Restore machine to OPERATIVA to maintain isolation for subsequent tests
                jdbcTemplate.update("UPDATE app.machines SET operational_status = 'OPERATIVA' WHERE id = ?", machine1.getId());
            }
        }
    }

    // =========================================================================
    // 3. Data Protection & No-Leakage
    // =========================================================================
    @Nested
    @DisplayName("3. Data Protection & No-Leakage")
    class DataProtectionTests {

        @Test
        @DisplayName("25. Response does not leak password, token, hash, version or audit IDs")
        void responseDoesNotLeakSensitiveData() throws Exception {
            createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            SessionHolder session = login(operarioPl2Username);

            String body = getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).doesNotContain("password");
            assertThat(body).doesNotContain("tokenHash");
            assertThat(body).doesNotContain("version");
            assertThat(body).doesNotContain("scheduledBy");
            assertThat(body).doesNotContain("createdBy");
            assertThat(body).doesNotContain("machineId");
            assertThat(body).doesNotContain("deviceId");
            assertThat(body).doesNotContain("workerId");
            assertThat(body).doesNotContain("userId");
        }
    }

    // =========================================================================
    // 4. End-to-End Operational Flow (Queue -> START -> Active Execution)
    // =========================================================================
    @Nested
    @DisplayName("4. End-to-End Flow: Queue -> START -> Compaction -> Active")
    class EndToEndFlowTests {

        @Test
        @DisplayName("26. Queue -> START -> queue compaction -> active execution inspection")
        void queueToStartToActiveFlow() throws Exception {
            OperationSchedule sch1 = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 1);
            OperationSchedule sch2 = createScheduledOperation(workstation1, shift1, LocalDate.now(clock), 2);

            SessionHolder session = login(operarioPl2Username);

            // A. Initial queue has 2 items
            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].scheduleId").value(sch1.getId().toString()))
                    .andExpect(jsonPath("$[1].scheduleId").value(sch2.getId().toString()));

            // B. POST START on schedule 1
            postWithAuthAndDevice("/api/v1/schedules/" + sch1.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                    .andExpect(jsonPath("$.scheduleId").value(sch1.getId().toString()));

            // C. Re-query queue: schedule 1 is gone, schedule 2 remains
            getExecutionQueue(session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].scheduleId").value(sch2.getId().toString()));

            // D. Query active execution: returns the execution in progress for schedule 1
            getWithAuthAndDevice("/api/v1/executions/active", session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.scheduleId").value(sch1.getId().toString()))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        }
    }

    // =========================================================================
    // 5. Floor Queue F4 Regression
    // =========================================================================
    @Nested
    @DisplayName("5. Floor Queue F4 Regression")
    class FloorQueueRegressionTests {

        @Test
        @DisplayName("27. FloorQueueItemDto retains minimal Phase 4 projection without execution IDs")
        void floorQueueItemDtoRetainsMinimalProjection() {
            RecordComponent[] components = FloorQueueItemDto.class.getRecordComponents();
            List<String> componentNames = Arrays.stream(components)
                    .map(RecordComponent::getName)
                    .toList();

            assertThat(componentNames).containsExactly(
                    "queuePosition",
                    "operationCode",
                    "hpCode",
                    "hpPriority",
                    "workOrderCode",
                    "estimatedDurationMinutes",
                    "scheduledDate"
            );

            assertThat(componentNames).doesNotContain(
                    "scheduleId", "operationId", "workstationId", "machineId", "deviceId", "shiftId", "workerId", "userId"
            );
        }
    }

    private ResultActions postWithAuthAndDevice(String url, String content, SessionHolder session, String deviceToken) throws Exception {
        var builder = post(url)
                .contentType("application/json")
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue());
        if (deviceToken != null) {
            builder.header("X-Device-Token", deviceToken);
        }
        if (content != null) {
            builder.content(content);
        }
        return mockMvc.perform(builder);
    }

    private ResultActions getWithAuthAndDevice(String url, SessionHolder session, String deviceToken) throws Exception {
        var builder = get(url)
                .session(session.session())
                .cookie(session.sessionCookie());
        if (deviceToken != null) {
            builder.header("X-Device-Token", deviceToken);
        }
        return mockMvc.perform(builder);
    }
}
