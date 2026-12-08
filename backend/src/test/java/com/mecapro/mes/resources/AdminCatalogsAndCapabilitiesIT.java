package com.mecapro.mes.resources;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 11 — Admin Catalogs (Shifts, Admin Capabilities, Areas) Security & Audit IT")
class AdminCatalogsAndCapabilitiesIT extends PostgresContainerBase {

    @Autowired private WebApplicationContext context;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private com.mecapro.mes.organization.infrastructure.ShiftRepository shiftRepository;
    @Autowired private com.mecapro.mes.resources.infrastructure.CapabilityRepository capabilityRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlatformTransactionManager transactionManager;

    private MockMvc mockMvc;

    private UUID company1Id;
    private UUID company2Id;
    private UUID plant1Id;
    private UUID plant2Id;
    private UUID ws1Id;
    private UUID ws2Id;
    private UUID machine1Id;
    private UUID machine2Id;

    private String admin1Username;
    private String viewerOnlyUsername;
    private String suffix;

    private record SessionContext(MockHttpSession session, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        admin1Username = "catadmin." + suffix;
        viewerOnlyUsername = "catview." + suffix;

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            Instant now = Instant.now();

            Company c1 = companyRepository.save(new Company(
                    UUID.randomUUID(), "C1-" + suffix, "Company 1", null, true, now, now));
            Company c2 = companyRepository.save(new Company(
                    UUID.randomUUID(), "C2-" + suffix, "Company 2", null, true, now, now));
            company1Id = c1.getId();
            company2Id = c2.getId();

            Plant p1 = plantRepository.save(new Plant(
                    UUID.randomUUID(), c1, "P1-" + suffix, "Plant 1", null, null, PlantStatus.ACTIVA, now, now));
            Plant p2 = plantRepository.save(new Plant(
                    UUID.randomUUID(), c2, "P2-" + suffix, "Plant 2", null, null, PlantStatus.ACTIVA, now, now));
            plant1Id = p1.getId();
            plant2Id = p2.getId();

            Area a1 = areaRepository.save(new Area(
                    UUID.randomUUID(), p1, "A1-" + suffix, "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
            Area a2 = areaRepository.save(new Area(
                    UUID.randomUUID(), p2, "A2-" + suffix, "Area 2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));

            Workstation w1 = workstationRepository.save(new Workstation(
                    UUID.randomUUID(), a1, "WS1-" + suffix, "WS 1", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
            Workstation w2 = workstationRepository.save(new Workstation(
                    UUID.randomUUID(), a2, "WS2-" + suffix, "WS 2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
            ws1Id = w1.getId();
            ws2Id = w2.getId();

            Machine m1 = machineRepository.save(new Machine(
                    UUID.randomUUID(), c1, "M1-" + suffix, "Machine 1", "CNC", "Haas", "VF2",
                    "SN1-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
            machineAssignmentRepository.save(MachineAssignment.create(m1, w1, "Init", "test", now));
            machine1Id = m1.getId();

            Machine m2 = machineRepository.save(new Machine(
                    UUID.randomUUID(), c2, "M2-" + suffix, "Machine 2", "CNC", "Haas", "VF2",
                    "SN2-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
            machineAssignmentRepository.save(MachineAssignment.create(m2, w2, "Init", "test", now));
            machine2Id = m2.getId();

            Permission pPlantaVer = ensurePermission("PLANTA_VER", "Ver plantas", "ORG", now);
            Permission pPlantaGest = ensurePermission("PLANTA_GESTIONAR", "Gestionar plantas", "ORG", now);
            Permission pMaqVer = ensurePermission("MAQUINA_VER", "Ver máquinas", "RESOURCES", now);
            Permission pMaqGest = ensurePermission("MAQUINA_GESTIONAR", "Gestionar máquinas", "RESOURCES", now);
            Permission pEstGest = ensurePermission("ESTACION_GESTIONAR", "Gestionar estaciones", "ORG", now);

            Role adminRole = ensureRole("CAT_ADMIN_" + suffix, List.of(
                    pPlantaVer, pPlantaGest, pMaqVer, pMaqGest, pEstGest), now);
            Role viewerRole = ensureRole("CAT_VIEW_" + suffix, List.of(pPlantaVer), now);

            User admin1 = new User(UUID.randomUUID(), c1, null, admin1Username,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            admin1.addRole(adminRole);
            admin1.addScope(UserScope.ofCompany(admin1, c1, now));
            userRepository.save(admin1);

            User viewer = new User(UUID.randomUUID(), c1, null, viewerOnlyUsername,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            viewer.addRole(viewerRole);
            viewer.addScope(UserScope.ofCompany(viewer, c1, now));
            userRepository.save(viewer);
        });
    }

    @Test
    @DisplayName("Shifts CRUD (list, create, toggle status), scope isolation, and audit")
    void shiftsLifecycleScopeAndAudit() throws Exception {
        SessionContext auth = login(admin1Username);
        String shiftCode = "SH-" + suffix;

        MvcResult created = mockMvc.perform(withAuth(post("/api/v1/shifts"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "code":"%s",
                                  "name":"Turno Noche",
                                  "startTime":"22:00:00",
                                  "endTime":"06:00:00"
                                }
                                """.formatted(company1Id, shiftCode)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(shiftCode))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();

        String shiftId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // Out-of-scope company -> 403
        mockMvc.perform(withAuth(post("/api/v1/shifts"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "code":"SH-X-%s",
                                  "name":"Turno Ajeno",
                                  "startTime":"06:00:00",
                                  "endTime":"14:00:00"
                                }
                                """.formatted(company2Id, suffix)))
                .andExpect(status().isForbidden());

        // List shifts only returns company1
        mockMvc.perform(get("/api/v1/shifts").session(auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(shiftCode)));

        // Toggle status -> 200
        mockMvc.perform(withAuth(patch("/api/v1/shifts/" + shiftId + "/status"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id);
        assertThat(logs).anyMatch(l -> l.getAction() == AuditAction.SHIFT_CREATED);
        assertThat(logs).anyMatch(l -> l.getAction() == AuditAction.SHIFT_STATUS_UPDATED);
    }

    @Test
    @DisplayName("Admin capabilities catalog, machine/workstation assignment with scope isolation, and audit")
    void adminCapabilitiesAndAssignmentScopeAndAudit() throws Exception {
        SessionContext adminAuth = login(admin1Username);
        SessionContext viewerAuth = login(viewerOnlyUsername);
        String capCode = "CAP_" + suffix.toUpperCase();
        capabilityRepository.save(new com.mecapro.mes.resources.domain.Capability(
                UUID.randomUUID(), capCode, "Capacidad " + suffix, "Desc", Instant.now()));

        // Viewer without MAQUINA_VER / MAQUINA_GESTIONAR / ESTACION_GESTIONAR -> 403
        mockMvc.perform(get("/api/v1/admin/capabilities").session(viewerAuth.session()))
                .andExpect(status().isForbidden());

        // Runtime creation POST /api/v1/admin/capabilities is disabled (bootstrap/migration only)
        mockMvc.perform(withAuth(post("/api/v1/admin/capabilities"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code":"CAP_RUNTIME_%s",
                                  "name":"No Permitida",
                                  "description":"Desc"
                                }
                                """.formatted(suffix)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.detail").isNotEmpty());

        // List admin capabilities -> 200
        mockMvc.perform(get("/api/v1/admin/capabilities").session(adminAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(capCode)));

        // Assign capability to own machine and workstation -> 200
        mockMvc.perform(withAuth(put("/api/v1/machines/" + machine1Id + "/capabilities"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capabilityCodes":["%s"]}
                                """.formatted(capCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capabilityCodes", hasItem(capCode)));

        mockMvc.perform(withAuth(put("/api/v1/workstations/" + ws1Id + "/capabilities"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capabilityCodes":["%s"]}
                                """.formatted(capCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capabilityCodes", hasItem(capCode)));

        // Read assigned workstation capabilities -> 200 (authorized in scope), 403 (unauthorized or out-of-scope)
        mockMvc.perform(get("/api/v1/workstations/" + ws1Id + "/capabilities").session(adminAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resourceId").value(ws1Id.toString()))
                .andExpect(jsonPath("$.capabilityCodes", hasItem(capCode)));

        mockMvc.perform(get("/api/v1/workstations/" + ws1Id + "/capabilities").session(viewerAuth.session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/workstations/" + ws2Id + "/capabilities").session(adminAuth.session()))
                .andExpect(status().isForbidden());

        // Out-of-scope machine and workstation -> 403
        mockMvc.perform(withAuth(put("/api/v1/machines/" + machine2Id + "/capabilities"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capabilityCodes":["%s"]}
                                """.formatted(capCode)))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(put("/api/v1/workstations/" + ws2Id + "/capabilities"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capabilityCodes":["%s"]}
                                """.formatted(capCode)))
                .andExpect(status().isForbidden());

        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id);
        assertThat(logs).anyMatch(l -> l.getAction() == AuditAction.MACHINE_CAPABILITIES_UPDATED);
        assertThat(logs).anyMatch(l -> l.getAction() == AuditAction.WORKSTATION_CAPABILITIES_UPDATED);
    }

    @Test
    @DisplayName("POST /api/v1/plants/{id}/areas creates area with scope check and audit")
    void createPlantAreaScopeAndAudit() throws Exception {
        SessionContext adminAuth = login(admin1Username);
        String areaCode = "AR-NEW-" + suffix;

        mockMvc.perform(withAuth(post("/api/v1/plants/" + plant1Id + "/areas"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code":"%s",
                                  "name":"Área Nueva",
                                  "areaType":"CALIDAD"
                                }
                                """.formatted(areaCode)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(areaCode))
                .andExpect(jsonPath("$.plantId").value(plant1Id.toString()));

        // Out-of-scope plant -> 403
        mockMvc.perform(withAuth(post("/api/v1/plants/" + plant2Id + "/areas"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code":"AR-X-%s",
                                  "name":"Área Ajena",
                                  "areaType":"CALIDAD"
                                }
                                """.formatted(suffix)))
                .andExpect(status().isForbidden());

        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id);
        assertThat(logs).anyMatch(l -> l.getAction() == AuditAction.AREA_CREATED);
    }

    @Test
    @DisplayName("COMPANY estricto para crear plantas, mutar turnos y crear/asignar/capacidades de máquinas sin asignar")
    void strictCompanyScope_requiredForPlantCreationShiftsAndUnassignedMachines() throws Exception {
        String localSuffix = UUID.randomUUID().toString().substring(0, 6);
        final UUID[] area1Holder = new UUID[1];
        final UUID[] freeWsId = new UUID[1];
        final String companyUser = "strict.cmp." + localSuffix;
        final String plantUser = "strict.plt." + localSuffix;
        final String areaUser = "strict.are." + localSuffix;
        final String otherCompanyUser = "strict.c2." + localSuffix;
        final UUID[] unassignedMachineId = new UUID[1];

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Instant now = Instant.now();
            Company c1 = companyRepository.findById(company1Id).orElseThrow();
            Company c2 = companyRepository.findById(company2Id).orElseThrow();
            Plant p1 = plantRepository.findById(plant1Id).orElseThrow();
            Area area1 = areaRepository.findAll().stream()
                    .filter(a -> a.getPlant().getId().equals(plant1Id))
                    .findFirst().orElseThrow();
            area1Holder[0] = area1.getId();

            Workstation freeWs = workstationRepository.save(new Workstation(
                    UUID.randomUUID(), area1, "WS-FREE-" + localSuffix, "Free WS",
                    WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
            freeWsId[0] = freeWs.getId();

            if (capabilityRepository.findByCode("CAP_TURNING").isEmpty()) {
                capabilityRepository.save(new com.mecapro.mes.resources.domain.Capability(
                        UUID.randomUUID(), "CAP_TURNING", "Turning", "Turning cap", now));
            }

            Permission plVer = ensurePermission("PLANTA_VER", "Ver plantas", "ORGANIZATION", now);
            Permission plGest = ensurePermission("PLANTA_GESTIONAR", "Gestionar plantas", "ORGANIZATION", now);
            Permission mVer = ensurePermission("MAQUINA_VER", "Ver máquinas", "RESOURCES", now);
            Permission mGest = ensurePermission("MAQUINA_GESTIONAR", "Gestionar máquinas", "RESOURCES", now);
            Permission mTr = ensurePermission("MAQUINA_TRASLADAR", "Trasladar máquinas", "RESOURCES", now);

            Role fullOrgResRole = ensureRole("STRICT_ORG_RES_" + localSuffix,
                    List.of(plVer, plGest, mVer, mGest, mTr), now);

            String hash = passwordEncoder.encode("Secret123!");

            User uc = new User(UUID.randomUUID(), c1, null, companyUser, hash, UserStatus.ACTIVE, now, now);
            uc.addRole(fullOrgResRole);
            uc.addScope(UserScope.ofCompany(uc, c1, now));
            userRepository.save(uc);

            User up = new User(UUID.randomUUID(), c1, null, plantUser, hash, UserStatus.ACTIVE, now, now);
            up.addRole(fullOrgResRole);
            up.addScope(UserScope.ofPlant(up, p1, now));
            userRepository.save(up);

            User ua = new User(UUID.randomUUID(), c1, null, areaUser, hash, UserStatus.ACTIVE, now, now);
            ua.addRole(fullOrgResRole);
            ua.addScope(UserScope.ofArea(ua, area1, now));
            userRepository.save(ua);

            User uo = new User(UUID.randomUUID(), c2, null, otherCompanyUser, hash, UserStatus.ACTIVE, now, now);
            uo.addRole(fullOrgResRole);
            uo.addScope(UserScope.ofCompany(uo, c2, now));
            userRepository.save(uo);

            Machine un = machineRepository.save(new Machine(
                    UUID.randomUUID(), c1, "UN-" + localSuffix, "Unassigned Machine", "CNC",
                    "Haas", "VF2", "SN-UN-" + localSuffix, OperationalStatus.OPERATIVA, true, now, now));
            unassignedMachineId[0] = un.getId();
        });

        SessionContext cmpAuth = login(companyUser);
        SessionContext pltAuth = login(plantUser);
        SessionContext areAuth = login(areaUser);
        SessionContext otherAuth = login(otherCompanyUser);

        // 1. Create Plant: COMPANY -> 201, PLANT/AREA/other -> 403 without Plant or AuditLog
        long plantsBefore = plantRepository.count();
        long plantAuditsBefore = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.PLANT_CREATED).count();

        for (SessionContext denied : List.of(pltAuth, areAuth, otherAuth)) {
            mockMvc.perform(withAuth(post("/api/v1/plants"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"companyId":"%s","code":"PL-DEN-%s","name":"Denied Plant","location":"Loc"}
                                    """.formatted(company1Id, UUID.randomUUID().toString().substring(0, 6))))
                    .andExpect(status().isForbidden());
        }
        assertThat(plantRepository.count()).isEqualTo(plantsBefore);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.PLANT_CREATED).count()).isEqualTo(plantAuditsBefore);

        mockMvc.perform(withAuth(post("/api/v1/plants"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","code":"PL-OK-%s","name":"Allowed Plant","location":"Loc"}
                                """.formatted(company1Id, localSuffix)))
                .andExpect(status().isCreated());
        assertThat(plantRepository.count()).isEqualTo(plantsBefore + 1);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.PLANT_CREATED).count()).isEqualTo(plantAuditsBefore + 1);

        // 2. Shifts: COMPANY creates & toggles -> 201/200; PLANT/AREA/other -> 403 without changes or AuditLog; PLANT can GET
        long shiftsBefore = shiftRepository.count();
        long shiftCreateAuditsBefore = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.SHIFT_CREATED).count();

        for (SessionContext denied : List.of(pltAuth, areAuth, otherAuth)) {
            mockMvc.perform(withAuth(post("/api/v1/shifts"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"companyId":"%s","code":"SH-DEN-%s","name":"Denied Shift","startTime":"06:00","endTime":"14:00"}
                                    """.formatted(company1Id, UUID.randomUUID().toString().substring(0, 6))))
                    .andExpect(status().isForbidden());
        }
        assertThat(shiftRepository.count()).isEqualTo(shiftsBefore);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.SHIFT_CREATED).count()).isEqualTo(shiftCreateAuditsBefore);

        MvcResult shiftRes = mockMvc.perform(withAuth(post("/api/v1/shifts"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","code":"SH-OK-%s","name":"Company Shift","startTime":"06:00","endTime":"14:00"}
                                """.formatted(company1Id, localSuffix)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID shiftId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(shiftRes.getResponse().getContentAsString(), "$.id"));

        // PLANT can still list shifts
        mockMvc.perform(get("/api/v1/shifts").session(pltAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(shiftId.toString())));

        long shiftStatusAuditsBefore = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.SHIFT_STATUS_UPDATED).count();
        for (SessionContext denied : List.of(pltAuth, areAuth, otherAuth)) {
            mockMvc.perform(withAuth(patch("/api/v1/shifts/" + shiftId + "/status"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":false}"))
                    .andExpect(status().isForbidden());
        }
        assertThat(shiftRepository.findById(shiftId).orElseThrow().isActive()).isTrue();
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.SHIFT_STATUS_UPDATED).count()).isEqualTo(shiftStatusAuditsBefore);

        mockMvc.perform(withAuth(patch("/api/v1/shifts/" + shiftId + "/status"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        assertThat(shiftRepository.findById(shiftId).orElseThrow().isActive()).isFalse();

        // 3. Unassigned Machine: create, capabilities, transfer-impact, first transfer require strict COMPANY
        long machinesBefore = machineRepository.count();
        for (SessionContext denied : List.of(pltAuth, areAuth, otherAuth)) {
            mockMvc.perform(withAuth(post("/api/v1/machines"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"companyId":"%s","code":"M-DEN-%s","name":"Denied","machineType":"CNC"}
                                    """.formatted(company1Id, UUID.randomUUID().toString().substring(0, 6))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/v1/machines/" + unassignedMachineId[0] + "/transfer-impact")
                            .param("targetWorkstationId", ws1Id.toString())
                            .session(denied.session()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(withAuth(put("/api/v1/machines/" + unassignedMachineId[0] + "/capabilities"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"capabilityCodes\":[\"CAP_TURNING\"]}"))
                    .andExpect(status().isForbidden());
        }
        assertThat(machineRepository.count()).isEqualTo(machinesBefore);
        assertThat(machineAssignmentRepository.findByMachineIdAndValidToIsNull(unassignedMachineId[0])).isEmpty();

        // Assigned machine keeps existing PLANT/AREA scope for capabilities
        mockMvc.perform(withAuth(put("/api/v1/machines/" + machine1Id + "/capabilities"), pltAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"capabilityCodes\":[\"CAP_TURNING\"]}"))
                .andExpect(status().isOk());

        // COMPANY can create unassigned machine, update its capabilities, and perform first transfer
        mockMvc.perform(withAuth(post("/api/v1/machines"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","code":"M-OK-%s","name":"Allowed","machineType":"CNC"}
                                """.formatted(company1Id, localSuffix)))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(put("/api/v1/machines/" + unassignedMachineId[0] + "/capabilities"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"capabilityCodes\":[\"CAP_TURNING\"]}"))
                .andExpect(status().isOk());

        MvcResult impactRes = mockMvc.perform(get("/api/v1/machines/" + unassignedMachineId[0] + "/transfer-impact")
                        .param("targetWorkstationId", freeWsId[0].toString())
                        .session(cmpAuth.session()))
                .andExpect(status().isOk())
                .andReturn();
        String impactDigest = com.jayway.jsonpath.JsonPath.read(impactRes.getResponse().getContentAsString(), "$.impactDigest");

        // PLANT/AREA still denied on POST transfer even with a valid digest from COMPANY
        for (SessionContext denied : List.of(pltAuth, areAuth, otherAuth)) {
            mockMvc.perform(withAuth(post("/api/v1/machines/" + unassignedMachineId[0] + "/transfer"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"targetWorkstationId":"%s","reason":"Unauthorized first assign","expectUnassigned":true,"expectedImpactDigest":"%s"}
                                    """.formatted(freeWsId[0], impactDigest)))
                    .andExpect(status().isForbidden());
        }
        assertThat(machineAssignmentRepository.findByMachineIdAndValidToIsNull(unassignedMachineId[0])).isEmpty();

        mockMvc.perform(withAuth(post("/api/v1/machines/" + unassignedMachineId[0] + "/transfer"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetWorkstationId":"%s","reason":"Company first assign","expectUnassigned":true,"expectedImpactDigest":"%s"}
                                """.formatted(freeWsId[0], impactDigest)))
                .andExpect(status().isOk());
        assertThat(machineAssignmentRepository.findByMachineIdAndValidToIsNull(unassignedMachineId[0])).isPresent();
    }

    private Permission ensurePermission(String code, String name, String module, Instant now) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), code, name, name, module, now)));
    }

    private Role ensureRole(String code, List<Permission> permissions, Instant now) {
        Role role = roleRepository.findByCode(code)
                .orElseGet(() -> roleRepository.save(new Role(
                        UUID.randomUUID(), code, code, code, now)));
        permissions.forEach(role::addPermission);
        return roleRepository.save(role);
    }

    private SessionContext login(String username) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return new SessionContext((MockHttpSession) result.getRequest().getSession(false), xsrfCookie);
    }

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder req, SessionContext auth) {
        return req.session(auth.session())
                .cookie(auth.xsrfCookie())
                .header("X-XSRF-TOKEN", auth.xsrfCookie().getValue());
    }
}
