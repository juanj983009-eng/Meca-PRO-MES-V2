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
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 9 — SIG Controller Functional End-to-End IT")
class SigControllerIT extends PostgresContainerBase {

    protected static final String TEST_PASSWORD = "Password123!";

    @Autowired protected WebApplicationContext context;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected CompanyRepository companyRepository;
    @Autowired protected PlantRepository plantRepository;
    @Autowired protected AreaRepository areaRepository;
    @Autowired protected WorkstationRepository workstationRepository;
    @Autowired protected MachineRepository machineRepository;
    @Autowired protected MachineAssignmentRepository machineAssignmentRepository;
    @Autowired protected WorkerRepository workerRepository;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected UserScopeRepository userScopeRepository;
    @Autowired protected WarehouseRepository warehouseRepository;
    @Autowired protected StorageLocationRepository storageLocationRepository;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Plant plant;
    protected Area area;
    protected Workstation workstation;
    protected Machine machine;
    protected Worker worker;
    protected User sigUser;

    protected Warehouse warehouse;
    protected StorageLocation location;
    protected UUID ppeItemId;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company SIG " + suffix, "TAX-" + suffix, true, now, now
        ));

        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta SIG", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area Mecanizado SIG",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        workstation = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS-" + suffix, "Workstation SIG",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        machine = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "M-" + suffix, "Machine SIG", "CNC",
                "Maker", "Model X", "SN-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));

        machineAssignmentRepository.save(new MachineAssignment(
                UUID.randomUUID(), machine, workstation, now, null, "Setup", "system", now
        ));

        worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "W-" + suffix, "Juan", "Perez",
                "7000" + suffix.substring(0, 4), true, now, now
        ));

        // Warehouse setup for PPE
        warehouse = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plant.getId(), "WH-" + suffix, "Warehouse SIG",
                WarehouseType.GENERAL, true, now, now
        ));

        location = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), warehouse.getId(), "LOC-" + suffix, "Location SIG",
                true, now, now
        ));

        ppeItemId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Casco Seguridad', 'RAW_MATERIAL', 'UND', false, 1, true, ?, ?, 0)",
                ppeItemId, company.getId(), "ITM-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, NULL, 10.000, 0)",
                UUID.randomUUID(), ppeItemId, location.getId()
        );

        // Permissions & SIG Role
        Permission pVer = getOrCreatePermission("SIG_VER", "Ver SIG", "SIG");
        Permission pEvtReg = getOrCreatePermission("SIG_EVENTO_REGISTRAR", "Registrar Evento", "SIG");
        Permission pEvtGes = getOrCreatePermission("SIG_EVENTO_GESTIONAR", "Gestionar Evento", "SIG");
        Permission pCerrar = getOrCreatePermission("SIG_CERRAR", "Cerrar SIG", "SIG");
        Permission pIperc = getOrCreatePermission("SIG_IPERC_GESTIONAR", "Gestionar IPERC", "SIG");
        Permission pEpp = getOrCreatePermission("SIG_EPP_GESTIONAR", "Gestionar EPP", "SIG");
        Permission pRes = getOrCreatePermission("SIG_RESIDUO_GESTIONAR", "Gestionar Residuos", "SIG");
        Permission pAlmVer = getOrCreatePermission("ALMACEN_VER", "Ver Almacen", "WAREHOUSE");

        Role roleSig = new Role(UUID.randomUUID(), "ROLE_SIG_" + suffix, "SIG Master", null, now);
        roleSig.addPermission(pVer);
        roleSig.addPermission(pEvtReg);
        roleSig.addPermission(pEvtGes);
        roleSig.addPermission(pCerrar);
        roleSig.addPermission(pIperc);
        roleSig.addPermission(pEpp);
        roleSig.addPermission(pRes);
        roleSig.addPermission(pAlmVer);
        roleSig = roleRepository.save(roleSig);

        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);
        sigUser = new User(UUID.randomUUID(), company, null, "sig." + suffix, encodedPwd, UserStatus.ACTIVE, now, now);
        sigUser.addRole(roleSig);
        sigUser = userRepository.save(sigUser);
        userScopeRepository.save(UserScope.ofCompany(sigUser, company, now));
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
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

    public ResultActions putWithAuth(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(put(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("Complete Events & Corrective Actions lifecycle: Report -> Investigate -> Require Actions -> Action Start -> Complete -> Verify -> Close")
    void fullEventAndActionLifecycle() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        // 1. Report Event
        String createEventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "workstationId": "%s",
                    "machineId": "%s",
                    "affectedWorkerId": "%s",
                    "type": "ACCIDENT",
                    "severity": "HIGH",
                    "occurredAt": "%s",
                    "title": "Corte superficial en mano",
                    "description": "Operador sufrio corte leve manipulando rebaba",
                    "immediateAction": "Primeros auxilios aplicados"
                }
                """, company.getId(), plant.getId(), area.getId(), workstation.getId(), machine.getId(), worker.getId(), Instant.now());

        MvcResult createResult = postWithAuth("/api/v1/sig/events", createEventJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("REPORTED"))
                .andExpect(jsonPath("$.type").value("ACCIDENT"))
                .andExpect(jsonPath("$.severity").value("HIGH"))
                .andExpect(jsonPath("$.reportedByUserId").value(sigUser.getId().toString()))
                .andReturn();

        String eventLocation = createResult.getResponse().getHeader("Location");
        String eventId = eventLocation.substring(eventLocation.lastIndexOf('/') + 1);

        // 2. Get Event by ID
        getWithAuth("/api/v1/sig/events/" + eventId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(eventId))
                .andExpect(jsonPath("$.title").value("Corte superficial en mano"));

        // 3. List Events
        getWithAuth("/api/v1/sig/events?companyId=" + company.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 4. Start Investigation
        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation/start", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_INVESTIGATION"))
                .andExpect(jsonPath("$.investigatedByUserId").value(sigUser.getId().toString()));

        // 5. Require Actions
        postWithAuth("/api/v1/sig/events/" + eventId + "/actions-required", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIONS_PENDING"));

        // 6. Create Corrective Action
        String createActionJson = String.format("""
                {
                    "description": "Capacitar al personal en uso obligatorio de guantes anticorte",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(7));

        MvcResult actionResult = postWithAuth("/api/v1/sig/events/" + eventId + "/actions", createActionJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.assignedByUserId").value(sigUser.getId().toString()))
                .andReturn();

        String actionLocation = actionResult.getResponse().getHeader("Location");
        String actionId = actionLocation.substring(actionLocation.lastIndexOf('/') + 1);

        // 7. List Actions for Event
        getWithAuth("/api/v1/sig/events/" + eventId + "/actions", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(actionId));

        // 8. Start Action
        postWithAuth("/api/v1/sig/actions/" + actionId + "/start", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 9. Complete Action
        postWithAuth("/api/v1/sig/actions/" + actionId + "/complete", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 10. Attempt to Close Event while Action is not verified -> Conflict 409
        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isConflict());

        // 11. Verify Action
        String verifyActionJson = """
                {
                    "verificationNotes": "Capacitacion completada con 100% de asistencia"
                }
                """;
        postWithAuth("/api/v1/sig/actions/" + actionId + "/verify", verifyActionJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.verifiedByUserId").value(sigUser.getId().toString()))
                .andExpect(jsonPath("$.verificationNotes").value("Capacitacion completada con 100% de asistencia"));

        // 12. Close Event -> 200 OK
        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());
    }

    @Test
    @DisplayName("Event dismissal lifecycle: Report -> Dismiss")
    void eventDismissLifecycle() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        String createEventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "UNSAFE_CONDITION",
                    "severity": "LOW",
                    "occurredAt": "%s",
                    "title": "Falsa alarma de cable suelto",
                    "description": "Reporte inicial descartado por inspeccion visual"
                }
                """, company.getId(), plant.getId(), area.getId(), Instant.now());

        MvcResult createResult = postWithAuth("/api/v1/sig/events", createEventJson, session)
                .andExpect(status().isCreated())
                .andReturn();

        String location = createResult.getResponse().getHeader("Location");
        String eventId = location.substring(location.lastIndexOf('/') + 1);

        String dismissJson = """
                {
                    "reason": "El cable correspondia a equipo desconectado y desenergizado en mantenimiento"
                }
                """;
        postWithAuth("/api/v1/sig/events/" + eventId + "/dismiss", dismissJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"))
                .andExpect(jsonPath("$.investigationNotes").value("El cable correspondia a equipo desconectado y desenergizado en mantenimiento"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());
    }

    @Test
    @DisplayName("Action cancellation lifecycle: Report -> Require Actions -> Create Action -> Cancel Action -> Close Event")
    void actionCancelLifecycle() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        String createEventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "type": "INCIDENT",
                    "severity": "MEDIUM",
                    "occurredAt": "%s",
                    "title": "Derrame menor de refrigerante",
                    "description": "Fuga leve contenida inmediatamente"
                }
                """, company.getId(), plant.getId(), area.getId(), Instant.now());

        MvcResult createResult = postWithAuth("/api/v1/sig/events", createEventJson, session)
                .andExpect(status().isCreated())
                .andReturn();

        String eventId = createResult.getResponse().getHeader("Location").substring(createResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        postWithAuth("/api/v1/sig/events/" + eventId + "/investigation/start", "{}", session).andExpect(status().isOk());
        postWithAuth("/api/v1/sig/events/" + eventId + "/actions-required", "{}", session).andExpect(status().isOk());

        String createActionJson = String.format("""
                {
                    "description": "Comprar bandeja de contencion extra",
                    "responsibleWorkerId": "%s",
                    "dueDate": "%s"
                }
                """, worker.getId(), LocalDate.now().plusDays(5));

        MvcResult actionResult = postWithAuth("/api/v1/sig/events/" + eventId + "/actions", createActionJson, session)
                .andExpect(status().isCreated())
                .andReturn();

        String actionId = actionResult.getResponse().getHeader("Location").substring(actionResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        String cancelActionJson = """
                {
                    "reason": "Ya se contaba con bandejas suficientes en stock central"
                }
                """;
        postWithAuth("/api/v1/sig/actions/" + actionId + "/cancel", cancelActionJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Ya se contaba con bandejas suficientes en stock central"));

        postWithAuth("/api/v1/sig/events/" + eventId + "/close", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    @DisplayName("Risk Assessment (IPERC) lifecycle: Draft -> Add Item -> Activate -> Revision -> Archive")
    void riskAssessmentLifecycle() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        String ipercCode = "IPERC-" + suffix;

        // 1. Create Draft Risk Assessment
        String createIpercJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "code": "%s",
                    "name": "Matriz IPERC Torneado CNC"
                }
                """, company.getId(), plant.getId(), area.getId(), ipercCode);

        MvcResult createResult = postWithAuth("/api/v1/sig/risk-assessments", createIpercJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.revisionNumber").value(1))
                .andExpect(jsonPath("$.createdByUserId").value(sigUser.getId().toString()))
                .andReturn();

        String assessmentId = createResult.getResponse().getHeader("Location").substring(createResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // 2. Add Item to Assessment
        String addItemJson = """
                {
                    "processName": "Mecanizado de piezas",
                    "activity": "Cambio de insertos CNC",
                    "routine": true,
                    "hazard": "Bordes afilados de insertos de carburo",
                    "risk": "Cortes en dedos",
                    "existingControls": "Uso de guantes ligeros",
                    "proposedControls": "Uso de guantes anticorte nivel 5",
                    "probability": 2,
                    "severity": 2,
                    "responsibleUserId": null
                }
                """;

        postWithAuth("/api/v1/sig/risk-assessments/" + assessmentId + "/items", addItemJson, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.riskScore").value(4))
                .andExpect(jsonPath("$.riskLevel").value("LOW"));

        // 3. Get Assessment
        getWithAuth("/api/v1/sig/risk-assessments/" + assessmentId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessmentId));

        // 4. Activate Assessment
        String activateJson = String.format("""
                {
                    "effectiveFrom": "%s"
                }
                """, LocalDate.now());

        postWithAuth("/api/v1/sig/risk-assessments/" + assessmentId + "/activate", activateJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.approvedByUserId").value(sigUser.getId().toString()))
                .andExpect(jsonPath("$.activatedAt").isNotEmpty());

        // 5. Query Active Assessment
        getWithAuth(String.format("/api/v1/sig/risk-assessments/active?companyId=%s&plantId=%s&areaId=%s&code=%s",
                company.getId(), plant.getId(), area.getId(), ipercCode), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessmentId))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 6. Attempt to add item to ACTIVE assessment -> 409 Conflict (immutable)
        postWithAuth("/api/v1/sig/risk-assessments/" + assessmentId + "/items", addItemJson, session)
                .andExpect(status().isConflict());

        // 7. Create Revision
        MvcResult revResult = postWithAuth("/api/v1/sig/risk-assessments/" + assessmentId + "/revisions", "{}", session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.revisionNumber").value(2))
                .andReturn();

        String rev2Id = revResult.getResponse().getHeader("Location").substring(revResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // 8. Activate Rev 2 (supersedes Rev 1)
        postWithAuth("/api/v1/sig/risk-assessments/" + rev2Id + "/activate", activateJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.revisionNumber").value(2));

        // Rev 1 should now be SUPERSEDED
        getWithAuth("/api/v1/sig/risk-assessments/" + assessmentId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUPERSEDED"));

        // 9. Archive Rev 2
        postWithAuth("/api/v1/sig/risk-assessments/" + rev2Id + "/archive", "{}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    @DisplayName("PPE lifecycle with Warehouse debit: Create Def -> Deliver -> Replace -> Return")
    void ppeLifecycleWithWarehouseIntegration() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        // 1. Create PPE Definition
        String createPpeDefJson = String.format("""
                {
                    "companyId": "%s",
                    "itemId": "%s",
                    "replacementDays": 90,
                    "requiresReturn": true,
                    "active": true
                }
                """, company.getId(), ppeItemId);

        MvcResult ppeDefResult = postWithAuth("/api/v1/sig/ppe-definitions", createPpeDefJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.replacementDays").value(90))
                .andReturn();

        String ppeDefId = ppeDefResult.getResponse().getHeader("Location").substring(ppeDefResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // 2. Update PPE Definition (with profile fields) & verify persistence
        String updatePpeDefJson = """
                {
                    "replacementDays": 120,
                    "requiresReturn": true,
                    "active": true,
                    "purpose": "Protección auditiva en zona de prensas",
                    "characteristics": "Atenuación NRR 28 dB, diadema dieléctrica",
                    "usageRecommendations": "Limpiar almohadillas después de cada turno"
                }
                """;
        putWithAuth("/api/v1/sig/ppe-definitions/" + ppeDefId, updatePpeDefJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replacementDays").value(120))
                .andExpect(jsonPath("$.purpose").value("Protección auditiva en zona de prensas"))
                .andExpect(jsonPath("$.characteristics").value("Atenuación NRR 28 dB, diadema dieléctrica"))
                .andExpect(jsonPath("$.usageRecommendations").value("Limpiar almohadillas después de cada turno"))
                .andExpect(jsonPath("$.itemCode").isNotEmpty())
                .andExpect(jsonPath("$.hasImage").value(false));

        // 2b. Upload valid PNG image, fetch it, reject invalid MIME, and delete it
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile validPng = new MockMultipartFile("file", "casco.png", "image/png", pngBytes);
        mockMvc.perform(multipart("/api/v1/sig/ppe-definitions/" + ppeDefId + "/image")
                        .file(validPng)
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .cookie(session.xsrfCookie())
                        .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasImage").value(true))
                .andExpect(jsonPath("$.imageFilename").value("casco.png"));

        mockMvc.perform(get("/api/v1/sig/ppe-definitions/" + ppeDefId + "/image")
                        .session(session.session())
                        .cookie(session.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType(MediaType.IMAGE_PNG))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(pngBytes));

        MockMultipartFile invalidFile = new MockMultipartFile("file", "doc.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/v1/sig/ppe-definitions/" + ppeDefId + "/image")
                        .file(invalidFile)
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .cookie(session.xsrfCookie())
                        .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/v1/sig/ppe-definitions/" + ppeDefId + "/image")
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .cookie(session.xsrfCookie())
                        .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasImage").value(false));

        getWithAuth("/api/v1/sig/ppe-definitions/" + ppeDefId + "/image", session)
                .andExpect(status().isNotFound());

        // 3. Deliver PPE (quantity = 2) -> checks warehouse stock reduced from 10 to 8
        String deliverJson = String.format("""
                {
                    "companyId": "%s",
                    "workerId": "%s",
                    "ppeDefinitionId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 2.000,
                    "expiresAt": "%s",
                    "notes": "Entrega semestral"
                }
                """, company.getId(), worker.getId(), ppeDefId, location.getId(), LocalDate.now().plusDays(120));

        MvcResult deliverResult = postWithAuth("/api/v1/sig/ppe-assignments/deliver", deliverJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.persistedStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.effectiveStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.deliveredByUserId").value(sigUser.getId().toString()))
                .andExpect(jsonPath("$.quantity").value(2))
                .andReturn();

        String assignmentId = deliverResult.getResponse().getHeader("Location").substring(deliverResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // Verify stock balance in DB
        BigDecimal remainingStock1 = jdbcTemplate.queryForObject(
                "SELECT quantity FROM app.stock_balances WHERE item_id = ? AND storage_location_id = ?",
                BigDecimal.class, ppeItemId, location.getId()
        );
        assertThat(remainingStock1).isEqualByComparingTo(new BigDecimal("8.000"));

        // 4. Query PPE assignments
        getWithAuth("/api/v1/sig/ppe-assignments/" + assignmentId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assignmentId));

        getWithAuth("/api/v1/sig/ppe-assignments?companyId=" + company.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 5. Replace PPE (replace 2 units) -> stock reduced from 8 to 6
        String replaceJson = String.format("""
                {
                    "sourceLocationId": "%s",
                    "quantity": 2.000,
                    "expiresAt": "%s",
                    "replacementReason": "Casco rajado por impacto de esquirla"
                }
                """, location.getId(), LocalDate.now().plusDays(120));

        MvcResult replaceResult = postWithAuth("/api/v1/sig/ppe-assignments/" + assignmentId + "/replace", replaceJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistedStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn();

        String responseContent = replaceResult.getResponse().getContentAsString();
        String newAssignmentId = com.jayway.jsonpath.JsonPath.read(responseContent, "$.id");

        BigDecimal remainingStock2 = jdbcTemplate.queryForObject(
                "SELECT quantity FROM app.stock_balances WHERE item_id = ? AND storage_location_id = ?",
                BigDecimal.class, ppeItemId, location.getId()
        );
        assertThat(remainingStock2).isEqualByComparingTo(new BigDecimal("6.000"));

        // Old assignment is now REPLACED
        getWithAuth("/api/v1/sig/ppe-assignments/" + assignmentId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistedStatus").value("REPLACED"));

        // 6. Return new assignment
        String returnJson = """
                {
                    "notes": "Devolucion por cese de labores"
                }
                """;
        postWithAuth("/api/v1/sig/ppe-assignments/" + newAssignmentId + "/return", returnJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistedStatus").value("RETURNED"));
    }

    @Test
    @DisplayName("Waste Management lifecycle: Create Waste Type -> Update -> Record Waste -> Cancel")
    void wasteLifecycle() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        // 1. Create Waste Type
        String wasteTypeCode = "RES-" + suffix;
        String createWasteTypeJson = String.format("""
                {
                    "companyId": "%s",
                    "code": "%s",
                    "name": "Aceite Usado de Corte",
                    "hazardous": true,
                    "unitOfMeasure": "LITROS",
                    "active": true
                }
                """, company.getId(), wasteTypeCode);

        MvcResult wtResult = postWithAuth("/api/v1/sig/waste-types", createWasteTypeJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.code").value(wasteTypeCode))
                .andExpect(jsonPath("$.hazardous").value(true))
                .andReturn();

        String wasteTypeId = wtResult.getResponse().getHeader("Location").substring(wtResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // 2. Update Waste Type
        String updateWtJson = """
                {
                    "name": "Aceite Usado Sintetico de Corte",
                    "hazardous": true,
                    "active": true
                }
                """;
        putWithAuth("/api/v1/sig/waste-types/" + wasteTypeId, updateWtJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Aceite Usado Sintetico de Corte"));

        // 3. List Waste Types
        getWithAuth("/api/v1/sig/waste-types?companyId=" + company.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 4. Record Waste
        String recordWasteJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s",
                    "areaId": "%s",
                    "wasteTypeId": "%s",
                    "quantity": 25.500,
                    "notes": "Retiro mensual de tambor"
                }
                """, company.getId(), plant.getId(), area.getId(), wasteTypeId);

        MvcResult recordResult = postWithAuth("/api/v1/sig/waste-records", recordWasteJson, session)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.quantity").value(25.5))
                .andExpect(jsonPath("$.status").value("GENERATED"))
                .andExpect(jsonPath("$.recordedByUserId").value(sigUser.getId().toString()))
                .andReturn();

        String recordId = recordResult.getResponse().getHeader("Location").substring(recordResult.getResponse().getHeader("Location").lastIndexOf('/') + 1);

        // 5. Query Waste Records
        getWithAuth("/api/v1/sig/waste-records/" + recordId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(recordId));

        getWithAuth("/api/v1/sig/waste-records?companyId=" + company.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 6. Cancel Waste Record
        String cancelRecordJson = """
                {
                    "reason": "Error en peso registrado: era galones en vez de litros"
                }
                """;
        postWithAuth("/api/v1/sig/waste-records/" + recordId + "/cancel", cancelRecordJson, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Error en peso registrado: era galones en vez de litros"));
    }

    @Test
    @DisplayName("Error mappings: 404 for unknown resources and 400 for invalid request body")
    void errorMappings() throws Exception {
        SessionHolder session = login(sigUser.getUsername());

        // 404
        getWithAuth("/api/v1/sig/events/" + UUID.randomUUID(), session)
                .andExpect(status().isNotFound());

        // 400 Validation Error (missing required title and type)
        String invalidEventJson = String.format("""
                {
                    "companyId": "%s",
                    "plantId": "%s"
                }
                """, company.getId(), plant.getId());

        postWithAuth("/api/v1/sig/events", invalidEventJson, session)
                .andExpect(status().isBadRequest());
    }
}
