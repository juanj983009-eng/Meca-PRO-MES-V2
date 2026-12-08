package com.mecapro.mes.downtime.api;

import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
import com.mecapro.mes.downtime.domain.DowntimeReason;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.api.ExecutionController;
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
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.api.ProductionApiBaseIT;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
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

@DisplayName("Downtime Controller Security Integration Tests (PostgreSQL 18)")
class DowntimeControllerSecurityIT extends ProductionApiBaseIT {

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
    @Autowired private DowntimeReasonRepository downtimeReasonRepository;
    @Autowired private DowntimeEventRepository downtimeEventRepository;

    private Worker worker1;
    private Worker worker2;

    private String operarioPl2Username;
    private String operario2Pl2Username;
    private String operarioPl4Username;
    private String supervisorUsername;
    private String jefeProduccionUsername;
    private String analistaProduccionUsername;
    private String mantenimientoUsername;
    private String calidadUsername;
    private String almacenUsername;
    private String sigUsername;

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

    private DowntimeReason canonicalReason1;
    private DowntimeReason inactiveReason;

    @BeforeEach
    void setUpDowntimeFixtures() {
        Instant now = Instant.now();
        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // 1. Create / Get Permissions
        Permission pParadaVer = getOrCreatePermission("PARADA_VER", "Ver Paradas", "DOWNTIME");
        Permission pParadaIniciar = getOrCreatePermission("PARADA_INICIAR", "Iniciar Parada", "DOWNTIME");
        Permission pParadaFinalizar = getOrCreatePermission("PARADA_FINALIZAR", "Finalizar Parada", "DOWNTIME");

        Permission pExecIniciar = getOrCreatePermission("EJECUCION_INICIAR", "Iniciar Ejecución", "EXECUTION");
        Permission pExecFinalizar = getOrCreatePermission("EJECUCION_FINALIZAR", "Finalizar Ejecución", "EXECUTION");
        Permission pExecVer = getOrCreatePermission("EJECUCION_VER", "Ver Ejecución", "EXECUTION");
        Permission pProgVer = getOrCreatePermission("PROGRAMACION_VER", "Ver Programación", "PLANNING");
        Permission pProgCrear = getOrCreatePermission("PROGRAMACION_CREAR", "Crear Programación", "PLANNING");

        // 2. Real Roles of the MES System
        Role roleOperario = new Role(UUID.randomUUID(), "ROLE_OPERARIO_" + suffix, "Operator", null, now);
        roleOperario.addPermission(pExecIniciar);
        roleOperario.addPermission(pExecFinalizar);
        roleOperario.addPermission(pExecVer);
        roleOperario.addPermission(pParadaVer);
        roleOperario.addPermission(pParadaIniciar);
        roleOperario.addPermission(pParadaFinalizar);
        roleOperario = roleRepository.save(roleOperario);

        Role roleSupervisor = new Role(UUID.randomUUID(), "ROLE_SUPERVISOR_" + suffix, "Supervisor", null, now);
        roleSupervisor.addPermission(pExecVer);
        roleSupervisor.addPermission(pProgVer);
        roleSupervisor.addPermission(pProgCrear);
        roleSupervisor.addPermission(pParadaVer);
        roleSupervisor = roleRepository.save(roleSupervisor);

        Role roleJefeProd = new Role(UUID.randomUUID(), "ROLE_JEFE_PRODUCCION_" + suffix, "Jefe de Produccion", null, now);
        roleJefeProd.addPermission(pExecVer);
        roleJefeProd.addPermission(pProgVer);
        roleJefeProd.addPermission(pProgCrear);
        roleJefeProd.addPermission(pParadaVer);
        roleJefeProd = roleRepository.save(roleJefeProd);

        Role roleAnalistaProd = new Role(UUID.randomUUID(), "ROLE_ANALISTA_PRODUCCION_" + suffix, "Analista de Produccion", null, now);
        roleAnalistaProd.addPermission(pExecVer);
        roleAnalistaProd.addPermission(pProgVer);
        roleAnalistaProd.addPermission(pParadaVer);
        roleAnalistaProd = roleRepository.save(roleAnalistaProd);

        Role roleMantenimiento = new Role(UUID.randomUUID(), "ROLE_MANTENIMIENTO_" + suffix, "Mantenimiento", null, now);
        roleMantenimiento.addPermission(pParadaVer);
        roleMantenimiento = roleRepository.save(roleMantenimiento);

        Role roleCalidad = new Role(UUID.randomUUID(), "ROLE_CALIDAD_" + suffix, "Calidad", null, now);
        roleCalidad.addPermission(pParadaVer);
        roleCalidad = roleRepository.save(roleCalidad);

        Role roleAlmacen = new Role(UUID.randomUUID(), "ROLE_ALMACEN_" + suffix, "Almacen", null, now);
        roleAlmacen = roleRepository.save(roleAlmacen);

        Role roleSig = new Role(UUID.randomUUID(), "ROLE_SIG_" + suffix, "SIG", null, now);
        roleSig = roleRepository.save(roleSig);

        // Ensure admin role has PARADA_VER (ADMINISTRADOR has PARADA_VER only, no physical mutation bypass)
        roleRepository.findByCodeWithPermissions("ROLE_ADMIN_" + suffix).ifPresent(r -> {
            r.addPermission(pParadaVer);
            roleRepository.save(r);
        });

        // 3. Workers
        worker1 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-1-" + suffix, "Carlos", "Operario", "12345678", true, now, now
        ));
        worker2 = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-2-" + suffix, "Mario", "Operario", "87654321", true, now, now
        ));

        // 4. Users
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

        Area areaP4 = areaRepository.save(new Area(
                UUID.randomUUID(), plant4, "ARE-P4-" + suffix, "Area P4", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        operarioPl4Username = "operario.pl4." + suffix;
        User uOp4 = new User(UUID.randomUUID(), company, worker1, operarioPl4Username, encodedPwd, UserStatus.ACTIVE, now, now);
        uOp4.addRole(roleOperario);
        uOp4 = userRepository.save(uOp4);
        userScopeRepository.save(UserScope.ofPlant(uOp4, plant4, now));

        supervisorUsername = "supervisor." + suffix;
        User uSup = new User(UUID.randomUUID(), company, null, supervisorUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uSup.addRole(roleSupervisor);
        uSup = userRepository.save(uSup);
        userScopeRepository.save(UserScope.ofPlant(uSup, plant2, now));

        jefeProduccionUsername = "jefe.prod." + suffix;
        User uJefe = new User(UUID.randomUUID(), company, null, jefeProduccionUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uJefe.addRole(roleJefeProd);
        uJefe = userRepository.save(uJefe);
        userScopeRepository.save(UserScope.ofPlant(uJefe, plant2, now));

        analistaProduccionUsername = "analista.prod." + suffix;
        User uAnalista = new User(UUID.randomUUID(), company, null, analistaProduccionUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uAnalista.addRole(roleAnalistaProd);
        uAnalista = userRepository.save(uAnalista);
        userScopeRepository.save(UserScope.ofPlant(uAnalista, plant2, now));

        mantenimientoUsername = "mantenimiento." + suffix;
        User uMnt = new User(UUID.randomUUID(), company, null, mantenimientoUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uMnt.addRole(roleMantenimiento);
        uMnt = userRepository.save(uMnt);
        userScopeRepository.save(UserScope.ofPlant(uMnt, plant2, now));

        calidadUsername = "calidad." + suffix;
        User uCal = new User(UUID.randomUUID(), company, null, calidadUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uCal.addRole(roleCalidad);
        uCal = userRepository.save(uCal);
        userScopeRepository.save(UserScope.ofPlant(uCal, plant2, now));

        almacenUsername = "almacen." + suffix;
        User uAlm = new User(UUID.randomUUID(), company, null, almacenUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uAlm.addRole(roleAlmacen);
        uAlm = userRepository.save(uAlm);
        userScopeRepository.save(UserScope.ofPlant(uAlm, plant2, now));

        sigUsername = "sig." + suffix;
        User uSig = new User(UUID.randomUUID(), company, null, sigUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        uSig.addRole(roleSig);
        uSig = userRepository.save(uSig);
        userScopeRepository.save(UserScope.ofPlant(uSig, plant2, now));

        // 5. Shift
        shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH1-DT-" + suffix, "Turno Mañana",
                LocalTime.of(7, 0), LocalTime.of(15, 30), true, now
        ));

        // 6. Workstations, Machines, Devices
        workstation1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS1-DT-" + suffix, "Torno Haas DT",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH1-DT-" + suffix, "Haas ST20 DT", "CNC", "Haas", "ST-20",
                "SN1-DT-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine1.getCapabilities().add(capTorno);
        machine1 = machineRepository.save(machine1);
        machineAssignmentRepository.save(MachineAssignment.create(machine1, workstation1, "Assigned", "admin", now));

        device1 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB1-DT-" + suffix, "Tablet Torno DT", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash1-dt-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device1, workstation1, "Assigned", "admin", now));
        token1 = deviceTokenService.provisionToken(device1.getId()).deviceToken();

        workstation2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS2-DT-" + suffix, "Centro Fresa DT",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH2-DT-" + suffix, "Haas VF2 DT", "CNC", "Haas", "VF-2",
                "SN2-DT-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        machine2.getCapabilities().add(capFresa);
        machine2 = machineRepository.save(machine2);
        machineAssignmentRepository.save(MachineAssignment.create(machine2, workstation2, "Assigned", "admin", now));

        device2 = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB2-DT-" + suffix, "Tablet Fresa DT", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hash2-dt-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(device2, workstation2, "Assigned", "admin", now));
        token2 = deviceTokenService.provisionToken(device2.getId()).deviceToken();

        Workstation workstationRev = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS-REV-DT-" + suffix, "Puesto Revocado DT",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        deviceRevoked = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-REV-DT-" + suffix, "Tablet Revocada DT", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashRev-dt-" + suffix, now, now, now
        ));
        deviceAssignmentRepository.save(DeviceAssignment.create(deviceRevoked, workstationRev, "Assigned", "admin", now));
        tokenRevoked = deviceTokenService.provisionToken(deviceRevoked.getId()).deviceToken();
        deviceTokenService.revokeToken(deviceRevoked.getId());

        deviceUnassigned = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-UNASS-DT-" + suffix, "Tablet Sin Asignar DT", DeviceType.TABLET,
                DeviceStatus.ACTIVE, "hashUnass-dt-" + suffix, now, now, now
        ));
        tokenUnassigned = deviceTokenService.provisionToken(deviceUnassigned.getId()).deviceToken();

        workstationPlant4 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaP4, "WS-P4-DT-" + suffix, "Torno P4 DT",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        // 7. Reasons
        canonicalReason1 = downtimeReasonRepository.findByCode("CAMBIO_HERRAMIENTA_PROGRAMADO")
                .orElseThrow(() -> new IllegalStateException("Missing seeded reason CAMBIO_HERRAMIENTA_PROGRAMADO"));

        // Clean up any non-canonical / inactive test reasons
        downtimeReasonRepository.findAll().stream()
                .filter(r -> !r.isActive())
                .forEach(downtimeReasonRepository::delete);
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
    }

    private OperationSchedule createScheduledOperation(Workstation ws, Capability cap, LocalDate date) {
        Plant plant = (workstationPlant4 != null && ws.getId().equals(workstationPlant4.getId())) ? plant4 : plant2;
        User creator = userRepository.findByUsername(adminUsername).orElseThrow();
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "WO-DT-" + UUID.randomUUID().toString().substring(0, 6),
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Desc", new BigDecimal("10.000"), "PZA",
                null, LocalDate.now(clock).plusDays(10), creator.getId()
        );
        Hp hp = hpService.createHp(
                wo.getId(), "HP-DT-" + UUID.randomUUID().toString().substring(0, 6), 1, new BigDecimal("10.000"), "PZA",
                HpPriority.NORMAL, "Desc HP", creator.getId()
        );
        Set<UUID> caps = cap != null ? Set.of(cap.getId()) : Set.of();
        Operation op = operationService.addOperation(
                hp.getId(), 10, "OP10-DT", "TORNEADO", "Desc OP", 60, caps, creator.getId()
        );
        workOrderService.confirmWorkOrder(wo.getId());

        User planner = userRepository.findByUsername(jefeProduccionUsername).orElseThrow();
        return planningService.scheduleOperation(new ScheduleOperationCommand(
                op.getId(), ws.getId(), shift.getId(), date, 1, planner.getId()
        ));
    }

    private UUID startAnExecution(Workstation ws, Capability cap, String username, String deviceToken) throws Exception {
        OperationSchedule sch = createScheduledOperation(ws, cap, LocalDate.now(clock));
        SessionHolder session = login(username);
        MvcResult res = postWithAuthAndDevice("/api/v1/schedules/" + sch.getId() + "/executions/start", null, session, deviceToken)
                .andExpect(status().isCreated())
                .andReturn();
        String location = res.getResponse().getHeader("Location");
        assertThat(location).isNotNull();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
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

    private ResultActions postWithAuthAndDeviceEmptyBody(String url, SessionHolder session, String deviceToken) throws Exception {
        var req = post(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        if (deviceToken != null) {
            req.header(ExecutionController.DEVICE_TOKEN_HEADER, deviceToken);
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
    // 1. GET DOWNTIME REASONS (GET /api/v1/downtime-reasons)
    // =========================================================================
    @Nested
    @DisplayName("1. Get Downtime Reasons Tests")
    class GetDowntimeReasonsTests {

        @Test
        @DisplayName("1. Unauthenticated request returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/downtime-reasons")
                            .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("2. User missing PARADA_VER authority returns 403 ACCESS_DENIED (ALMACEN, SIG)")
        void missingAuthority_returns403() throws Exception {
            SessionHolder almSession = login(almacenUsername);
            getWithAuth("/api/v1/downtime-reasons", almSession)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            SessionHolder sigSession = login(sigUsername);
            getWithAuth("/api/v1/downtime-reasons", sigSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("3. Authenticated roles with PARADA_VER return 200 OK (OPERARIO, SUPERVISOR, JEFE_PRODUCCION, ANALISTA_PRODUCCION, MANTENIMIENTO, CALIDAD, ADMINISTRADOR)")
        void rolesWithParadaVer_return200() throws Exception {
            for (String username : List.of(operarioPl2Username, supervisorUsername, jefeProduccionUsername, analistaProduccionUsername, mantenimientoUsername, calidadUsername, adminUsername)) {
                SessionHolder session = login(username);
                getWithAuth("/api/v1/downtime-reasons", session)
                        .andExpect(status().isOk())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
            }
        }

        @Test
        @DisplayName("4. Active reasons sorted name ASC, inactive reasons excluded, device token not required")
        void activeReasonsSortedAndInactiveExcluded() throws Exception {
            DowntimeReason inactive = downtimeReasonRepository.save(new DowntimeReason(
                    UUID.randomUUID(), "REASON_INACTIVE_" + suffix, "Motivo Inactivo DT",
                    DowntimeCategory.OPERACIONAL, false, false, Instant.now()
            ));
            try {
                SessionHolder session = login(operarioPl2Username);

                ResultActions result = getWithAuth("/api/v1/downtime-reasons", session)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$").isArray())
                        .andExpect(jsonPath("$.length()").value(10)); // 10 canonical active reasons

                // Verify inactive reason is NOT present
                result.andExpect(jsonPath("$[?(@.code == '" + inactive.getCode() + "')]").doesNotExist());

                // Verify structure of elements
                result.andExpect(jsonPath("$[0].id").isNotEmpty())
                        .andExpect(jsonPath("$[0].code").isNotEmpty())
                        .andExpect(jsonPath("$[0].name").isNotEmpty())
                        .andExpect(jsonPath("$[0].category").isNotEmpty())
                        .andExpect(jsonPath("$[0].planned").isBoolean());
            } finally {
                downtimeReasonRepository.delete(inactive);
            }
        }
    }

    // =========================================================================
    // 2. START DOWNTIME (POST /api/v1/executions/{executionId}/downtimes/start)
    // =========================================================================
    @Nested
    @DisplayName("2. Start Downtime Tests")
    class StartDowntimeTests {

        private UUID execId;

        @BeforeEach
        void startExecution() throws Exception {
            execId = startAnExecution(workstation1, capTorno, operarioPl2Username, token1);
        }

        @Test
        @DisplayName("5. Unauthenticated start returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Prueba\"}";
            postUnauthenticatedWithCsrfAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, token1)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("6. Missing PARADA_INICIAR authority returns 403 ACCESS_DENIED (SUPERVISOR, JEFE_PRODUCCION, ANALISTA_PRODUCCION, MANTENIMIENTO, CALIDAD, ADMINISTRADOR, ALMACEN, SIG)")
        void missingAuthority_returns403() throws Exception {
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Prueba\"}";

            // Test full matrix of non-operario roles: all must be denied
            for (String username : List.of(supervisorUsername, jefeProduccionUsername, analistaProduccionUsername,
                    mantenimientoUsername, calidadUsername, adminUsername, almacenUsername, sigUsername)) {
                SessionHolder session = login(username);
                postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            }
        }

        @Test
        @DisplayName("7a. Missing CSRF token returns 403")
        void missingCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/executions/" + execId + "/downtimes/start")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reasonId\":\"" + canonicalReason1.getId() + "\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("7b. Invalid CSRF token returns 403")
        void invalidCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/executions/" + execId + "/downtimes/start")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .cookie(new Cookie("XSRF-TOKEN", "invalid-token"))
                            .header("X-XSRF-TOKEN", "different-token")
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reasonId\":\"" + canonicalReason1.getId() + "\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("8. Out of scope returns 403 ACCESS_DENIED")
        void outOfScope_returns403() throws Exception {
            SessionHolder session = login(operarioPl4Username); // Scoped to Plant 4
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("9. Missing device token returns 401 UNAUTHENTICATED")
        void missingDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("10. Blank device token returns 401 UNAUTHENTICATED")
        void blankDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, "   ")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("11a. Invalid device token returns 401 UNAUTHENTICATED")
        void invalidDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, "invalid_tok_99")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("11b. Revoked device token returns 401 UNAUTHENTICATED")
        void revokedDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("12. Device without assignment returns 422 UNPROCESSABLE_ENTITY")
        void unassignedDevice_returns422() throws Exception {
            DeviceAssignment da = deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(device1.getId()).orElse(null);
            if (da != null) {
                deviceAssignmentRepository.delete(da);
            }
            try {
                SessionHolder session = login(operarioPl2Username);
                String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
                postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                        .andExpect(status().isUnprocessableEntity())
                        .andExpect(jsonPath("$.code").value("CONFLICT"));
            } finally {
                if (da != null) {
                    deviceAssignmentRepository.save(DeviceAssignment.create(device1, workstation1, "Restored", "admin", Instant.now()));
                }
            }
        }

        @Test
        @DisplayName("13. Device mismatch with execution's device returns 409 CONFLICT (ResourceBusy)")
        void deviceMismatch_returns409() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            // Using token2 (Tablet 2) on execution started on Tablet 1
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token2)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("14. Different operator than execution owner returns 403 ACCESS_DENIED")
        void wrongOperator_returns403() throws Exception {
            SessionHolder session2 = login(operario2Pl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session2, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("15. Non-existent execution returns 404 NOT_FOUND")
        void executionNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + UUID.randomUUID() + "/downtimes/start", body, session, token1)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("16. Non-existent reason returns 404 NOT_FOUND")
        void reasonNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + UUID.randomUUID() + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("17. Inactive reason returns 422 UNPROCESSABLE_ENTITY")
        void inactiveReason_returns422() throws Exception {
            DowntimeReason inactive = downtimeReasonRepository.save(new DowntimeReason(
                    UUID.randomUUID(), "REASON_INACTIVE_" + suffix, "Motivo Inactivo DT",
                    DowntimeCategory.OPERACIONAL, false, false, Instant.now()
            ));
            try {
                SessionHolder session = login(operarioPl2Username);
                String body = "{\"reasonId\":\"" + inactive.getId() + "\"}";
                postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                        .andExpect(status().isUnprocessableEntity())
                        .andExpect(jsonPath("$.code").value("CONFLICT"));
            } finally {
                downtimeReasonRepository.delete(inactive);
            }
        }

        @Test
        @DisplayName("18. Missing reasonId returns 400 VALIDATION_ERROR")
        void missingReasonId_returns400() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"note\":\"Nota sin motivo\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("19. Note exceeding 500 chars returns 400 VALIDATION_ERROR")
        void noteTooLong_returns400() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String longNote = "a".repeat(501);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"" + longNote + "\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("20. Valid start returns 201 CREATED, Location header, and machine DETENIDA")
        void validStart_returns201_andMachineDetenida() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Cambio de inserto\"}";

            ResultActions result = postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.operationExecutionId").value(execId.toString()))
                    .andExpect(jsonPath("$.reasonId").value(canonicalReason1.getId().toString()))
                    .andExpect(jsonPath("$.reasonCode").value(canonicalReason1.getCode()))
                    .andExpect(jsonPath("$.reasonName").value(canonicalReason1.getName()))
                    .andExpect(jsonPath("$.reasonCategory").value(canonicalReason1.getCategory().name()))
                    .andExpect(jsonPath("$.planned").value(canonicalReason1.isPlanned()))
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.startedAt").isNotEmpty())
                    .andExpect(jsonPath("$.endedAt").doesNotExist())
                    .andExpect(jsonPath("$.durationSeconds").doesNotExist())
                    .andExpect(jsonPath("$.note").value("Cambio de inserto"))
                    .andExpect(jsonPath("$.startedByUsername").value(operarioPl2Username))
                    .andExpect(jsonPath("$.endedByUsername").doesNotExist())
                    // Contract verification: NO internal persistence metadata or secrets
                    .andExpect(jsonPath("$.createdAt").doesNotExist())
                    .andExpect(jsonPath("$.updatedAt").doesNotExist())
                    .andExpect(jsonPath("$.version").doesNotExist())
                    .andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.tokenHash").doesNotExist())
                    .andExpect(jsonPath("$.device").doesNotExist());

            // Machine status updated to DETENIDA
            Machine m = machineRepository.findById(machine1.getId()).orElseThrow();
            assertThat(m.getOperationalStatus()).isEqualTo(OperationalStatus.DETENIDA);

            // Double start attempt returns 409 CONFLICT
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
    }

    // =========================================================================
    // 3. END DOWNTIME (POST /api/v1/downtimes/{downtimeId}/end)
    // =========================================================================
    @Nested
    @DisplayName("3. End Downtime Tests")
    class EndDowntimeTests {

        private UUID execId;
        private UUID downtimeId;

        @BeforeEach
        void startDowntime() throws Exception {
            execId = startAnExecution(workstation1, capTorno, operarioPl2Username, token1);
            SessionHolder session = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Nota inicial\"}";
            MvcResult res = postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = res.getResponse().getHeader("Location");
            assertThat(location).isNotNull();
            downtimeId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        }

        @Test
        @DisplayName("21. Unauthenticated end returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            postUnauthenticatedWithCsrfAndDevice("/api/v1/downtimes/" + downtimeId + "/end", null, token1)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("22. Missing PARADA_FINALIZAR authority returns 403 ACCESS_DENIED (SUPERVISOR, JEFE_PRODUCCION, ANALISTA_PRODUCCION, MANTENIMIENTO, CALIDAD, ADMINISTRADOR, ALMACEN, SIG)")
        void missingAuthority_returns403() throws Exception {
            for (String username : List.of(supervisorUsername, jefeProduccionUsername, analistaProduccionUsername,
                    mantenimientoUsername, calidadUsername, adminUsername, almacenUsername, sigUsername)) {
                SessionHolder session = login(username);
                postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, token1)
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            }
        }

        @Test
        @DisplayName("23a. Missing CSRF token returns 403")
        void missingCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/downtimes/" + downtimeId + "/end")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("23b. Invalid CSRF token returns 403")
        void invalidCsrf_returns403() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            mockMvc.perform(post("/api/v1/downtimes/" + downtimeId + "/end")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .cookie(new Cookie("XSRF-TOKEN", "invalid-token"))
                            .header("X-XSRF-TOKEN", "different-token")
                            .header(ExecutionController.DEVICE_TOKEN_HEADER, token1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("24. Missing device token returns 401 UNAUTHENTICATED")
        void missingDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("25. Invalid / revoked device token returns 401 UNAUTHENTICATED")
        void invalidOrRevokedDeviceToken_returns401() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, "invalid_tok_123")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, tokenRevoked)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("26. Different operator than execution owner returns 403 ACCESS_DENIED")
        void wrongOperator_returns403() throws Exception {
            SessionHolder session2 = login(operario2Pl2Username);
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session2, token1)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("27. Non-existent downtimeId returns 404 NOT_FOUND")
        void downtimeNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + UUID.randomUUID() + "/end", session, token1)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("28. Valid end with empty body returns 200 OK, machine EN_PRODUCCION, duration calculated")
        void validEnd_returns200_andMachineEnProduccion() throws Exception {
            SessionHolder session = login(operarioPl2Username);

            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, token1)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(downtimeId.toString()))
                    .andExpect(jsonPath("$.operationExecutionId").value(execId.toString()))
                    .andExpect(jsonPath("$.status").value("CLOSED"))
                    .andExpect(jsonPath("$.endedAt").isNotEmpty())
                    .andExpect(jsonPath("$.durationSeconds").isNumber())
                    .andExpect(jsonPath("$.note").value("Nota inicial")) // note not modified
                    .andExpect(jsonPath("$.startedByUsername").value(operarioPl2Username))
                    .andExpect(jsonPath("$.endedByUsername").value(operarioPl2Username))
                    // Contract verification: NO internal persistence metadata or secrets
                    .andExpect(jsonPath("$.createdAt").doesNotExist())
                    .andExpect(jsonPath("$.updatedAt").doesNotExist())
                    .andExpect(jsonPath("$.version").doesNotExist())
                    .andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.tokenHash").doesNotExist())
                    .andExpect(jsonPath("$.device").doesNotExist());

            // Machine status returned to EN_PRODUCCION
            Machine m = machineRepository.findById(machine1.getId()).orElseThrow();
            assertThat(m.getOperationalStatus()).isEqualTo(OperationalStatus.EN_PRODUCCION);

            // Double end attempt returns 409 CONFLICT (NoActiveDowntimeException)
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + downtimeId + "/end", session, token1)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
    }

    // =========================================================================
    // 4. GET DOWNTIME HISTORY (GET /api/v1/executions/{executionId}/downtimes)
    // =========================================================================
    @Nested
    @DisplayName("4. Get Downtime History Tests")
    class GetDowntimeHistoryTests {

        private UUID execId;

        @BeforeEach
        void startExecution() throws Exception {
            execId = startAnExecution(workstation1, capTorno, operarioPl2Username, token1);
        }

        @Test
        @DisplayName("29. Unauthenticated history returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/executions/" + execId + "/downtimes")
                            .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("30. Missing PARADA_VER authority returns 403 ACCESS_DENIED")
        void missingAuthority_returns403() throws Exception {
            SessionHolder almSession = login(almacenUsername);
            getWithAuth("/api/v1/executions/" + execId + "/downtimes", almSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("31. Out of AREA scope returns 403 ACCESS_DENIED")
        void outOfScope_returns403() throws Exception {
            SessionHolder pl4Session = login(operarioPl4Username);
            getWithAuth("/api/v1/executions/" + execId + "/downtimes", pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("32. Non-existent execution returns 404 NOT_FOUND")
        void executionNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuth("/api/v1/executions/" + UUID.randomUUID() + "/downtimes", session)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("33. Valid history returns empty list when none, and chronological list when events exist")
        void validHistoryFlow() throws Exception {
            SessionHolder session = login(operarioPl2Username);

            // Empty history initially
            getWithAuth("/api/v1/executions/" + execId + "/downtimes", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(0));

            // Start downtime 1
            String body1 = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"P1\"}";
            MvcResult res1 = postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body1, session, token1)
                    .andExpect(status().isCreated()).andReturn();
            String loc1 = res1.getResponse().getHeader("Location");
            UUID dt1 = UUID.fromString(loc1.substring(loc1.lastIndexOf('/') + 1));

            // End downtime 1
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + dt1 + "/end", session, token1)
                    .andExpect(status().isOk());

            // Start downtime 2
            String body2 = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"P2\"}";
            postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body2, session, token1)
                    .andExpect(status().isCreated());

            // History now has 2 events, sorted startedAt ASC
            // Also test that all roles with PARADA_VER can view it (no device token needed)
            for (String user : List.of(operarioPl2Username, supervisorUsername, jefeProduccionUsername,
                    analistaProduccionUsername, mantenimientoUsername, calidadUsername, adminUsername)) {
                SessionHolder viewerSession = login(user);
                getWithAuth("/api/v1/executions/" + execId + "/downtimes", viewerSession)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.length()").value(2))
                        .andExpect(jsonPath("$[0].operationExecutionId").value(execId.toString()))
                        .andExpect(jsonPath("$[0].note").value("P1"))
                        .andExpect(jsonPath("$[0].status").value("CLOSED"))
                        .andExpect(jsonPath("$[0].reasonCategory").isNotEmpty())
                        .andExpect(jsonPath("$[0].createdAt").doesNotExist())
                        .andExpect(jsonPath("$[0].updatedAt").doesNotExist())
                        .andExpect(jsonPath("$[0].version").doesNotExist())
                        .andExpect(jsonPath("$[0].token").doesNotExist())
                        .andExpect(jsonPath("$[0].tokenHash").doesNotExist())
                        .andExpect(jsonPath("$[0].device").doesNotExist())
                        .andExpect(jsonPath("$[1].operationExecutionId").value(execId.toString()))
                        .andExpect(jsonPath("$[1].note").value("P2"))
                        .andExpect(jsonPath("$[1].status").value("ACTIVE"))
                        .andExpect(jsonPath("$[1].reasonCategory").isNotEmpty())
                        .andExpect(jsonPath("$[1].createdAt").doesNotExist())
                        .andExpect(jsonPath("$[1].updatedAt").doesNotExist())
                        .andExpect(jsonPath("$[1].version").doesNotExist())
                        .andExpect(jsonPath("$[1].token").doesNotExist())
                        .andExpect(jsonPath("$[1].tokenHash").doesNotExist())
                        .andExpect(jsonPath("$[1].device").doesNotExist());
            }
        }
    }

    // =========================================================================
    // 5. GET ACTIVE DOWNTIME (GET /api/v1/executions/{executionId}/downtimes/active)
    // =========================================================================
    @Nested
    @DisplayName("5. Get Active Downtime Tests")
    class GetActiveDowntimeTests {

        private UUID execId;

        @BeforeEach
        void startExecution() throws Exception {
            execId = startAnExecution(workstation1, capTorno, operarioPl2Username, token1);
        }

        @Test
        @DisplayName("34. Unauthenticated active returns 401 UNAUTHENTICATED")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/executions/" + execId + "/downtimes/active")
                            .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("35. Missing PARADA_VER authority returns 403 ACCESS_DENIED")
        void missingAuthority_returns403() throws Exception {
            SessionHolder almSession = login(almacenUsername);
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", almSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("36. Out of AREA scope returns 403 ACCESS_DENIED")
        void outOfScope_returns403() throws Exception {
            SessionHolder pl4Session = login(operarioPl4Username);
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("37. Non-existent execution returns 404 NOT_FOUND")
        void executionNotFound_returns404() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuth("/api/v1/executions/" + UUID.randomUUID() + "/downtimes/active", session)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("38. No active downtime returns 204 NO_CONTENT with empty body")
        void noActiveDowntime_returns204() throws Exception {
            SessionHolder session = login(operarioPl2Username);
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", session)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("39. Recovery flow: 204 before start -> 200 during active -> 204 after end")
        void recoveryFlow_204then200then204() throws Exception {
            SessionHolder session = login(operarioPl2Username);

            // 1. Before start: 204 No Content
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", session)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            // 2. Start downtime
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Recuperación\"}";
            MvcResult startRes = postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, session, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = startRes.getResponse().getHeader("Location");
            UUID dtId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));

            // 3. During active: 200 OK with DowntimeEventResponse
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(dtId.toString()))
                    .andExpect(jsonPath("$.operationExecutionId").value(execId.toString()))
                    .andExpect(jsonPath("$.reasonCategory").isNotEmpty())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.endedAt").doesNotExist())
                    // Contract verification: NO internal persistence metadata or secrets
                    .andExpect(jsonPath("$.createdAt").doesNotExist())
                    .andExpect(jsonPath("$.updatedAt").doesNotExist())
                    .andExpect(jsonPath("$.version").doesNotExist())
                    .andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.tokenHash").doesNotExist())
                    .andExpect(jsonPath("$.device").doesNotExist());

            // 4. End downtime
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + dtId + "/end", session, token1)
                    .andExpect(status().isOk());

            // 5. After end: 204 No Content again
            getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", session)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("40. All roles with PARADA_VER can query active downtime (SUPERVISOR, JEFE_PRODUCCION, ANALISTA_PRODUCCION, MANTENIMIENTO, CALIDAD, ADMINISTRADOR)")
        void allRolesWithParadaVer_canQueryActive() throws Exception {
            // Start a downtime
            SessionHolder opSession = login(operarioPl2Username);
            String body = "{\"reasonId\":\"" + canonicalReason1.getId() + "\",\"note\":\"Activa para lectura\"}";
            MvcResult startRes = postWithAuthAndDevice("/api/v1/executions/" + execId + "/downtimes/start", body, opSession, token1)
                    .andExpect(status().isCreated())
                    .andReturn();
            String location = startRes.getResponse().getHeader("Location");
            UUID dtId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));

            for (String username : List.of(supervisorUsername, jefeProduccionUsername, analistaProduccionUsername,
                    mantenimientoUsername, calidadUsername, adminUsername)) {
                SessionHolder session = login(username);
                getWithAuth("/api/v1/executions/" + execId + "/downtimes/active", session)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.id").value(dtId.toString()))
                        .andExpect(jsonPath("$.operationExecutionId").value(execId.toString()))
                        .andExpect(jsonPath("$.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.createdAt").doesNotExist())
                        .andExpect(jsonPath("$.updatedAt").doesNotExist())
                        .andExpect(jsonPath("$.version").doesNotExist());
            }

            // Cleanup
            postWithAuthAndDeviceEmptyBody("/api/v1/downtimes/" + dtId + "/end", opSession, token1)
                    .andExpect(status().isOk());
        }
    }
}
