package com.mecapro.mes.execution.api;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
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
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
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
import com.mecapro.mes.resources.domain.Capability;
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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Execution Controller Security Integration Tests (PostgreSQL 18)")
class ExecutionControllerSecurityIT extends ProductionApiBaseIT {

    @Autowired private WorkerRepository workerRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceTokenService deviceTokenService;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private OperationExecutionRepository operationExecutionRepository;
    @Autowired private PlanningService planningService;

    private Worker worker1;
    private Worker worker2;

    private String operarioPl2Username;
    private String operario2Pl2Username;
    private String operarioPl4Username;
    private String readOnlyUsername;
    private String plannerUsername;

    private Workstation workstation1;
    private Workstation workstation2;
    private Workstation workstationPlant4;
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
    private Shift shift;
    private Role roleOperario;

    @BeforeEach
    void setUpExecutionFixtures() {
        Instant now = Instant.now();
        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // 1. Create Permissions
        Permission pExecIniciar = getOrCreatePermission("EJECUCION_INICIAR", "Iniciar Ejecución", "EXECUTION");
        Permission pExecFinalizar = getOrCreatePermission("EJECUCION_FINALIZAR", "Finalizar Ejecución", "EXECUTION");
        Permission pExecVer = getOrCreatePermission("EJECUCION_VER", "Ver Ejecución", "EXECUTION");
        Permission pProgVer = getOrCreatePermission("PROGRAMACION_VER", "Ver Programación", "PLANNING");
        Permission pProgCrear = getOrCreatePermission("PROGRAMACION_CREAR", "Crear Programación", "PLANNING");

        // 2. Create Roles
        roleOperario = new Role(UUID.randomUUID(), "ROLE_OP_" + suffix, "Operator", null, now);
        roleOperario.addPermission(pExecIniciar);
        roleOperario.addPermission(pExecFinalizar);
        roleOperario.addPermission(pExecVer);
        roleOperario = roleRepository.save(roleOperario);

        Role roleReadOnly = new Role(UUID.randomUUID(), "ROLE_RO_EXEC_" + suffix, "Read Only", null, now);
        roleReadOnly.addPermission(pExecVer);
        roleReadOnly = roleRepository.save(roleReadOnly);

        Role rolePlanner = new Role(UUID.randomUUID(), "ROLE_PLN_" + suffix, "Planner", null, now);
        rolePlanner.addPermission(pProgVer);
        rolePlanner.addPermission(pProgCrear);
        rolePlanner = roleRepository.save(rolePlanner);

        // 3. Create Workers
        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-1-" + suffix, "Carlos", "Operario", "12345678", true, now, now
        ));
        worker2 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-2-" + suffix, "Mario", "Operario", "87654321", true, now, now
        ));

        // 4. Create Users
        operarioPl2Username = "operario.pl2." + suffix;
        User uOp1 = new User(UUID.randomUUID(), company, worker1, operarioPl2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp1.addRole(roleOperario);
        uOp1 = userRepository.save(uOp1);
        userScopeRepository.save(UserScope.ofArea(uOp1, areaMec2, now));

        operario2Pl2Username = "operario2.pl2." + suffix;
        User uOp2 = new User(UUID.randomUUID(), company, worker2, operario2Pl2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp2.addRole(roleOperario);
        uOp2 = userRepository.save(uOp2);
        userScopeRepository.save(UserScope.ofArea(uOp2, areaMec2, now));

        // Operario scoped to Plant 4 (out of Plant 2 area)
        Area areaP4 = areaRepository.save(new Area(
                UUID.randomUUID(), plant4, "ARE-P4-" + suffix, "Area P4", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        operarioPl4Username = "operario.pl4." + suffix;
        User uOp4 = new User(UUID.randomUUID(), company, worker1, operarioPl4Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp4.addRole(roleOperario);
        uOp4 = userRepository.save(uOp4);
        userScopeRepository.save(UserScope.ofPlant(uOp4, plant4, now));

        readOnlyUsername = "ro.exec." + suffix;
        User uRo = new User(UUID.randomUUID(), company, worker1, readOnlyUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uRo.addRole(roleReadOnly);
        uRo = userRepository.save(uRo);
        userScopeRepository.save(UserScope.ofArea(uRo, areaMec2, now));

        plannerUsername = "planner." + suffix;
        User uPln = new User(UUID.randomUUID(), company, null, plannerUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uPln.addRole(rolePlanner);
        uPln = userRepository.save(uPln);
        userScopeRepository.save(UserScope.ofPlant(uPln, plant2, now));

        // 5. Shift
        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH1-" + suffix, "Turno Mañana",
                LocalTime.of(7, 0), LocalTime.of(15, 30), true, now
        ));

        // 6. Workstations & Machines & Devices
        workstation1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS1-" + suffix, "Torno Haas",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH1-" + suffix, "Haas ST20", "CNC", "Haas", "ST-20",
                "SN1-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine1.getCapabilities().add(capTorno);
        machine1 = machineRepository.save(machine1);
        machineAssignmentRepository.save(MachineAssignment.create(machine1, workstation1, "Assigned", "admin", now));

        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-1-" + suffix, "Tablet Torno", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash1-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device1, workstation1, "Assigned", "admin", now));
        token1 = deviceTokenService.provisionToken(device1.getId()).deviceToken();

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS2-" + suffix, "Centro Fresa",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH2-" + suffix, "Haas VF2", "CNC", "Haas", "VF-2",
                "SN2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine2.getCapabilities().add(capFresa);
        machine2 = machineRepository.save(machine2);
        machineAssignmentRepository.save(MachineAssignment.create(machine2, workstation2, "Assigned", "admin", now));

        device2 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-2-" + suffix, "Tablet Fresa", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash2-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device2, workstation2, "Assigned", "admin", now));
        token2 = deviceTokenService.provisionToken(device2.getId()).deviceToken();

        Workstation workstationRev = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS-REV-" + suffix, "Puesto Revocado",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        deviceRevoked = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-REV-" + suffix, "Tablet Revocada", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashRev-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(deviceRevoked, workstationRev, "Assigned", "admin", now));
        tokenRevoked = deviceTokenService.provisionToken(deviceRevoked.getId()).deviceToken();
        deviceTokenService.revokeToken(deviceRevoked.getId());

        deviceUnassigned = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-UNASS-" + suffix, "Tablet Sin Asignar", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashUnass-" + suffix, now, now, now
        ));
        tokenUnassigned = deviceTokenService.provisionToken(deviceUnassigned.getId()).deviceToken();

        workstationPlant4 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaP4, "WS-P4-" + suffix, "Torno P4",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
    }

    private OperationSchedule createScheduledOperation(Workstation ws, Capability cap, LocalDate date) {
        Plant plant = (workstationPlant4 != null && ws.getId().equals(workstationPlant4.getId())) ? plant4 : plant2;
        User creator = userRepository.findByUsername(adminUsername).orElseThrow();
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "WO-EXE-" + UUID.randomUUID().toString().substring(0, 6),
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc", new BigDecimal("10.000"), "PZA",
                null, LocalDate.now(clock).plusDays(10), creator.getId()
        );
        Hp hp = hpService.createHp(
                wo.getId(), "HP-EXE-" + UUID.randomUUID().toString().substring(0, 6), 1, new BigDecimal("10.000"), "PZA",
                HpPriority.NORMAL, "Desc HP", creator.getId()
        );
        Set<UUID> caps = cap != null ? Set.of(cap.getId()) : Set.of();
        Operation op = operationService.addOperation(
                hp.getId(), 10, "OP10", "TORNEADO", "Desc OP", 60, caps, creator.getId()
        );
        workOrderService.confirmWorkOrder(wo.getId());

        User planner = userRepository.findByUsername(plannerUsername).orElseThrow();
        return planningService.scheduleOperation(new ScheduleOperationCommand(
                op.getId(), ws.getId(), shift.getId(), date, 1, planner.getId()
        ));
    }

    private ResultActions postWithAuthAndDevice(String url, String json, SessionHolder session, String deviceToken) throws Exception {
        var req = post(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        if (deviceToken != null) {
            req.header(ExecutionController.DEVICE_TOKEN_HEADER, deviceToken);
        }
        if (json != null) {
            req.content(json);
        }
        return mockMvc.perform(req);
    }

    private ResultActions getWithAuthAndDevice(String url, SessionHolder session, String deviceToken) throws Exception {
        var req = get(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        if (deviceToken != null) {
            req.header(ExecutionController.DEVICE_TOKEN_HEADER, deviceToken);
        }
        return mockMvc.perform(req);
    }

    private ResultActions postUnauthenticatedWithCsrfAndDevice(String url, String json, String deviceToken) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        var req = post(url)
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        if (deviceToken != null) {
            req.header(ExecutionController.DEVICE_TOKEN_HEADER, deviceToken);
        }
        if (json != null) {
            req.content(json);
        }
        return mockMvc.perform(req);
    }

    // =========================================================================
    // 1. START TESTS (POST /api/v1/schedules/{scheduleId}/executions/start)
    // =========================================================================
    @Nested
    @DisplayName("1. Start Execution Endpoint Tests")
    class StartExecutionTests {

        @Test
        @DisplayName("1. Unauthenticated request returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            postUnauthenticatedWithCsrfAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, token1)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("2. Authenticated user missing EJECUCION_INICIAR authority returns 403 ACCESS_DENIED")
        void missingAuthority_returns403() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(readOnlyUsername); // Only has EJECUCION_VER

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("3a. Missing CSRF token returns 403 ACCESS_DENIED")
        void missingCsrf_returns403() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            mockMvc.perform(post("/api/v1/schedules/" + sch.getId() + "/executions/start")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("3b. Invalid CSRF token returns 403 ACCESS_DENIED")
        void invalidCsrf_returns403() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            mockMvc.perform(post("/api/v1/schedules/" + sch.getId() + "/executions/start")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .cookie(new Cookie("XSRF-TOKEN", "invalid-csrf-cookie"))
                            .header("X-XSRF-TOKEN", "different-invalid-csrf-header")
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("4. Valid permission but out of scope returns 403 ACCESS_DENIED")
        void outOfScope_returns403() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock)); // In Plant 2 Area
            SessionHolder session = login(operarioPl4Username); // Scoped to Plant 4

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("5. Missing device token header returns 401 UNAUTHENTICATED")
        void missingDeviceToken_returns401() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("6. Blank device token header returns 401 UNAUTHENTICATED")
        void blankDeviceToken_returns401() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, "   ")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("7a. Non-existent device token returns 401 UNAUTHENTICATED")
        void invalidDeviceToken_returns401() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, "invalid_token_999")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("7b. Revoked device token returns 401 UNAUTHENTICATED")
        void revokedDeviceToken_returns401() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("7c. Valid device token without active assignment returns 422 UNPROCESSABLE_ENTITY (DEVICE_NOT_CONFIGURED)")
        void deviceWithoutActiveAssignment_returns422() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, tokenUnassigned)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("8. Schedule on another workstation returns 422 UNPROCESSABLE_ENTITY (WorkstationMismatch)")
        void workstationMismatch_returns422() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation2, capFresa, LocalDate.now(clock)); // On WS2
            SessionHolder session = login(operarioPl2Username);

            // Using token1 (assigned to WS1) on schedule belonging to WS2
            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("9. Future scheduled date returns 422 UNPROCESSABLE_ENTITY (ExecutionTooEarly)")
        void futureDate_returns422() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock).plusDays(1));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("10a. Machine not available (DETENIDA) returns 422 UNPROCESSABLE_ENTITY")
        void machineNotAvailable_returns422() throws Exception {
            machine1.setOperationalStatus(OperationalStatus.DETENIDA);
            machineRepository.save(machine1);

            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));

            // restore machine
            machine1.setOperationalStatus(OperationalStatus.OPERATIVA);
            machineRepository.save(machine1);
        }

        @Test
        @DisplayName("10b. Machine in EN_PRODUCCION without active execution returns 422 UNPROCESSABLE_ENTITY")
        void machineInProductionWithoutActiveExecution_returns422() throws Exception {
            machine1.setOperationalStatus(OperationalStatus.EN_PRODUCCION);
            machineRepository.save(machine1);

            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));

            // restore machine
            machine1.setOperationalStatus(OperationalStatus.OPERATIVA);
            machineRepository.save(machine1);
        }

        @Test
        @DisplayName("10c. Machine or Workstation occupied with active execution returns 409 CONFLICT")
        void machineActiveExecutionConflict_returns409() throws Exception {
            OperationSchedule sch1 = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            // Start first execution on workstation1 / machine1
            postWithAuthAndDevice("/api/v1/schedules/" + sch1.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated());

            // Create another schedule on the same workstation
            OperationSchedule sch2 = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));

            // Starting sch2 on occupied workstation1 / machine1 must return 409 CONFLICT
            postWithAuthAndDevice("/api/v1/schedules/" + sch2.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("10d. Schedule already started returns 409 CONFLICT")
        void scheduleAlreadyStarted_returns409() throws Exception {
            OperationSchedule sch1 = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDevice("/api/v1/schedules/" + sch1.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated());

            // Starting the exact same schedule again returns 409 CONFLICT
            postWithAuthAndDevice("/api/v1/schedules/" + sch1.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("11. Valid start returns 201 CREATED, Location header, and updates DB correctly")
        void validStart_returns201_andUpdatesDb() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            ResultActions result = postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.executionId").isNotEmpty())
                    .andExpect(jsonPath("$.scheduleId").value(sch.getId().toString()))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                    .andExpect(jsonPath("$.startedAt").isNotEmpty())
                    .andExpect(jsonPath("$.completedAt").doesNotExist())
                    .andExpect(jsonPath("$.processedQty").doesNotExist())
                    .andExpect(jsonPath("$.plannedQty").value(10.0))
                    .andExpect(jsonPath("$.workstationCode").value(workstation1.getCode()))
                    .andExpect(jsonPath("$.machineCode").value(machine1.getCode()));

            String responseBody = result.andReturn().getResponse().getContentAsString();
            // Assert no sensitive leaks
            assertThat(responseBody).doesNotContain("password");
            assertThat(responseBody).doesNotContain("tokenHash");
            assertThat(responseBody).doesNotContain("version");

            // Verify Database State
            OperationSchedule updatedSch = operationScheduleRepository.findById(sch.getId()).orElseThrow();
            assertThat(updatedSch.getStatus()).isEqualTo(OperationScheduleStatus.STARTED);

            Operation updatedOp = operationRepository.findById(sch.getOperation().getId()).orElseThrow();
            assertThat(updatedOp.getStatus()).isEqualTo(OperationStatus.IN_PROGRESS);

            Hp updatedHp = hpRepository.findById(updatedOp.getHp().getId()).orElseThrow();
            assertThat(updatedHp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);

            WorkOrder updatedWo = workOrderRepository.findById(updatedHp.getWorkOrder().getId()).orElseThrow();
            assertThat(updatedWo.getStatus()).isEqualTo(WorkOrderStatus.IN_PRODUCTION);

            Machine updatedMch = machineRepository.findById(machine1.getId()).orElseThrow();
            assertThat(updatedMch.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);
        }
    }

    // =========================================================================
    // 2. COMPLETE TESTS (POST /api/v1/executions/{executionId}/complete)
    // =========================================================================
    @Nested
    @DisplayName("2. Complete Execution Endpoint Tests")
    class CompleteExecutionTests {

        private OperationSchedule sch;
        private UUID executionId;

        @BeforeEach
        void startAnExecution() throws Exception {
            sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);
            MvcResult res = postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = res.getResponse().getHeader("Location");
            assertThat(location).isNotNull();
            executionId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        }

        @Test
        @DisplayName("12. Unauthenticated complete returns 401 UNAUTHENTICATED")
        void completeUnauthenticated_returns401() throws Exception {
            postUnauthenticatedWithCsrfAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", token1)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("13. Missing EJECUCION_FINALIZAR returns 403 ACCESS_DENIED")
        void completeMissingAuthority_returns403() throws Exception {
            SessionHolder session = login(readOnlyUsername);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("14a. Missing CSRF on complete returns 403")
        void completeMissingCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/executions/" + executionId + "/complete")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"processedQty\":10.000}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("14b. Invalid CSRF on complete returns 403")
        void completeInvalidCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/executions/" + executionId + "/complete")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .cookie(new Cookie("XSRF-TOKEN", "invalid-csrf-cookie"))
                            .header("X-XSRF-TOKEN", "different-invalid-csrf-header")
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"processedQty\":10.000}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("14c. Missing device token on complete returns 401 UNAUTHENTICATED")
        void completeMissingDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("14d. Invalid or revoked device token on complete returns 401 UNAUTHENTICATED")
        void completeInvalidOrRevokedDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, "non_existent_token_123")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("15. Out of scope complete returns 403 ACCESS_DENIED")
        void completeOutOfScope_returns403() throws Exception {
            SessionHolder session = login(operarioPl4Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("16. Wrong user complete returns 403 ACCESS_DENIED (Ownership protection)")
        void completeWrongUser_returns403() throws Exception {
            SessionHolder session = login(operario2Pl2Username); // user2 != uOp1
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("16b. User with different worker on complete returns 403 ACCESS_DENIED")
        void completeWrongWorker_returns403() throws Exception {
            User u3 = new User(
                    UUID.randomUUID(), company, worker2, "op3." + suffix, passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, Instant.now(), Instant.now()
            );
            u3.addRole(roleOperario);
            u3 = userRepository.save(u3);
            userScopeRepository.save(UserScope.ofArea(u3, areaMec2, Instant.now()));

            SessionHolder session3 = login(u3.getUsername());
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session3, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("17. Wrong device token on complete returns 409 CONFLICT (ResourceBusy)")
        void completeWrongDevice_returns409() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            // Presenting token2 (tablet 2) instead of token1 (tablet 1 that started it)
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token2)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("18. ProcessedQty null returns 400 VALIDATION_ERROR")
        void completeProcessedQtyNull_returns400() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{}", session, token1)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("19. ProcessedQty zero returns 400 VALIDATION_ERROR")
        void completeProcessedQtyZero_returns400() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":0}", session, token1)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("20. ProcessedQty negative returns 400 VALIDATION_ERROR")
        void completeProcessedQtyNegative_returns400() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":-5.000}", session, token1)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("21. ProcessedQty != plannedQty returns 422 UNPROCESSABLE_ENTITY (InvalidProcessedQuantity)")
        void completeProcessedQtyMismatch_returns422() throws Exception {
            SessionHolder session = login(operarioPl2Username);

            // Under planned
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":9.999}", session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));

            // Over planned
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.001}", session, token1)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("22. Valid complete returns 200 OK and updates DB lifecycle")
        void validComplete_returns200_andUpdatesDb() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            ResultActions res = postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.executionId").value(executionId.toString()))
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.completedAt").isNotEmpty())
                    .andExpect(jsonPath("$.processedQty").value(10.0));

            // Verify Database
            OperationExecution exec = operationExecutionRepository.findById(executionId).orElseThrow();
            assertThat(exec.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);

            Operation op = operationRepository.findById(sch.getOperation().getId()).orElseThrow();
            assertThat(op.getStatus()).isEqualTo(OperationStatus.COMPLETED);

            Machine mch = machineRepository.findById(machine1.getId()).orElseThrow();
            assertThat(mch.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);

            // Double complete attempt returns 409
            postWithAuthAndDevice("/api/v1/executions/" + executionId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
    }

    // =========================================================================
    // 3. ACTIVE EXECUTION TESTS (GET /api/v1/executions/active)
    // =========================================================================
    @Nested
    @DisplayName("3. Active Execution Endpoint Tests")
    class ActiveExecutionTests {

        @Test
        @DisplayName("23. Missing EJECUCION_VER returns 403 ACCESS_DENIED")
        void activeMissingAuthority_returns403() throws Exception {
            SessionHolder session = login(noPermUsername);
            getWithAuthAndDevice("/api/v1/executions/active", session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("24a. Invalid device token returns 401 UNAUTHENTICATED")
        void activeInvalidToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuthAndDevice("/api/v1/executions/active", session, "invalid_token_xyz")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("24b. Revoked device token on active returns 401 UNAUTHENTICATED")
        void activeRevokedToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuthAndDevice("/api/v1/executions/active", session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("24c. Device without assignment on active returns 422 UNPROCESSABLE_ENTITY")
        void activeDeviceWithoutAssignment_returns422() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuthAndDevice("/api/v1/executions/active", session, tokenUnassigned)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("25. No active execution returns 204 NO_CONTENT with empty body")
        void activeNone_returns204() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuthAndDevice("/api/v1/executions/active", session, token1)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("26. Active execution returns 200 OK after start and 204 after complete")
        void activeFlow_startThenActiveThenComplete() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);

            // Start
            MvcResult startRes = postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = startRes.getResponse().getHeader("Location");
            UUID execId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));

            // Query active -> 200 OK
            getWithAuthAndDevice("/api/v1/executions/active", session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.executionId").value(execId.toString()))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                    .andExpect(jsonPath("$.startedAt").isNotEmpty());

            // Complete
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/complete", "{\"processedQty\":10.000}", session, token1)
                    .andExpect(status().isOk());

            // Query active -> 204 No Content
            getWithAuthAndDevice("/api/v1/executions/active", session, token1)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("27. Active execution started by user A is not exposed to user B (returns 204 NO_CONTENT)")
        void activeDifferentUser_returns204() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder sessionA = login(operarioPl2Username);

            // User A starts execution on tablet 1
            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, sessionA, token1)
                    .andExpect(status().isCreated());

            // User B queries active on tablet 1 -> returns 204 No Content
            SessionHolder sessionB = login(operario2Pl2Username);
            getWithAuthAndDevice("/api/v1/executions/active", sessionB, token1)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }
    }

    // =========================================================================
    // 4. GET BY ID TESTS (GET /api/v1/executions/{executionId})
    // =========================================================================
    @Nested
    @DisplayName("4. Get Execution By ID Tests")
    class GetByIdTests {

        private UUID execId;

        @BeforeEach
        void startExecution() throws Exception {
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));
            SessionHolder session = login(operarioPl2Username);
            MvcResult res = postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = res.getResponse().getHeader("Location");
            execId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        }

        @Test
        @DisplayName("28. Missing EJECUCION_VER returns 403 ACCESS_DENIED")
        void getByIdMissingAuthority_returns403() throws Exception {
            SessionHolder session = login(noPermUsername);
            getWithAuth("/api/v1/executions/" + execId, session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("29. Out of scope returns 403 ACCESS_DENIED")
        void getByIdOutOfScope_returns403() throws Exception {
            SessionHolder session = login(operarioPl4Username); // Scoped to Plant 4
            getWithAuth("/api/v1/executions/" + execId, session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("30. Execution not found returns 404 RESOURCE_NOT_FOUND")
        void getByIdNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuth("/api/v1/executions/" + UUID.randomUUID(), session)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("31. Valid get by ID returns 200 OK")
        void getByIdValid_returns200() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuth("/api/v1/executions/" + execId, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.executionId").value(execId.toString()))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        }
    }

    // =========================================================================
    // 5. SECURITY ORDER TEST (Section 9 & 17)
    // =========================================================================
    @Nested
    @DisplayName("5. Security Order: Scope Precedes Technical/Physical Rules")
    class SecurityOrderTests {

        @Test
        @DisplayName("32. User with permission but out of scope + schedule exists + incompatible device => returns 403 (Scope precedes Device/Technical rules)")
        void scopePrecedesPhysicalTechnicalRules() throws Exception {
            // Schedule created in Plant 2
            OperationSchedule sch = createScheduledOperation(workstation1, capTorno, LocalDate.now(clock));

            // Operario with EJECUCION_INICIAR but scoped exclusively to Plant 4
            SessionHolder sessionPl4 = login(operarioPl4Username);

            // Attempting to start with an incompatible device or token from Plant 2 or invalid token
            // Must fail with 403 ACCESS_DENIED, NOT 422 or 409
            postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, sessionPl4, token2)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }
}
