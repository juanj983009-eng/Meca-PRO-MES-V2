package com.mecapro.mes.maintenance.api;

import com.jayway.jsonpath.JsonPath;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.UserScopeRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 10 — Maintenance Controller E2E & ProblemDetail Validation IT")
class MaintenanceControllerIT extends PostgresContainerBase {

    private static final String TEST_PASSWORD = "Password123!";

    @Autowired private WebApplicationContext context;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserScopeRepository userScopeRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;
    private UUID machineId;
    private UUID workerId;
    private User leadUser;

    private record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        Company company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company API " + suffix, "TAX-" + suffix, true, now, now
        ));
        Plant plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta API", "Desc", "Loc", PlantStatus.ACTIVA, now, now
        ));
        Area area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "AR-" + suffix, "Area API", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        UUID wsId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Puesto API', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, area.getId(), "WS-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        machineId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, 'CNC API', 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machineId, company.getId(), "MC-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        Worker worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "WOR-" + suffix, "Marcos", "Lead", "DNI-" + suffix, true, now, now
        ));
        workerId = worker.getId();

        Role role = new Role(UUID.randomUUID(), "MNT_FULL_" + suffix, "Full MNT", null, now);
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_VER"));
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_REPORTAR"));
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_ASIGNAR"));
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_INTERVENIR"));
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_CERRAR"));
        role.addPermission(getOrCreatePermission("MANTENIMIENTO_LIBERAR"));
        role = roleRepository.save(role);

        leadUser = new User(
                UUID.randomUUID(), company, worker, "api.lead." + suffix,
                passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now
        );
        leadUser.addRole(role);
        leadUser = userRepository.save(leadUser);
        userScopeRepository.save(UserScope.ofCompany(leadUser, company, now));

        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machineId, wsId, Timestamp.from(now.minusSeconds(3600)), leadUser.getId(), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Full REST lifecycle: report -> acknowledge -> assign -> start -> finish -> release -> close -> history")
    void fullRestLifecycleAndValidations() throws Exception {
        SessionHolder session = login(leadUser.getUsername());

        // 1. Bean validation failure -> 400 ProblemDetail
        postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machineId + "\",\"symptomDescription\":\"  \",\"category\":\"MECANICA\",\"severity\":\"HIGH\"}",
                session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("symptomDescription"));

        // 2. Report failure -> 201 Created
        String reportResp = postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machineId + "\",\"symptomDescription\":\"Vibración en husillo principal\",\"category\":\"MECANICA\",\"severity\":\"HIGH\",\"requiresMachineBlocking\":true}",
                session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REPORTED"))
                .andReturn().getResponse().getContentAsString();
        String reportId = JsonPath.read(reportResp, "$.id");

        // 3. Duplicate active blocking report -> 409 Conflict ProblemDetail
        postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machineId + "\",\"symptomDescription\":\"Segundo bloqueo\",\"category\":\"ELECTRICA\",\"severity\":\"LOW\",\"requiresMachineBlocking\":true}",
                session)
                .andExpect(status().isConflict());

        // 4. Acknowledge -> 200
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/acknowledge", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        // 5. Assign -> 200
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/assign",
                "{\"technicianWorkerId\":\"" + workerId + "\"}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        // 6. Start intervention -> 201
        String intResp = postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/interventions",
                "{\"technicianWorkerId\":\"" + workerId + "\",\"observations\":\"Desmontaje\"}", session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("IN_PROGRESS"))
                .andReturn().getResponse().getContentAsString();
        String interventionId = JsonPath.read(intResp, "$.id");

        // 7. Cancel once IN_PROGRESS -> 409 Conflict
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/cancel",
                "{\"cancellationReason\":\"Intento inválido\"}", session)
                .andExpect(status().isConflict());

        // 8. Finish intervention -> 200
        postWithAuth("/api/v1/maintenance/interventions/" + interventionId + "/finish",
                "{\"result\":\"SUCCESSFUL\",\"diagnosis\":\"Rodamiento desgastado\",\"actionsPerformed\":\"Reemplazo de rodamiento y alineación\"}",
                session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("SUCCESSFUL"));

        // 9. Release validation failure (< 10 chars) -> 400 ProblemDetail
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/release",
                "{\"verificationNotes\":\"Corto\"}", session)
                .andExpect(status().isBadRequest());

        // 10. Release machine -> 201
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/release",
                "{\"verificationNotes\":\"Pruebas en vacío y verificación de vibración dentro de tolerancia\"}", session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.failureReportId").value(reportId));

        // 11. Close -> 200
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportId + "/close", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // 12. Detail & Machine history -> 200
        getWithAuth("/api/v1/maintenance/failure-reports/" + reportId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.report.status").value("CLOSED"))
                .andExpect(jsonPath("$.interventions.length()").value(1))
                .andExpect(jsonPath("$.release.failureReportId").value(reportId));

        getWithAuth("/api/v1/maintenance/machines/" + machineId + "/history", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports.length()").value(1));

        // 13. Non-existent report -> 404 ProblemDetail
        getWithAuth("/api/v1/maintenance/failure-reports/" + UUID.randomUUID(), session)
                .andExpect(status().isNotFound());
    }

    private Permission getOrCreatePermission(String code) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(
                        new Permission(UUID.randomUUID(), code, code, null, "MANTENIMIENTO", Instant.now())
                ));
    }

    private SessionHolder login(String username) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isOk())
                .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        return new SessionHolder((MockHttpSession) loginResult.getRequest().getSession(), sessionCookie, xsrfCookie);
    }

    private ResultActions getWithAuth(String url, SessionHolder session) throws Exception {
        return mockMvc.perform(get(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    private ResultActions postWithAuth(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(post(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }
}
