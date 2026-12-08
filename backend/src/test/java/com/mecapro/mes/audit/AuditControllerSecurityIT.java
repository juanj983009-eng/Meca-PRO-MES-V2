package com.mecapro.mes.audit;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@DisplayName("Fase 11 — AuditController Security, Multi-Scope & Filter Isolation IT")
class AuditControllerSecurityIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private AuditService auditService;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private PlantRepository plantRepository;
    @Autowired
    private AreaRepository areaRepository;
    @Autowired
    private PermissionRepository permissionRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserScopeRepository userScopeRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mockMvc;
    private static final String TEST_PASSWORD = "TestAuditPassword123!";

    private Company company1;
    private Company company2;
    private Plant plant1;
    private Plant plant2;
    private Plant plant3;
    private User userCompanyAudit;
    private User userMultiPlantAudit;
    private User userAreaAudit;
    private User userNoAuditPerm;

    private UUID logCompanyGlobalId;
    private UUID logPlant1Id;
    private UUID logPlant2Id;
    private UUID logPlant3Id;
    private UUID logCompany2Id;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        company1 = companyRepository.save(new Company(
                UUID.randomUUID(), "AC1-" + suffix, "Audit Co 1 " + suffix, "TAX-AC1-" + suffix, true, now, now
        ));
        company2 = companyRepository.save(new Company(
                UUID.randomUUID(), "AC2-" + suffix, "Audit Co 2 " + suffix, "TAX-AC2-" + suffix, true, now, now
        ));

        plant1 = plantRepository.save(new Plant(
                UUID.randomUUID(), company1, "AP1-" + suffix, "Planta 1", "D", "L", PlantStatus.ACTIVA, now, now
        ));
        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company1, "AP2-" + suffix, "Planta 2", "D", "L", PlantStatus.ACTIVA, now, now
        ));
        plant3 = plantRepository.save(new Plant(
                UUID.randomUUID(), company1, "AP3-" + suffix, "Planta 3", "D", "L", PlantStatus.ACTIVA, now, now
        ));
        Area area1 = areaRepository.save(new Area(
                UUID.randomUUID(), plant1, "AA1-" + suffix, "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        Permission pAuditVer = permissionRepository.findByCode("AUDITORIA_VER")
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), "AUDITORIA_VER", "Ver Auditoría", "AUDIT", "Consultar auditoría", now
                )));
        Permission pOther = permissionRepository.findByCode("PLANTA_VER")
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), "PLANTA_VER", "Ver Plantas", "ORG", "Ver plantas", now
                )));

        Role roleAudit = new Role(
                UUID.randomUUID(), "AUD_ROLE_" + suffix, "Audit Role", "Desc", now
        );
        roleAudit.addPermission(pAuditVer);
        roleAudit = roleRepository.save(roleAudit);

        Role roleNoAudit = new Role(
                UUID.randomUUID(), "NO_AUD_" + suffix, "No Audit Role", "Desc", now
        );
        roleNoAudit.addPermission(pOther);
        roleNoAudit = roleRepository.save(roleNoAudit);

        userCompanyAudit = createUser("aud.comp." + suffix, company1, roleAudit, now);
        userScopeRepository.save(UserScope.ofCompany(userCompanyAudit, company1, now));

        userMultiPlantAudit = createUser("aud.multi." + suffix, company1, roleAudit, now);
        userScopeRepository.save(UserScope.ofPlant(userMultiPlantAudit, plant1, now));
        userScopeRepository.save(UserScope.ofPlant(userMultiPlantAudit, plant2, now));

        userAreaAudit = createUser("aud.area." + suffix, company1, roleAudit, now);
        userScopeRepository.save(UserScope.ofArea(userAreaAudit, area1, now));

        userNoAuditPerm = createUser("aud.none." + suffix, company1, roleNoAudit, now);
        userScopeRepository.save(UserScope.ofCompany(userNoAuditPerm, company1, now));

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            logCompanyGlobalId = auditService.record(
                    company1.getId(),
                    null,
                    userCompanyAudit.getId(),
                    userCompanyAudit.getUsername(),
                    AuditAction.USER_CREATED,
                    "User",
                    UUID.randomUUID(),
                    AuditMetadata.forUserCreated("nuevo.usuario", List.of("CALIDAD"))
            ).getId();

            logPlant1Id = auditService.record(
                    company1.getId(),
                    plant1.getId(),
                    userCompanyAudit.getId(),
                    userCompanyAudit.getUsername(),
                    AuditAction.MACHINE_TRANSFERRED,
                    "Machine",
                    UUID.randomUUID(),
                    AuditMetadata.forMachineTransfer(UUID.randomUUID(), "MC-P1", "EST-1", "EST-2")
            ).getId();

            logPlant2Id = auditService.record(
                    company1.getId(),
                    plant2.getId(),
                    userCompanyAudit.getId(),
                    userCompanyAudit.getUsername(),
                    AuditAction.DEVICE_PROVISIONED,
                    "Device",
                    UUID.randomUUID(),
                    AuditMetadata.forDeviceCredential("TAB-P2")
            ).getId();

            logPlant3Id = auditService.record(
                    company1.getId(),
                    plant3.getId(),
                    userCompanyAudit.getId(),
                    userCompanyAudit.getUsername(),
                    AuditAction.PLANT_CREATED,
                    "Plant",
                    plant3.getId(),
                    AuditMetadata.forResourceCode(plant3.getCode())
            ).getId();

            logCompany2Id = auditService.record(
                    company2.getId(),
                    null,
                    null,
                    "other.admin",
                    AuditAction.USER_CREATED,
                    "User",
                    UUID.randomUUID(),
                    AuditMetadata.forUserCreated("otro.usuario", List.of("OPERARIO"))
            ).getId();
        });
    }

    @Test
    @DisplayName("401 without session and 403 without AUDITORIA_VER")
    void authenticationAndPermissionChecks() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs"))
                .andExpect(status().isUnauthorized());

        MockHttpSession noPermSession = login(userNoAuditPerm.getUsername());
        mockMvc.perform(get("/api/v1/audit-logs").session(noPermSession))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("COMPANY scope sees all company logs including plant_id IS NULL, never other company")
    void companyScopeSeesAllCompanyLogsIncludingNullPlant() throws Exception {
        MockHttpSession session = login(userCompanyAudit.getUsername());
        mockMvc.perform(get("/api/v1/audit-logs").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(
                        logCompanyGlobalId.toString(),
                        logPlant1Id.toString(),
                        logPlant2Id.toString(),
                        logPlant3Id.toString()
                )))
                .andExpect(content().string(not(containsString(logCompany2Id.toString()))))
                .andExpect(content().string(not(containsString("reason"))))
                .andExpect(content().string(not(containsString("passwordHash"))));

        // Cross-company filter rejected with 403
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("companyId", company2.getId().toString())
                        .session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Multi-PLANT scope sees union of plant1+plant2, excludes plant_id IS NULL and plant3, and AREA sees empty/restricted")
    void multiPlantScopeUnionAndNullPlantExclusion() throws Exception {
        MockHttpSession multiSession = login(userMultiPlantAudit.getUsername());
        mockMvc.perform(get("/api/v1/audit-logs").session(multiSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(
                        logPlant1Id.toString(),
                        logPlant2Id.toString()
                )));

        // Querying out-of-scope plant3 -> 403 (cannot widen scope via filter)
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("plantId", plant3.getId().toString())
                        .session(multiSession))
                .andExpect(status().isForbidden());

        // Filtering within authorized plants narrows results cleanly
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("plantId", plant1.getId().toString())
                        .param("action", "MACHINE_TRANSFERRED")
                        .param("entityType", "Machine")
                        .param("from", Instant.now().minus(1, ChronoUnit.HOURS).toString())
                        .param("to", Instant.now().plus(1, ChronoUnit.HOURS).toString())
                        .session(multiSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(logPlant1Id.toString()));

        // Limit bounds enforced (0 or > 200 -> 400 Bad Request; limit=1 returns at most 1)
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("limit", "1")
                        .session(multiSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("limit", "201")
                        .session(multiSession))
                .andExpect(status().isBadRequest());

        // AREA scope user consistently receives 403 whether companyId is omitted or explicit
        MockHttpSession areaSession = login(userAreaAudit.getUsername());
        mockMvc.perform(get("/api/v1/audit-logs").session(areaSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("companyId", company1.getId().toString())
                        .session(areaSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("plantId", plant1.getId().toString())
                        .session(areaSession))
                .andExpect(status().isForbidden());
    }

    private User createUser(String username, Company company, Role role, Instant now) {
        User u = new User(
                UUID.randomUUID(),
                company,
                null,
                username,
                passwordEncoder.encode(TEST_PASSWORD),
                UserStatus.ACTIVE,
                now,
                now
        );
        u.addRole(role);
        return userRepository.save(u);
    }

    private MockHttpSession login(String username) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
