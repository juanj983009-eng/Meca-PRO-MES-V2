package com.mecapro.mes.maintenance.api;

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
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 10 — Maintenance Controller Security, RBAC, Scopes & IDOR IT")
class MaintenanceControllerSecurityIT extends PostgresContainerBase {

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

    private Company company1;
    private Company company2;
    private Plant plant1;
    private Plant plant2;
    private Area area1;
    private Area area2;
    private UUID machine1Id;
    private UUID machine2Id;
    private Worker techWorker;

    private User userLeadCompany;
    private User userLeadPlant1;
    private User userTechPlant1;
    private User userOperarioArea1;
    private User userAdminCompany;
    private User userOtherCompany;

    private UUID reportPlant1Id;
    private UUID reportPlant2Id;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company1 = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP1-" + suffix, "Company 1 " + suffix, "TAX1-" + suffix, true, now, now
        ));
        company2 = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP2-" + suffix, "Company 2 " + suffix, "TAX2-" + suffix, true, now, now
        ));

        plant1 = plantRepository.save(new Plant(
                UUID.randomUUID(), company1, "PL1-" + suffix, "Planta 1", "Desc", "Loc", PlantStatus.ACTIVA, now, now
        ));
        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company1, "PL2-" + suffix, "Planta 2", "Desc", "Loc", PlantStatus.ACTIVA, now, now
        ));

        area1 = areaRepository.save(new Area(
                UUID.randomUUID(), plant1, "AR1-" + suffix, "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));
        area2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "AR2-" + suffix, "Area 2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        UUID ws1Id = UUID.randomUUID();
        UUID ws2Id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Puesto 1', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                ws1Id, area1.getId(), "WS1-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Puesto 2', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                ws2Id, area2.getId(), "WS2-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        machine1Id = UUID.randomUUID();
        machine2Id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, 'CNC P1', 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machine1Id, company1.getId(), "MC1-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, 'CNC P2', 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machine2Id, company1.getId(), "MC2-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        techWorker = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "WOR-" + suffix, "Pedro", "Tecnico", "DNI-" + suffix, true, now, now
        ));

        Permission pVer = getOrCreatePermission("MANTENIMIENTO_VER", "Ver Mantenimiento");
        Permission pRep = getOrCreatePermission("MANTENIMIENTO_REPORTAR", "Reportar Falla");
        Permission pAsg = getOrCreatePermission("MANTENIMIENTO_ASIGNAR", "Asignar Falla");
        Permission pInt = getOrCreatePermission("MANTENIMIENTO_INTERVENIR", "Intervenir Falla");
        Permission pCer = getOrCreatePermission("MANTENIMIENTO_CERRAR", "Cerrar Falla");
        Permission pLib = getOrCreatePermission("MANTENIMIENTO_LIBERAR", "Liberar Máquina");

        Role roleLead = createRole("MNT_LEAD_" + suffix, pVer, pRep, pAsg, pInt, pCer, pLib);
        Role roleTech = createRole("MNT_TECH_" + suffix, pVer, pRep, pInt, pCer);
        Role roleOper = createRole("MNT_OPER_" + suffix, pVer, pRep);
        Role roleAdmin = createRole("MNT_ADMIN_" + suffix, pVer, pRep);

        userLeadCompany = createUser("mnt.lead." + suffix, company1, techWorker, roleLead);
        userScopeRepository.save(UserScope.ofCompany(userLeadCompany, company1, now));

        userLeadPlant1 = createUser("mnt.lead.p1." + suffix, company1, techWorker, roleLead);
        userScopeRepository.save(UserScope.ofPlant(userLeadPlant1, plant1, now));

        userTechPlant1 = createUser("mnt.tech.p1." + suffix, company1, techWorker, roleTech);
        userScopeRepository.save(UserScope.ofPlant(userTechPlant1, plant1, now));

        userOperarioArea1 = createUser("mnt.oper.a1." + suffix, company1, techWorker, roleOper);
        userScopeRepository.save(UserScope.ofArea(userOperarioArea1, area1, now));

        userAdminCompany = createUser("mnt.admin." + suffix, company1, techWorker, roleAdmin);
        userScopeRepository.save(UserScope.ofCompany(userAdminCompany, company1, now));

        userOtherCompany = createUser("mnt.other." + suffix, company2, null, roleLead);
        userScopeRepository.save(UserScope.ofCompany(userOtherCompany, company2, now));

        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machine1Id, ws1Id, Timestamp.from(now.minusSeconds(3600)), userLeadCompany.getId(), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machine2Id, ws2Id, Timestamp.from(now.minusSeconds(3600)), userLeadCompany.getId(), Timestamp.from(now)
        );

        reportPlant1Id = UUID.randomUUID();
        reportPlant2Id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.maintenance_failure_reports (id, company_id, plant_id, area_id, workstation_id, machine_id, code, symptom_description, category, severity, status, requires_machine_blocking, reported_at, reported_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'Falla en Planta 1', 'MECANICA', 'HIGH', 'RESOLVED', true, ?, ?, ?, ?, 0)",
                reportPlant1Id, company1.getId(), plant1.getId(), area1.getId(), ws1Id, machine1Id, "FALLA-P1-" + suffix, Timestamp.from(now), userLeadCompany.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.maintenance_failure_reports (id, company_id, plant_id, area_id, workstation_id, machine_id, code, symptom_description, category, severity, status, requires_machine_blocking, reported_at, reported_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'Falla en Planta 2', 'ELECTRICA', 'HIGH', 'RESOLVED', true, ?, ?, ?, ?, 0)",
                reportPlant2Id, company1.getId(), plant2.getId(), area2.getId(), ws2Id, machine2Id, "FALLA-P2-" + suffix, Timestamp.from(now), userLeadCompany.getId(), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("401 Unauthorized: Anonymous requests to maintenance endpoints are rejected")
    void unauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/maintenance/failure-reports"))
                .andExpect(status().isUnauthorized());

        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        mockMvc.perform(post("/api/v1/maintenance/failure-reports")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("403 Forbidden: Missing CSRF token is rejected on POST")
    void missingCsrfReturns403() throws Exception {
        SessionHolder session = login(userLeadCompany.getUsername());
        mockMvc.perform(post("/api/v1/maintenance/failure-reports")
                        .session(session.session())
                        .cookie(session.sessionCookie())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("MNT-INV-005 & MCPD-MNT-001: Technician, Operario and Admin without MANTENIMIENTO_LIBERAR get 403 on release")
    void rbacSeparationPreventsUnauthorizedReleaseAndAssign() throws Exception {
        String releaseJson = "{\"verificationNotes\":\"Verificación de seguridad completa y pruebas en vacío\"}";
        String assignJson = "{\"technicianWorkerId\":\"" + techWorker.getId() + "\"}";

        SessionHolder techSession = login(userTechPlant1.getUsername());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id + "/release", releaseJson, techSession)
                .andExpect(status().isForbidden());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id + "/assign", assignJson, techSession)
                .andExpect(status().isForbidden());

        SessionHolder adminSession = login(userAdminCompany.getUsername());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id + "/release", releaseJson, adminSession)
                .andExpect(status().isForbidden());

        SessionHolder operSession = login(userOperarioArea1.getUsername());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id + "/interventions",
                "{\"technicianWorkerId\":\"" + techWorker.getId() + "\"}", operSession)
                .andExpect(status().isForbidden());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id + "/close", "{}", operSession)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Scope isolation: PLANT, AREA and cross-company users cannot access or mutate out-of-scope reports")
    void scopeIsolationAndIdorProtection() throws Exception {
        SessionHolder plant1Session = login(userLeadPlant1.getUsername());
        // List only returns Plant 1 report, not Plant 2
        getWithAuth("/api/v1/maintenance/failure-reports", plant1Session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(reportPlant1Id.toString()));

        // Direct IDOR on Plant 2 report -> 403
        getWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant2Id, plant1Session)
                .andExpect(status().isForbidden());
        postWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant2Id + "/release",
                "{\"verificationNotes\":\"Intento cruzado entre plantas\"}", plant1Session)
                .andExpect(status().isForbidden());

        // Report failure on Plant 2 machine from Plant 1 user -> 403
        postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machine2Id + "\",\"symptomDescription\":\"Fuga\",\"category\":\"MECANICA\",\"severity\":\"HIGH\"}",
                plant1Session)
                .andExpect(status().isForbidden());

        // AREA scope user cannot access Plant 2 / Area 2
        SessionHolder area1Session = login(userOperarioArea1.getUsername());
        getWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant2Id, area1Session)
                .andExpect(status().isForbidden());
        getWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id, area1Session)
                .andExpect(status().isOk());

        // Other company user cannot access Company 1 report -> 403
        SessionHolder otherCompSession = login(userOtherCompany.getUsername());
        getWithAuth("/api/v1/maintenance/failure-reports/" + reportPlant1Id, otherCompSession)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Maintenance technicians selector & linked worker display labels: COMPANY/PLANT/AREA, historical inactive, no PII, cross-scope/company 403")
    void techniciansSelector_andLinkedWorkerDisplays_respectScopeAndExcludeDocumentNumber() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        Permission pInt = getOrCreatePermission("MANTENIMIENTO_INTERVENIR", "Intervenir");
        Permission pVer = getOrCreatePermission("MANTENIMIENTO_VER", "Ver");
        Role techInterveneRole = createRole("MNT_INT_SEL_" + sfx, pVer, pInt);
        Role basicViewRole = createRole("MNT_PAY_OP_" + sfx, pVer);

        Worker companyTech = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-CMP-TECH-" + sfx, "Marcos", "Corporativo",
                "DOC-CMP-111-" + sfx, true, now, now));
        User uCmpTech = createUser("cmp.tech." + sfx, company1, companyTech, techInterveneRole);
        userScopeRepository.save(UserScope.ofCompany(uCmpTech, company1, now));

        Worker p1Tech = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-P1-TECH-" + sfx, "Lucia", "PlantaUno",
                "DOC-P1-222-" + sfx, true, now, now));
        User uP1Tech = createUser("p1.tech." + sfx, company1, p1Tech, techInterveneRole);
        userScopeRepository.save(UserScope.ofPlant(uP1Tech, plant1, now));

        Worker p2Tech = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-P2-TECH-" + sfx, "Pedro", "PlantaDos",
                "DOC-P2-333-" + sfx, true, now, now));
        User uP2Tech = createUser("p2.tech." + sfx, company1, p2Tech, techInterveneRole);
        userScopeRepository.save(UserScope.ofPlant(uP2Tech, plant2, now));

        Worker inactiveHist = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-HIST-OLD-" + sfx, "Julio", "Historico",
                "DOC-HIST-444-" + sfx, false, now, now));

        Worker payrollOp = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-PAY-OP-" + sfx, "Ana", "Operaria",
                "DOC-PAY-555-" + sfx, true, now, now));
        User uPayOp = createUser("pay.op." + sfx, company1, payrollOp, basicViewRole);
        userScopeRepository.save(UserScope.ofArea(uPayOp, area1, now));

        Worker c2Tech = workerRepository.save(new Worker(
                UUID.randomUUID(), company2, "W-C2-TECH-" + sfx, "Carlos", "EmpresaDos",
                "DOC-C2-666-" + sfx, true, now, now));
        User uC2Tech = createUser("c2.tech." + sfx, company2, c2Tech, techInterveneRole);
        userScopeRepository.save(UserScope.ofCompany(uC2Tech, company2, now));

        Area area1b = areaRepository.save(new Area(
                UUID.randomUUID(), plant1, "AR-1B-" + sfx, "Area 1B", AreaType.CALIDAD, AreaStatus.ACTIVA, now, now));
        Worker areaATech = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-ARE-A-" + sfx, "Elena", "AreaA",
                "DOC-ARA-777-" + sfx, true, now, now));
        User uAreaATech = createUser("area.a.tech." + sfx, company1, areaATech, techInterveneRole);
        userScopeRepository.save(UserScope.ofArea(uAreaATech, area1, now));

        Worker areaBTech = workerRepository.save(new Worker(
                UUID.randomUUID(), company1, "W-ARE-B-" + sfx, "Diego", "AreaB",
                "DOC-ARB-888-" + sfx, true, now, now));
        User uAreaBTech = createUser("area.b.tech." + sfx, company1, areaBTech, techInterveneRole);
        userScopeRepository.save(UserScope.ofArea(uAreaBTech, area1b, now));

        // Historical closed report & intervention in plant1/area1 linked to inactive worker
        UUID histReportId = UUID.randomUUID();
        UUID histIntId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO app.maintenance_failure_reports (
                    id, company_id, plant_id, area_id, workstation_id, machine_id,
                    code, symptom_description, category, severity, status, requires_machine_blocking,
                    reported_at, reported_by_user_id, reported_by_worker_id,
                    assigned_to_worker_id, assigned_at, assigned_by_user_id,
                    resolved_at, resolved_by_user_id, closed_at, closed_by_user_id, version
                ) VALUES (?, ?, ?, ?, NULL, ?, ?, 'Histórico', 'MECANICA', 'LOW', 'CLOSED', false,
                          ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
                """,
                histReportId, company1.getId(), plant1.getId(), area1.getId(), machine1Id,
                "FR-HIST-" + sfx, Timestamp.from(now), userLeadPlant1.getId(), inactiveHist.getId(),
                inactiveHist.getId(), Timestamp.from(now), userLeadPlant1.getId(),
                Timestamp.from(now), userLeadPlant1.getId(), Timestamp.from(now), userLeadPlant1.getId());
        jdbcTemplate.update("""
                INSERT INTO app.maintenance_interventions (
                    id, failure_report_id, machine_id, technician_worker_id, technician_user_id,
                    started_at, ended_at, diagnosis, actions_performed, result
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'Desgaste', 'Cambio', 'SUCCESSFUL')
                """,
                histIntId, histReportId, machine1Id, inactiveHist.getId(), userLeadPlant1.getId(),
                Timestamp.from(now), Timestamp.from(now));

        SessionHolder plant1Session = login(userLeadPlant1.getUsername());
        SessionHolder area1Session = login(userOperarioArea1.getUsername());

        // 1. PLANT and AREA see COMPANY + Plant1 + AreaA technicians for area1 report, without AreaB, payroll, Plant2, inactive, Company2, or documentNumber
        for (SessionHolder actor : new SessionHolder[]{plant1Session, area1Session}) {
            String body = getWithAuth(
                    "/api/v1/maintenance/technicians?plantId=" + plant1.getId() + "&areaId=" + area1.getId(),
                    actor)
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body)
                    .contains("W-CMP-TECH-" + sfx)
                    .contains("W-P1-TECH-" + sfx)
                    .contains("W-ARE-A-" + sfx)
                    .doesNotContain("W-ARE-B-" + sfx)
                    .doesNotContain("W-P2-TECH-" + sfx)
                    .doesNotContain("W-HIST-OLD-" + sfx)
                    .doesNotContain("W-PAY-OP-" + sfx)
                    .doesNotContain("W-C2-TECH-" + sfx)
                    .doesNotContain("documentNumber")
                    .doesNotContain("DOC-CMP-111-" + sfx)
                    .doesNotContain("DOC-P1-222-" + sfx);
        }

        // 1b. PLANT actor querying Area B report gets AreaB (not AreaA) + Plant1 + COMPANY
        String areaBBody = getWithAuth(
                "/api/v1/maintenance/technicians?plantId=" + plant1.getId() + "&areaId=" + area1b.getId(),
                plant1Session)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(areaBBody)
                .contains("W-CMP-TECH-" + sfx)
                .contains("W-P1-TECH-" + sfx)
                .contains("W-ARE-B-" + sfx)
                .doesNotContain("W-ARE-A-" + sfx);

        // 2. Out-of-scope and cross-company -> 403
        getWithAuth("/api/v1/maintenance/technicians?plantId=" + plant2.getId(), plant1Session)
                .andExpect(status().isForbidden());
        getWithAuth("/api/v1/maintenance/technicians?companyId=" + company2.getId(), plant1Session)
                .andExpect(status().isForbidden());
        getWithAuth("/api/v1/maintenance/technicians?plantId=" + plant2.getId() + "&areaId=" + area2.getId(), area1Session)
                .andExpect(status().isForbidden());

        // 3. Assigning COMPANY technician from PLANT works and returns display label without documentNumber
        String assignReportBody = postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machine1Id + "\",\"symptomDescription\":\"Falla asignable\",\"category\":\"MECANICA\",\"severity\":\"MEDIUM\",\"requiresMachineBlocking\":false}",
                plant1Session)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String assignReportId = com.jayway.jsonpath.JsonPath.read(assignReportBody, "$.id");
        String assignBody = postWithAuth("/api/v1/maintenance/failure-reports/" + assignReportId + "/assign",
                "{\"technicianWorkerId\":\"" + companyTech.getId() + "\"}", plant1Session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedToWorkerDisplay").value("W-CMP-TECH-" + sfx + " — Marcos Corporativo"))
                .andReturn().getResponse().getContentAsString();
        assertThat(assignBody).doesNotContain("DOC-CMP-111-" + sfx).doesNotContain("documentNumber");

        // 4. Historical/inactive worker displays resolve on detail & history without documentNumber
        String detailBody = getWithAuth("/api/v1/maintenance/failure-reports/" + histReportId, area1Session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.report.reportedByWorkerDisplay").value("W-HIST-OLD-" + sfx + " — Julio Historico"))
                .andExpect(jsonPath("$.report.assignedToWorkerDisplay").value("W-HIST-OLD-" + sfx + " — Julio Historico"))
                .andExpect(jsonPath("$.interventions[0].technicianWorkerDisplay").value("W-HIST-OLD-" + sfx + " — Julio Historico"))
                .andReturn().getResponse().getContentAsString();
        assertThat(detailBody).doesNotContain("DOC-HIST-444-" + sfx).doesNotContain("documentNumber");

        String historyBody = getWithAuth("/api/v1/maintenance/machines/" + machine1Id + "/history", plant1Session)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(historyBody)
                .contains("W-HIST-OLD-" + sfx + " — Julio Historico")
                .doesNotContain("DOC-HIST-444-" + sfx);

        // 5. Existing assignTechnician validation preserved: active worker without MANTENIMIENTO_INTERVENIR still accepted on a fresh report
        String freshReportBody = postWithAuth("/api/v1/maintenance/failure-reports",
                "{\"machineId\":\"" + machine1Id + "\",\"symptomDescription\":\"Falla menor\",\"category\":\"MECANICA\",\"severity\":\"LOW\",\"requiresMachineBlocking\":false}",
                plant1Session)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String freshReportId = com.jayway.jsonpath.JsonPath.read(freshReportBody, "$.id");
        postWithAuth("/api/v1/maintenance/failure-reports/" + freshReportId + "/assign",
                "{\"technicianWorkerId\":\"" + payrollOp.getId() + "\"}", plant1Session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedToWorkerDisplay").value("W-PAY-OP-" + sfx + " — Ana Operaria"));
    }

    private Permission getOrCreatePermission(String code, String description) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(
                        new Permission(UUID.randomUUID(), code, description, null, "MANTENIMIENTO", Instant.now())
                ));
    }

    private Role createRole(String code, Permission... perms) {
        Role role = new Role(UUID.randomUUID(), code, code, null, Instant.now());
        for (Permission p : perms) {
            role.addPermission(p);
        }
        return roleRepository.save(role);
    }

    private User createUser(String username, Company company, Worker worker, Role role) {
        Instant now = Instant.now();
        User user = new User(
                UUID.randomUUID(), company, worker, username,
                passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now
        );
        user.addRole(role);
        return userRepository.save(user);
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
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie, xsrfCookie);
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
