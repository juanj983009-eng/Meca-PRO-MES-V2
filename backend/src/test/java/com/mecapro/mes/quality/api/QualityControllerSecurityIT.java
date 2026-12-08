package com.mecapro.mes.quality.api;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.UserScopeRepository;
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
import org.junit.jupiter.api.Nested;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 7 — Quality Controller Security & Authorization IT")
class QualityControllerSecurityIT extends PostgresContainerBase {

    protected static final String TEST_PASSWORD = "Password123!";

    @Autowired protected WebApplicationContext context;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected CompanyRepository companyRepository;
    @Autowired protected PlantRepository plantRepository;
    @Autowired protected AreaRepository areaRepository;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected UserScopeRepository userScopeRepository;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Plant plant2;
    protected Plant plant4;
    protected Area area2;

    protected User userCalidadCompany;
    protected User userCalidadPlant2;
    protected User userCalidadPlant4;
    protected User userCalidadArea2;
    protected User userSupervisorPlant2;
    protected User userAdminCompany;
    protected User userOperarioArea2;

    protected UUID hpPlant2Id;
    protected UUID inspectionPlant2Id;
    protected UUID ncPlant2Id;

    protected UUID hpPlant4Id;
    protected UUID inspectionPlant4Id;
    protected UUID ncPlant4Id;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL2-" + suffix, "Planta 2", "Desc", "Loc 2",
                PlantStatus.ACTIVA, now, now
        ));

        plant4 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL4-" + suffix, "Planta 4", "Desc", "Loc 4",
                PlantStatus.ACTIVA, now, now
        ));

        area2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "ARE2-" + suffix, "Area 2",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        Permission pCalidadVer = getOrCreatePermission("CALIDAD_VER", "Ver calidad", "QUALITY");
        Permission pCalidadInsp = getOrCreatePermission("CALIDAD_INSPECCIONAR", "Inspeccionar calidad", "QUALITY");
        Permission pCalidadLib = getOrCreatePermission("CALIDAD_LIBERAR", "Liberar calidad", "QUALITY");
        Permission pNcCrear = getOrCreatePermission("NC_CREAR", "Crear NC", "QUALITY");
        Permission pNcDisponer = getOrCreatePermission("NC_DISPONER", "Disponer NC", "QUALITY");

        Role roleCalidad = new Role(UUID.randomUUID(), "ROLE_CALIDAD_" + suffix, "Calidad", null, now);
        roleCalidad.addPermission(pCalidadVer);
        roleCalidad.addPermission(pCalidadInsp);
        roleCalidad.addPermission(pCalidadLib);
        roleCalidad.addPermission(pNcCrear);
        roleCalidad.addPermission(pNcDisponer);
        roleCalidad = roleRepository.save(roleCalidad);

        Role roleSupervisor = new Role(UUID.randomUUID(), "ROLE_SUP_" + suffix, "Supervisor", null, now);
        roleSupervisor.addPermission(pCalidadVer);
        roleSupervisor = roleRepository.save(roleSupervisor);

        Role roleAdmin = new Role(UUID.randomUUID(), "ROLE_ADMIN_" + suffix, "Admin", null, now);
        roleAdmin.addPermission(pCalidadVer);
        roleAdmin = roleRepository.save(roleAdmin);

        Role roleOperario = new Role(UUID.randomUUID(), "ROLE_OP_" + suffix, "Operario", null, now);
        roleOperario = roleRepository.save(roleOperario);

        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        userCalidadCompany = createUser("calidad.cmp." + suffix, roleCalidad, encodedPwd, now);
        userScopeRepository.save(UserScope.ofCompany(userCalidadCompany, company, now));

        userCalidadPlant2 = createUser("calidad.pl2." + suffix, roleCalidad, encodedPwd, now);
        userScopeRepository.save(UserScope.ofPlant(userCalidadPlant2, plant2, now));

        userCalidadPlant4 = createUser("calidad.pl4." + suffix, roleCalidad, encodedPwd, now);
        userScopeRepository.save(UserScope.ofPlant(userCalidadPlant4, plant4, now));

        userCalidadArea2 = createUser("calidad.are2." + suffix, roleCalidad, encodedPwd, now);
        userScopeRepository.save(UserScope.ofArea(userCalidadArea2, area2, now));

        userSupervisorPlant2 = createUser("sup.pl2." + suffix, roleSupervisor, encodedPwd, now);
        userScopeRepository.save(UserScope.ofPlant(userSupervisorPlant2, plant2, now));

        userAdminCompany = createUser("admin.cmp." + suffix, roleAdmin, encodedPwd, now);
        userScopeRepository.save(UserScope.ofCompany(userAdminCompany, company, now));

        userOperarioArea2 = createUser("op.are2." + suffix, roleOperario, encodedPwd, now);
        userScopeRepository.save(UserScope.ofArea(userOperarioArea2, area2, now));

        // Create Plant 2 pipeline
        hpPlant2Id = createHpPipeline(plant2, userCalidadPlant2, now);
        inspectionPlant2Id = createInspectionPipeline(hpPlant2Id, userCalidadPlant2, now);
        ncPlant2Id = createNcPipeline(inspectionPlant2Id, hpPlant2Id, userCalidadPlant2, now);

        // Create Plant 4 pipeline
        hpPlant4Id = createHpPipeline(plant4, userCalidadPlant4, now);
        inspectionPlant4Id = createInspectionPipeline(hpPlant4Id, userCalidadPlant4, now);
        ncPlant4Id = createNcPipeline(inspectionPlant4Id, hpPlant4Id, userCalidadPlant4, now);
    }

    private User createUser(String username, Role role, String pwd, Instant now) {
        User user = new User(UUID.randomUUID(), company, null, username, pwd, UserStatus.ACTIVE, now, now);
        user.addRole(role);
        return userRepository.save(user);
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
    }

    private UUID createHpPipeline(Plant plant, User actor, Instant now) {
        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item Quality Sec', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, company.getId(), "ITM-QS-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, area2.getId(), "WS-" + wsId.toString().substring(0, 8), "WS", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, company.getId(), "SH-" + shiftId.toString().substring(0, 8), "Turno", Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc', 10, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, company.getId(), plant.getId(), "WO-" + woId.toString().substring(0, 8), itemId, Timestamp.from(now), actor.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, 1, 10, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, woId, "HP-" + hpId.toString().substring(0, 8), actor.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) VALUES (?, ?, 10, 'OP-10', 'TORNEADO', 'Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, actor.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, actor.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        UUID devId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'TABLET', 'ACTIVE', ?, ?)",
                devId, company.getId(), "DEV-" + devId.toString().substring(0, 8), "Dev", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First', 'Last', true, ?, ?)",
                workerId, company.getId(), "W-" + workerId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, 10.000, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, actor.getId(), shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        return hpId;
    }

    private UUID createInspectionPipeline(UUID hpId, User actor, Instant now) {
        UUID inspId = UUID.randomUUID();
        UUID execId = jdbcTemplate.queryForObject("SELECT id FROM app.operation_executions WHERE operation_id IN (SELECT id FROM app.operations WHERE hp_id = ?) LIMIT 1", UUID.class, hpId);

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, inspected_qty, conforming_qty, nonconforming_qty, result, inspector_user_id, started_at, completed_at, created_at, updated_at, version) VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 10.000, 8.000, 2.000, 'NON_CONFORMING', ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, actor.getId(), Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        return inspId;
    }

    private UUID createNcPipeline(UUID inspectionId, UUID hpId, User actor, Instant now) {
        UUID ncId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) VALUES (?, ?, ?, 2.000, 'DIMENSION_FUERA_TOLERANCIA', 'NC test', 'PENDING', ?, ?, ?, 0)",
                ncId, inspectionId, hpId, actor.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        return ncId;
    }

    public SessionHolder login(String username) throws Exception {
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
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie, xsrfCookie);
    }

    public ResultActions getWithAuth(String url, SessionHolder session) throws Exception {
        return mockMvc.perform(get(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions postWithAuth(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(post(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions postUnauthenticatedWithCsrf(String url, String json) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        return mockMvc.perform(post(url)
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Nested
    @DisplayName("1. Unauthenticated Access (401 UNAUTHORIZED)")
    class UnauthenticatedTests {

        @Test
        @DisplayName("All Quality GET endpoints reject unauthenticated access with 401")
        void unauthenticatedGetEndpoints() throws Exception {
            mockMvc.perform(get("/api/v1/quality/queue"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/inspections/" + inspectionPlant2Id))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/hps/" + hpPlant2Id + "/summary"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/hps/" + hpPlant2Id + "/active-inspection"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/hps/" + hpPlant2Id + "/inspections"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/inspections/" + inspectionPlant2Id + "/non-conformities"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            mockMvc.perform(get("/api/v1/quality/non-conformities/" + ncPlant2Id))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("All Quality POST endpoints reject unauthenticated access with 401")
        void unauthenticatedPostEndpoints() throws Exception {
            postUnauthenticatedWithCsrf("/api/v1/quality/inspections", "{}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postUnauthenticatedWithCsrf("/api/v1/quality/inspections/" + inspectionPlant2Id + "/complete", "{}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postUnauthenticatedWithCsrf("/api/v1/quality/inspections/" + inspectionPlant2Id + "/release", "{}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postUnauthenticatedWithCsrf("/api/v1/quality/inspections/" + inspectionPlant2Id + "/non-conformities", "{}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

            postUnauthenticatedWithCsrf("/api/v1/quality/non-conformities/" + ncPlant2Id + "/disposition", "{}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Nested
    @DisplayName("2. Role & Permission Enforcement (403 ACCESS_DENIED)")
    class RolePermissionTests {

        @Test
        @DisplayName("Operario has no quality permissions -> 403 on READ and WRITE")
        void operarioForbiddenOnAll() throws Exception {
            SessionHolder opSession = login(userOperarioArea2.getUsername());

            getWithAuth("/api/v1/quality/queue", opSession)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            postWithAuth("/api/v1/quality/inspections", "{\"hpId\":\"" + hpPlant2Id + "\"}", opSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor has CALIDAD_VER -> can READ, but 403 on mutations")
        void supervisorCanReadButCannotMutate() throws Exception {
            SessionHolder supSession = login(userSupervisorPlant2.getUsername());

            // Can read queue
            getWithAuth("/api/v1/quality/queue?plantId=" + plant2.getId(), supSession)
                    .andExpect(status().isOk());

            // Can read summary
            getWithAuth("/api/v1/quality/hps/" + hpPlant2Id + "/summary", supSession)
                    .andExpect(status().isOk());

            // Cannot start inspection
            postWithAuth("/api/v1/quality/inspections", "{\"hpId\":\"" + hpPlant2Id + "\"}", supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot complete inspection
            postWithAuth("/api/v1/quality/inspections/" + inspectionPlant2Id + "/complete", "{\"inspectedQty\":10,\"conformingQty\":8,\"nonconformingQty\":2}", supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot release inspection
            postWithAuth("/api/v1/quality/inspections/" + inspectionPlant2Id + "/release", "{}", supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot create NC
            postWithAuth("/api/v1/quality/inspections/" + inspectionPlant2Id + "/non-conformities", "{\"affectedQty\":1,\"defectCode\":\"DIMENSION_FUERA_TOLERANCIA\",\"description\":\"desc\"}", supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot dispose NC
            postWithAuth("/api/v1/quality/non-conformities/" + ncPlant2Id + "/disposition", "{\"disposition\":\"SCRAP\",\"scrapReasonCode\":\"DEF\"}", supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Admin has CALIDAD_VER only -> no implicit mutation bypass (403 ACCESS_DENIED)")
        void adminCannotMutateQualityWithoutPermission() throws Exception {
            SessionHolder adminSession = login(userAdminCompany.getUsername());

            // Can read queue
            getWithAuth("/api/v1/quality/queue?plantId=" + plant2.getId(), adminSession)
                    .andExpect(status().isOk());

            // Cannot mutate
            postWithAuth("/api/v1/quality/inspections", "{\"hpId\":\"" + hpPlant2Id + "\"}", adminSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("3. Cross-Plant IDOR & Scope Enforcement (403 ACCESS_DENIED)")
    class ScopeEnforcementTests {

        @Test
        @DisplayName("Inspector Plant 4 cannot access Plant 2 Quality resources (403 ACCESS_DENIED)")
        void plant4InspectorCannotAccessPlant2() throws Exception {
            SessionHolder pl4Session = login(userCalidadPlant4.getUsername());

            // Cannot query plant 2 queue
            getWithAuth("/api/v1/quality/queue?plantId=" + plant2.getId(), pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot read HP summary of Plant 2
            getWithAuth("/api/v1/quality/hps/" + hpPlant2Id + "/summary", pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot read inspection of Plant 2
            getWithAuth("/api/v1/quality/inspections/" + inspectionPlant2Id, pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot read non-conformity of Plant 2
            getWithAuth("/api/v1/quality/non-conformities/" + ncPlant2Id, pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cannot start inspection on Plant 2 HP
            postWithAuth("/api/v1/quality/inspections", "{\"hpId\":\"" + hpPlant2Id + "\"}", pl4Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("User with only AREA scope is strictly restricted from plant-level Quality (403 ACCESS_DENIED)")
        void areaOnlyScopeRestrictedFromQuality() throws Exception {
            SessionHolder areaSession = login(userCalidadArea2.getUsername());

            getWithAuth("/api/v1/quality/queue", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            getWithAuth("/api/v1/quality/hps/" + hpPlant2Id + "/summary", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Inspector with Plant 2 scope can access Plant 2 resources (200 OK)")
        void plant2InspectorCanAccessPlant2() throws Exception {
            SessionHolder pl2Session = login(userCalidadPlant2.getUsername());

            getWithAuth("/api/v1/quality/queue?plantId=" + plant2.getId(), pl2Session)
                    .andExpect(status().isOk());

            getWithAuth("/api/v1/quality/hps/" + hpPlant2Id + "/summary", pl2Session)
                    .andExpect(status().isOk());

            getWithAuth("/api/v1/quality/inspections/" + inspectionPlant2Id, pl2Session)
                    .andExpect(status().isOk());

            getWithAuth("/api/v1/quality/non-conformities/" + ncPlant2Id, pl2Session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Inspector with Company scope can access Plant 2 and Plant 4 resources (200 OK)")
        void companyInspectorCanAccessAllPlants() throws Exception {
            SessionHolder cmpSession = login(userCalidadCompany.getUsername());

            getWithAuth("/api/v1/quality/hps/" + hpPlant2Id + "/summary", cmpSession)
                    .andExpect(status().isOk());

            getWithAuth("/api/v1/quality/hps/" + hpPlant4Id + "/summary", cmpSession)
                    .andExpect(status().isOk());
        }
    }
}
