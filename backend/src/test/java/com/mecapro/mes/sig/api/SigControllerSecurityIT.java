package com.mecapro.mes.sig.api;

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
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 9 — SIG Controller Security, RBAC, Scopes & IDOR IT")
class SigControllerSecurityIT extends PostgresContainerBase {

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
    @Autowired protected WorkerRepository workerRepository;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Plant plant1;
    protected Plant plant2;
    protected Area area1;
    protected Area area2;
    protected Worker worker;

    protected User userSigCompany;
    protected User userSigPlant1;
    protected User userSigArea1;
    protected User userAdmin;
    protected User userSupervisor;
    protected User userOperario;
    protected User userCalidad;
    protected User userMantenimiento;
    protected User userAlmacen;
    protected User userJefeProd;
    protected User userAnalista;

    protected UUID plant2EventId;
    protected UUID plant2RiskAssessmentId;
    protected UUID plant2WasteRecordId;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company Sec " + suffix, "TAX-" + suffix, true, now, now
        ));

        plant1 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL1-" + suffix, "Planta 1", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL2-" + suffix, "Planta 2", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        area1 = areaRepository.save(new Area(
                UUID.randomUUID(), plant1, "AR1-" + suffix, "Area 1 Planta 1",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        area2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "AR2-" + suffix, "Area 2 Planta 2",
                AreaType.ACABADOS, AreaStatus.ACTIVA, now, now
        ));

        worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "WOR-" + suffix, "Worker", "Test", "DNI-" + suffix, true, now, now
        ));

        // Canonical SIG Permissions
        Permission pVer = getOrCreatePermission("SIG_VER", "Ver SIG", "SIG");
        Permission pEvtReg = getOrCreatePermission("SIG_EVENTO_REGISTRAR", "Registrar Evento", "SIG");
        Permission pEvtGes = getOrCreatePermission("SIG_EVENTO_GESTIONAR", "Gestionar Evento", "SIG");
        Permission pCerrar = getOrCreatePermission("SIG_CERRAR", "Cerrar SIG", "SIG");
        Permission pIperc = getOrCreatePermission("SIG_IPERC_GESTIONAR", "Gestionar IPERC", "SIG");
        Permission pEpp = getOrCreatePermission("SIG_EPP_GESTIONAR", "Gestionar EPP", "SIG");
        Permission pRes = getOrCreatePermission("SIG_RESIDUO_GESTIONAR", "Gestionar Residuos", "SIG");

        // Canonical Roles (Authoritative Frozen Matrix: ADR-012 §2.F.4 & Plan §4.2)
        Role roleSig = createRole("SIG_" + suffix, pVer, pEvtReg, pEvtGes, pCerrar, pIperc, pEpp, pRes);
        Role roleAdmin = createRole("ADMIN_" + suffix, pVer, pEvtReg); // Admin: SIG_VER, SIG_EVENTO_REGISTRAR (no management bypass)
        Role roleSupervisor = createRole("SUPER_" + suffix, pVer, pEvtReg, pEvtGes, pEpp, pRes); // Supervisor: SIG_VER, SIG_EVENTO_REGISTRAR, SIG_EVENTO_GESTIONAR, SIG_EPP_GESTIONAR, SIG_RESIDUO_GESTIONAR
        Role roleOperario = createRole("OPER_" + suffix, pVer, pEvtReg); // Operario: SIG_VER, SIG_EVENTO_REGISTRAR
        Role roleCalidad = createRole("CAL_" + suffix, pVer, pEvtReg); // Calidad: SIG_VER, SIG_EVENTO_REGISTRAR
        Role roleMantenimiento = createRole("MANT_" + suffix, pVer, pEvtReg); // Mantenimiento: SIG_VER, SIG_EVENTO_REGISTRAR
        Role roleAlmacen = createRole("ALM_" + suffix, pVer); // Almacen: SIG_VER ONLY
        Role roleJefeProd = createRole("JEFE_" + suffix, pVer, pEvtReg, pEvtGes); // JefeProd: SIG_VER, SIG_EVENTO_REGISTRAR, SIG_EVENTO_GESTIONAR
        Role roleAnalista = createRole("ANAL_" + suffix, pVer); // Analista: SIG_VER ONLY

        // Users
        userSigCompany = createUser("sig.comp." + suffix, roleSig);
        userScopeRepository.save(UserScope.ofCompany(userSigCompany, company, now));

        userSigPlant1 = createUser("sig.pl1." + suffix, roleSig);
        userScopeRepository.save(UserScope.ofPlant(userSigPlant1, plant1, now));

        userSigArea1 = createUser("sig.ar1." + suffix, roleSig);
        userScopeRepository.save(UserScope.ofArea(userSigArea1, area1, now));

        userAdmin = createUser("admin." + suffix, roleAdmin);
        userScopeRepository.save(UserScope.ofCompany(userAdmin, company, now));

        userSupervisor = createUser("sup." + suffix, roleSupervisor);
        userScopeRepository.save(UserScope.ofPlant(userSupervisor, plant1, now));

        userOperario = createUser("oper." + suffix, roleOperario);
        userScopeRepository.save(UserScope.ofArea(userOperario, area1, now));

        userCalidad = createUser("cal." + suffix, roleCalidad);
        userScopeRepository.save(UserScope.ofPlant(userCalidad, plant1, now));

        userMantenimiento = createUser("mant." + suffix, roleMantenimiento);
        userScopeRepository.save(UserScope.ofPlant(userMantenimiento, plant1, now));

        userAlmacen = createUser("alm." + suffix, roleAlmacen);
        userScopeRepository.save(UserScope.ofPlant(userAlmacen, plant1, now));

        userJefeProd = createUser("jefe." + suffix, roleJefeProd);
        userScopeRepository.save(UserScope.ofPlant(userJefeProd, plant1, now));

        userAnalista = createUser("anal." + suffix, roleAnalista);
        userScopeRepository.save(UserScope.ofPlant(userAnalista, plant1, now));

        // Create Plant 2 entities for IDOR checks
        plant2EventId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.sig_events (id, company_id, plant_id, area_id, workstation_id, machine_id, affected_worker_id, reported_by_user_id, type, severity, occurred_at, reported_at, title, description, immediate_action, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, NULL, NULL, ?, 'INCIDENT', 'MEDIUM', ?, ?, 'Evento Plant 2', 'Desc Plant 2', NULL, 'REPORTED', ?, ?, 0)",
                plant2EventId, company.getId(), plant2.getId(), area2.getId(), userSigCompany.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        plant2RiskAssessmentId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, approved_by_user_id, effective_from, activated_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'IPERC Plant 2', 1, 'ACTIVE', ?, ?, CURRENT_DATE, ?, ?, ?, 0)",
                plant2RiskAssessmentId, company.getId(), plant2.getId(), area2.getId(), "IPERC-PL2-" + suffix, userSigCompany.getId(), userSigCompany.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        UUID wasteTypeId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.sig_waste_types (id, company_id, code, name, hazardous, unit_of_measure, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Residuo Sec', false, 'KG', true, ?, ?, 0)",
                wasteTypeId, company.getId(), "WT-SEC-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        plant2WasteRecordId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.sig_waste_records (id, company_id, plant_id, area_id, waste_type_id, recorded_by_user_id, recorded_at, quantity, notes, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 10.0, 'Notas', 'GENERATED', ?, ?, 0)",
                plant2WasteRecordId, company.getId(), plant2.getId(), area2.getId(), wasteTypeId, userSigCompany.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
    }

    private Role createRole(String code, Permission... permissions) {
        Role role = new Role(UUID.randomUUID(), "ROLE_" + code, code, null, Instant.now());
        for (Permission p : permissions) {
            role.addPermission(p);
        }
        return roleRepository.save(role);
    }

    private User createUser(String username, Role role) {
        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);
        User user = new User(UUID.randomUUID(), company, null, username, encodedPwd, UserStatus.ACTIVE, Instant.now(), Instant.now());
        user.addRole(role);
        return userRepository.save(user);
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

    // ==========================================
    // 1. Unauthenticated & CSRF Tests
    // ==========================================

    @Test
    @DisplayName("401 Unauthorized: Anonymous requests are rejected")
    void unauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/sig/events"))
                .andExpect(status().isUnauthorized());

        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        mockMvc.perform(post("/api/v1/sig/events")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("403 Forbidden: Missing or invalid CSRF token is rejected on POST")
    void csrfMissingOrInvalidReturns403() throws Exception {
        SessionHolder session = login(userSigCompany.getUsername());

        // Missing header
        mockMvc.perform(post("/api/v1/sig/events")
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Invalid header value
        mockMvc.perform(post("/api/v1/sig/events")
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .cookie(session.xsrfCookie())
                        .header("X-XSRF-TOKEN", "invalid-token-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // 2. Role Matrix RBAC Enforcement
    // ==========================================

    @Test
    @DisplayName("RBAC: Administrador has SIG_VER and SIG_EVENTO_REGISTRAR but is DENIED operational management and closure")
    void adminRoleBoundaries() throws Exception {
        SessionHolder session = login(userAdmin.getUsername());

        // Can read
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), session)
                .andExpect(status().isOk());

        // CAN create event (has SIG_EVENTO_REGISTRAR)
        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Prueba admin",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());

        MvcResult result = postWithAuth("/api/v1/sig/events", eventJson, session)
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        String eventId = location.substring(location.lastIndexOf('/') + 1);

        // Cannot investigate (requires SIG_EVENTO_GESTIONAR - no admin bypass)
        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation", "{}", session)
                .andExpect(status().isForbidden());

        // Cannot dismiss event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", "{\"reason\":\"Descarte no autorizado\"}", session)
                .andExpect(status().isForbidden());

        // Cannot close event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isForbidden());

        // Cannot manage IPERC (requires SIG_IPERC_GESTIONAR)
        String ipercJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "code": "IPERC-ADM-01",
                    "name": "IPERC Admin"
                }
                """, company.getId(), plant1.getId(), area1.getId());
        postWithAuth("/api/v1/sig/risk-assessments", ipercJson, session)
                .andExpect(status().isForbidden());

        // Cannot deliver PPE (requires SIG_EPP_GESTIONAR)
        String deliverPpeJson = String.format("""
                {
                    "companyId": "%s",
                    "workerId": "%s",
                    "ppeDefinitionId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 1.0,
                    "expiresAt": "%s"
                }
                """, company.getId(), userAdmin.getId(), UUID.randomUUID(), UUID.randomUUID(), LocalDate.now().plusDays(30));
        postWithAuth("/api/v1/sig/ppe-assignments/deliver", deliverPpeJson, session)
                .andExpect(status().isForbidden());

        // Cannot record waste (requires SIG_RESIDUO_GESTIONAR)
        String wasteJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "wasteTypeId": "%s",
                    "quantity": 5.0
                }
                """, company.getId(), plant1.getId(), area1.getId(), UUID.randomUUID());
        postWithAuth("/api/v1/sig/waste-records", wasteJson, session)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RBAC: Supervisor can report events, investigate, manage actions, PPE, and waste, but CANNOT close events or activate IPERC")
    void supervisorRoleBoundaries() throws Exception {
        SessionHolder session = login(userSupervisor.getUsername());

        // Can read events
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), session)
                .andExpect(status().isOk());

        // Can report event
        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "UNSAFE_CONDITION",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Supervisor event",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());

        MvcResult result = postWithAuth("/api/v1/sig/events", eventJson, session)
                .andExpect(status().isCreated())
                .andReturn();

        String eventId = result.getResponse().getHeader("Location").substring(result.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Can start investigation using alias /investigation or /investigation/start
        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation", "{}", session)
                .andExpect(status().isOk());

        // Can require actions
        postWithAuth("/api/v1/sig/events/" + eventId + "/require-actions", "{}", session)
                .andExpect(status().isOk());

        // Can create corrective action
        String actionJson = String.format("""
                {
                    "description": "Accion correctiva supervisor",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(7));
        MvcResult actionResult = postWithAuth("/api/v1/sig/events/" + eventId + "/actions", actionJson, session)
                .andExpect(status().isCreated())
                .andReturn();
        String actionId = actionResult.getResponse().getHeader("Location").substring(actionResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Can start action
        postWithAuth("/api/v1/sig/actions/" + actionId + "/start", "{}", session)
                .andExpect(status().isOk());

        // Cannot verify action (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/actions/" + actionId + "/verify", "{\"verificationNotes\":\"Ok\"}", session)
                .andExpect(status().isForbidden());

        // Cannot cancel action (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/actions/" + actionId + "/cancel", "{\"reason\":\"Cancelacion no autorizada\"}", session)
                .andExpect(status().isForbidden());

        // Cannot close event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isForbidden());

        // Cannot dismiss event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", "{\"reason\":\"Descarte no autorizado\"}", session)
                .andExpect(status().isForbidden());

        // Cannot manage IPERC (requires SIG_IPERC_GESTIONAR)
        String ipercJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "code": "IPERC-SUP-01",
                    "name": "IPERC Sup"
                }
                """, company.getId(), plant1.getId(), area1.getId());
        postWithAuth("/api/v1/sig/risk-assessments", ipercJson, session)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RBAC: Jefe de Produccion can report, investigate, and manage actions, but CANNOT close events or deliver PPE")
    void jefeProduccionRoleBoundaries() throws Exception {
        SessionHolder session = login(userJefeProd.getUsername());

        // Can read
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), session)
                .andExpect(status().isOk());

        // Can report event
        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "MEDIUM",
                    "occurredAt": "%s",
                    "title": "Jefe Prod incident",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());

        MvcResult result = postWithAuth("/api/v1/sig/events", eventJson, session)
                .andExpect(status().isCreated())
                .andReturn();
        String eventId = result.getResponse().getHeader("Location").substring(result.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Can start investigation
        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation/start", "{}", session)
                .andExpect(status().isOk());

        // Can create action
        String actionJson = String.format("""
                {
                    "description": "Accion jefe produccion",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(5));
        postWithAuth("/api/v1/sig/events/" + eventId + "/actions", actionJson, session)
                .andExpect(status().isCreated());

        // Cannot dismiss event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", "{\"reason\":\"No permitido\"}", session)
                .andExpect(status().isForbidden());

        // Cannot close event (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isForbidden());

        // Cannot deliver PPE (lacks SIG_EPP_GESTIONAR)
        String deliverPpeJson = String.format("""
                {
                    "companyId": "%s",
                    "workerId": "%s",
                    "ppeDefinitionId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 1.0,
                    "expiresAt": "%s"
                }
                """, company.getId(), userJefeProd.getId(), UUID.randomUUID(), UUID.randomUUID(), LocalDate.now().plusDays(30));
        postWithAuth("/api/v1/sig/ppe-assignments/deliver", deliverPpeJson, session)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RBAC: Operario, Calidad and Mantenimiento can read and report events, but CANNOT investigate or manage actions")
    void operarioCalidadMantenimientoBoundaries() throws Exception {
        // Operario can read and report in own area
        SessionHolder opSession = login(userOperario.getUsername());
        getWithAuth("/api/v1/sig/events?areaId=" + area1.getId(), opSession)
                .andExpect(status().isOk());

        String eventOp = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Operario report",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());
        MvcResult resultOp = postWithAuth("/api/v1/sig/events", eventOp, opSession)
                .andExpect(status().isCreated())
                .andReturn();
        String eventIdOp = resultOp.getResponse().getHeader("Location").substring(resultOp.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Operario cannot investigate
        postWithAuth("/api/v1/sig/events/" + eventIdOp + "/investigation", "{}", opSession)
                .andExpect(status().isForbidden());

        // Calidad can read and report, but cannot investigate
        SessionHolder calSession = login(userCalidad.getUsername());
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), calSession)
                .andExpect(status().isOk());
        postWithAuth("/api/v1/sig/events/" + eventIdOp + "/investigation", "{}", calSession)
                .andExpect(status().isForbidden());

        // Mantenimiento can read and report, but cannot investigate or record waste
        SessionHolder mantSession = login(userMantenimiento.getUsername());
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), mantSession)
                .andExpect(status().isOk());
        postWithAuth("/api/v1/sig/events/" + eventIdOp + "/investigation", "{}", mantSession)
                .andExpect(status().isForbidden());

        String wasteJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "wasteTypeId": "%s",
                    "quantity": 5.0
                }
                """, company.getId(), plant1.getId(), area1.getId(), UUID.randomUUID());
        postWithAuth("/api/v1/sig/waste-records", wasteJson, mantSession)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RBAC: Almacen and Analista have SIG_VER only; CANNOT report events or deliver PPE")
    void almacenAndAnalistaRoleBoundaries() throws Exception {
        // Almacen can read events & PPE, but CANNOT report events and CANNOT deliver PPE
        SessionHolder almSession = login(userAlmacen.getUsername());
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), almSession)
                .andExpect(status().isOk());
        getWithAuth("/api/v1/sig/ppe-assignments?companyId=" + company.getId(), almSession)
                .andExpect(status().isOk());

        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Almacen unauthorized event",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());
        postWithAuth("/api/v1/sig/events", eventJson, almSession)
                .andExpect(status().isForbidden());

        String deliverJson = String.format("""
                {
                    "companyId": "%s",
                    "workerId": "%s",
                    "ppeDefinitionId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 1.0,
                    "expiresAt": "%s"
                }
                """, company.getId(), userAlmacen.getId(), UUID.randomUUID(), UUID.randomUUID(), LocalDate.now().plusDays(30));
        postWithAuth("/api/v1/sig/ppe-assignments/deliver", deliverJson, almSession)
                .andExpect(status().isForbidden());

        // Analista can read but cannot report events
        SessionHolder analSession = login(userAnalista.getUsername());
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), analSession)
                .andExpect(status().isOk());
        postWithAuth("/api/v1/sig/events", eventJson, analSession)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RBAC: Event dismiss and Action cancel/verify strictly require SIG_CERRAR")
    void cancellationAndDismissBoundariesExplicitlyRequireSigCerrar() throws Exception {
        SessionHolder sigSession = login(userSigCompany.getUsername());
        SessionHolder supSession = login(userSupervisor.getUsername());

        // Create event
        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "MEDIUM",
                    "occurredAt": "%s",
                    "title": "Dismiss & Cancel test event",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());
        MvcResult evtResult = postWithAuth("/api/v1/sig/events", eventJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String eventId = evtResult.getResponse().getHeader("Location").substring(evtResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Supervisor attempts dismiss -> 403 Forbidden (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", "{\"reason\":\"Intento supervisor\"}", supSession)
                .andExpect(status().isForbidden());

        // User with SIG_CERRAR can dismiss
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", "{\"reason\":\"Descarte por SIG autorizado\"}", sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"));

        // Create another event and action for cancel test
        MvcResult evtResult2 = postWithAuth("/api/v1/sig/events", eventJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String eventId2 = evtResult2.getResponse().getHeader("Location").substring(evtResult2.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        String actionJson = String.format("""
                {
                    "description": "Accion para cancelacion",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(10));
        MvcResult actResult = postWithAuth("/api/v1/sig/events/" + eventId2 + "/actions", actionJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String actionId = actResult.getResponse().getHeader("Location").substring(actResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Supervisor attempts cancel -> 403 Forbidden (requires SIG_CERRAR)
        postWithAuth("/api/v1/sig/actions/" + actionId + "/cancel", "{\"reason\":\"Intento supervisor\"}", supSession)
                .andExpect(status().isForbidden());

        // User with SIG_CERRAR can cancel
        postWithAuth("/api/v1/sig/actions/" + actionId + "/cancel", "{\"reason\":\"Cancelado por SIG autorizado\"}", sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("API: Route aliases and newly added query endpoints work as expected")
    void routeAliasesAndQueryEndpointsVerification() throws Exception {
        SessionHolder sigSession = login(userSigCompany.getUsername());

        // 1. Create event
        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Alias test event",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());
        MvcResult evtResult = postWithAuth("/api/v1/sig/events", eventJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String eventId = evtResult.getResponse().getHeader("Location").substring(evtResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Test alias: /events/{id}/investigation (without /start)
        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation", "{}", sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_INVESTIGATION"));

        // Test alias: /events/{id}/require-actions
        postWithAuth("/api/v1/sig/events/" + eventId + "/require-actions", "{}", sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIONS_PENDING"));

        // Create action
        String actionJson = String.format("""
                {
                    "description": "Alias test action",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(7));
        MvcResult actResult = postWithAuth("/api/v1/sig/events/" + eventId + "/actions", actionJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String actionId = actResult.getResponse().getHeader("Location").substring(actResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Test GET /actions/{id} and GET /events/actions/{id}
        getWithAuth("/api/v1/sig/actions/" + actionId, sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actionId));
        getWithAuth("/api/v1/sig/events/actions/" + actionId, sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actionId));

        // Test IPERC: create assessment and item
        String ipercCode = "IPERC-AL-" + UUID.randomUUID().toString().substring(0, 6);
        String ipercJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "code": "%s",
                    "name": "IPERC Alias Test"
                }
                """, company.getId(), plant1.getId(), area1.getId(), ipercCode);
        MvcResult ipercResult = postWithAuth("/api/v1/sig/risk-assessments", ipercJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String ipercId = ipercResult.getResponse().getHeader("Location").substring(ipercResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Test GET /{id}/items
        getWithAuth("/api/v1/sig/risk-assessments/" + ipercId + "/items", sigSession)
                .andExpect(status().isOk());

        // Activate assessment so revision can be created
        postWithAuth("/api/v1/sig/risk-assessments/" + ipercId + "/activate", "{\"effectiveFrom\":\"2026-01-01\"}", sigSession)
                .andExpect(status().isOk());

        // Test alias: /{id}/revision (singular)
        postWithAuth("/api/v1/sig/risk-assessments/" + ipercId + "/revision", "{}", sigSession)
                .andExpect(status().isCreated());

        // Test Waste alias: /waste-records/{id}/disposition
        UUID wasteTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM app.sig_waste_types WHERE company_id = ? LIMIT 1",
                UUID.class, company.getId()
        );
        String wasteJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "wasteTypeId": "%s",
                    "quantity": 10.0
                }
                """, company.getId(), plant1.getId(), area1.getId(), wasteTypeId);
        MvcResult wasteResult = postWithAuth("/api/v1/sig/waste-records", wasteJson, sigSession)
                .andExpect(status().isCreated())
                .andReturn();
        String wasteId = wasteResult.getResponse().getHeader("Location").substring(wasteResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);
        postWithAuth("/api/v1/sig/waste-records/" + wasteId + "/disposition", "{}", sigSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPOSED"));
    }

    // ==========================================
    // 3. Organizational Scope Enforcement
    // ==========================================

    @Test
    @DisplayName("Scope: Plant-scoped user cannot create or access events of another plant")
    void plantScopeBoundaries() throws Exception {
        SessionHolder session = login(userSigPlant1.getUsername());

        // Attempting to create event in Plant 2 -> 403 Forbidden
        String eventInPlant2Json = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Cross-plant event",
                    "description": "Desc"
                }
                """, company.getId(), plant2.getId(), area2.getId(), Instant.now());

        postWithAuth("/api/v1/sig/events", eventInPlant2Json, session)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Scope: Strict NULL area rejection - Area-scoped user cannot create event without areaId")
    void areaUserNullAreaRejected() throws Exception {
        SessionHolder session = login(userSigArea1.getUsername());

        // Area-scoped user creates event with areaId = null -> 403 Forbidden
        String eventNullAreaJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": null,
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Null area event",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), Instant.now());

        postWithAuth("/api/v1/sig/events", eventNullAreaJson, session)
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // 4. IDOR Prevention Tests
    // ==========================================

    @Test
    @DisplayName("IDOR: Plant 1 user cannot access Plant 2 event, IPERC or waste record by direct ID")
    void idorPreventionBetweenPlants() throws Exception {
        SessionHolder session = login(userSigPlant1.getUsername());

        // Event of Plant 2
        getWithAuth("/api/v1/sig/events/" + plant2EventId, session)
                .andExpect(status().isForbidden());

        // Risk Assessment of Plant 2
        getWithAuth("/api/v1/sig/risk-assessments/" + plant2RiskAssessmentId, session)
                .andExpect(status().isForbidden());

        // Waste record of Plant 2
        getWithAuth("/api/v1/sig/waste-records/" + plant2WasteRecordId, session)
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // 5. Actor Spoofing Prevention
    // ==========================================

    @Test
    @DisplayName("Actor Spoofing: Persisted actor is strictly the authenticated session user")
    void actorSpoofingPrevention() throws Exception {
        SessionHolder session = login(userSigCompany.getUsername());

        String eventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Actor spoof test",
                    "description": "Desc"
                }
                """, company.getId(), plant1.getId(), area1.getId(), Instant.now());

        MvcResult result = postWithAuth("/api/v1/sig/events", eventJson, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reportedByUserId").value(userSigCompany.getId().toString()))
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        String eventId = location.substring(location.lastIndexOf('/') + 1);

        UUID persistedReporter = jdbcTemplate.queryForObject(
                "SELECT reported_by_user_id FROM app.sig_events WHERE id = ?",
                UUID.class, UUID.fromString(eventId)
        );
        assertThat(persistedReporter).isEqualTo(userSigCompany.getId());
    }
}
