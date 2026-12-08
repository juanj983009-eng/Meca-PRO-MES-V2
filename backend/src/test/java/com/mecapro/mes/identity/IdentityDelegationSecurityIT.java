package com.mecapro.mes.identity;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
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
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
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
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 11 — Identity Delegation, Anti-Self-Escalation & Resource Scope Hardening IT")
class IdentityDelegationSecurityIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private PlantRepository plantRepository;
    @Autowired
    private AreaRepository areaRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PermissionRepository permissionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private WorkerRepository workerRepository;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoSpyBean
    private AuditService auditService;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mockMvc;

    private UUID company1Id;
    private UUID company2Id;
    private UUID plant1Id;
    private UUID plant2Id;
    private UUID area1Id;
    private UUID area2Id;
    private UUID companyAdminId;
    private UUID targetUserId;
    private UUID company2DeviceId;

    private String companyAdminUsername;
    private String plantAdminUsername;
    private String targetUsername;
    private String company2UserUsername;
    private String company2WorkerCode;

    private record SessionContext(MockHttpSession session, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        companyAdminUsername = "cadmin." + suffix;
        plantAdminUsername = "padmin." + suffix;
        targetUsername = "target." + suffix;
        company2UserUsername = "c2user." + suffix;
        company2WorkerCode = "W-C2-" + suffix;

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            Instant now = Instant.now();

            Company c1 = companyRepository.save(new Company(
                    UUID.randomUUID(), "C1-" + suffix, "Company 1 " + suffix, null, true, now, now));
            Company c2 = companyRepository.save(new Company(
                    UUID.randomUUID(), "C2-" + suffix, "Company 2 " + suffix, null, true, now, now));
            company1Id = c1.getId();
            company2Id = c2.getId();

            Plant p1 = plantRepository.save(new Plant(
                    UUID.randomUUID(), c1, "P1-" + suffix, "Plant 1", null, null, PlantStatus.ACTIVA, now, now));
            Plant p2 = plantRepository.save(new Plant(
                    UUID.randomUUID(), c1, "P2-" + suffix, "Plant 2", null, null, PlantStatus.ACTIVA, now, now));
            plant1Id = p1.getId();
            plant2Id = p2.getId();

            Area a1 = areaRepository.save(new Area(
                    UUID.randomUUID(), p1, "A1-" + suffix, "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
            Area a2 = areaRepository.save(new Area(
                    UUID.randomUUID(), p2, "A2-" + suffix, "Area 2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
            area1Id = a1.getId();
            area2Id = a2.getId();

            Permission pUserVer = ensurePermission("USUARIO_VER", "Ver usuarios", "IDENTITY", now);
            Permission pUserGest = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", now);
            Permission pScopeAdmin = ensurePermission("SCOPE_ADMINISTRAR", "Administrar scopes", "IDENTITY", now);
            Permission pMaqGest = ensurePermission("MAQUINA_GESTIONAR", "Gestionar máquinas", "RESOURCES", now);
            Permission pDispGest = ensurePermission("DISPOSITIVO_GESTIONAR", "Gestionar dispositivos", "RESOURCES", now);
            Permission pPlantaGest = ensurePermission("PLANTA_GESTIONAR", "Gestionar plantas", "ORG", now);

            Role adminRole = roleRepository.findByCode("ADMINISTRADOR")
                    .orElseGet(() -> roleRepository.save(new Role(
                            UUID.randomUUID(), "ADMINISTRADOR", "Administrador", "Admin", now)));
            adminRole.addPermission(pUserVer);
            adminRole.addPermission(pUserGest);
            adminRole.addPermission(pScopeAdmin);
            adminRole.addPermission(pMaqGest);
            adminRole.addPermission(pDispGest);
            adminRole.addPermission(pPlantaGest);
            roleRepository.save(adminRole);

            Role plantDelegateRole = ensureRoleWithPermissions(
                    "DELEGADO_PLANTA_" + suffix,
                    "Delegado Planta",
                    List.of(pUserVer, pUserGest, pScopeAdmin),
                    now
            );
            ensureRoleWithPermissions("CALIDAD", "Calidad", List.of(), now);
            ensureRoleWithPermissions("MANTENIMIENTO_RESPONSABLE", "Mantenimiento Responsable", List.of(), now);
            ensureRoleWithPermissions("OPERARIO", "Operario", List.of(), now);

            User cAdmin = new User(
                    UUID.randomUUID(), c1, null, companyAdminUsername,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            cAdmin.addRole(adminRole);
            cAdmin.addScope(UserScope.ofCompany(cAdmin, c1, now));
            companyAdminId = userRepository.save(cAdmin).getId();

            User pAdmin = new User(
                    UUID.randomUUID(), c1, null, plantAdminUsername,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            pAdmin.addRole(plantDelegateRole);
            pAdmin.addScope(UserScope.ofPlant(pAdmin, p1, now));
            userRepository.save(pAdmin);

            User target = new User(
                    UUID.randomUUID(), c1, null, targetUsername,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            target.addScope(UserScope.ofPlant(target, p1, now));
            targetUserId = userRepository.save(target).getId();

            Worker c2Worker = workerRepository.save(new Worker(
                    UUID.randomUUID(), c2, company2WorkerCode, "Other", "Worker", "DOC-" + suffix, true, now, now));
            User c2User = new User(
                    UUID.randomUUID(), c2, c2Worker, company2UserUsername,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            c2User.addScope(UserScope.ofCompany(c2User, c2, now));
            userRepository.save(c2User);

            Device c2Device = deviceRepository.save(new Device(
                    UUID.randomUUID(), c2, "DEV-C2-" + suffix, "Device C2", DeviceType.TABLET,
                    DeviceStatus.ACTIVE, null, null, now, now));
            company2DeviceId = c2Device.getId();
        });
    }

    @Test
    @DisplayName("Self-modification of roles, scopes, and status is blocked with 403")
    void selfModificationBlocked() throws Exception {
        SessionContext auth = login(companyAdminUsername, "Secret123!");

        mockMvc.perform(withAuth(put("/api/v1/users/" + companyAdminId + "/roles"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["OPERARIO"]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(post("/api/v1/users/" + companyAdminId + "/scopes"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"COMPANY","companyId":"%s"}]}
                                """.formatted(company1Id)))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(patch("/api/v1/users/" + companyAdminId + "/status"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PLANT admin cannot grant COMPANY scope, other plant scope, or ADMINISTRADOR role, but can manage own plant")
    void plantAdminContainmentAndNoPrivilegeEscalation() throws Exception {
        SessionContext plantAuth = login(plantAdminUsername, "Secret123!");

        // Cannot grant COMPANY scope
        mockMvc.perform(withAuth(post("/api/v1/users/" + targetUserId + "/scopes"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"COMPANY","companyId":"%s"}]}
                                """.formatted(company1Id)))
                .andExpect(status().isForbidden());

        // Cannot grant scope of another plant (plant2)
        mockMvc.perform(withAuth(post("/api/v1/users/" + targetUserId + "/scopes"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(plant2Id)))
                .andExpect(status().isForbidden());

        // Cannot grant area scope belonging to another plant (area2 in plant2)
        mockMvc.perform(withAuth(post("/api/v1/users/" + targetUserId + "/scopes"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"AREA","areaId":"%s"}]}
                                """.formatted(area2Id)))
                .andExpect(status().isForbidden());

        // Cannot assign ADMINISTRADOR role via PUT /roles or POST /users
        mockMvc.perform(withAuth(put("/api/v1/users/" + targetUserId + "/roles"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["ADMINISTRADOR"]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"esc.%s",
                                  "password":"Password123!",
                                  "roleCodes":["ADMINISTRADOR"]
                                }
                                """.formatted(company1Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());

        // Cannot manage a user who has COMPANY scope (companyAdminId)
        mockMvc.perform(withAuth(patch("/api/v1/users/" + companyAdminId + "/status"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isForbidden());

        // CAN assign OPERARIO role, AREA scope in plant1, and update status for targetUserId in plant1
        mockMvc.perform(withAuth(put("/api/v1/users/" + targetUserId + "/roles"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["OPERARIO"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("OPERARIO")));

        mockMvc.perform(withAuth(post("/api/v1/users/" + targetUserId + "/scopes"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"AREA","areaId":"%s"}]}
                                """.formatted(area1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopes[0].areaId").value(area1Id.toString()));

        mockMvc.perform(withAuth(patch("/api/v1/users/" + targetUserId + "/status"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    @DisplayName("Cross-company isolation on users, workers, machines, devices, and plants")
    void crossCompanyIsolationAndHardening() throws Exception {
        SessionContext auth = login(companyAdminUsername, "Secret123!");

        // listUsers must not leak company2 user
        mockMvc.perform(get("/api/v1/users").session(auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(targetUsername)))
                .andExpect(jsonPath("$[*].username", not(hasItem(company2UserUsername))));

        // createUser for company2 -> 403
        mockMvc.perform(withAuth(post("/api/v1/users"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"cross.%s",
                                  "password":"Password123!"
                                }
                                """.formatted(company2Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());

        // listWorkers must not leak company2 worker
        mockMvc.perform(get("/api/v1/workers").session(auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(company2WorkerCode))));

        // createWorker for company2 -> 403
        mockMvc.perform(withAuth(post("/api/v1/workers"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "employeeCode":"W-X-%s",
                                  "firstName":"Cross",
                                  "lastName":"Worker"
                                }
                                """.formatted(company2Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());

        // createMachine for company2 -> 403
        mockMvc.perform(withAuth(post("/api/v1/machines"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "code":"M-X-%s",
                                  "name":"Cross Machine",
                                  "machineType":"CNC"
                                }
                                """.formatted(company2Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());

        // createDevice for company2 -> 403, and token operations on company2 device -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "code":"D-X-%s",
                                  "name":"Cross Device",
                                  "deviceType":"TABLET"
                                }
                                """.formatted(company2Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(post("/api/v1/devices/" + company2DeviceId + "/provision"), auth))
                .andExpect(status().isForbidden());

        // createPlant for company2 -> 403
        mockMvc.perform(withAuth(post("/api/v1/plants"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "code":"P-X-%s",
                                  "name":"Cross Plant"
                                }
                                """.formatted(company2Id, UUID.randomUUID().toString().substring(0, 6))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/roles is read-only and admin assigning CALIDAD/MANTENIMIENTO_RESPONSABLE still gets 403 on release endpoints")
    void separationOfDutiesAndAuditWithoutSecrets() throws Exception {
        SessionContext auth = login(companyAdminUsername, "Secret123!");

        mockMvc.perform(get("/api/v1/roles").session(auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("ADMINISTRADOR")));

        mockMvc.perform(withAuth(put("/api/v1/users/" + targetUserId + "/roles"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["CALIDAD","MANTENIMIENTO_RESPONSABLE"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("CALIDAD")))
                .andExpect(jsonPath("$.roles", hasItem("MANTENIMIENTO_RESPONSABLE")));

        // Audit record exists for USER_ROLES_UPDATED without secrets
        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id).stream()
                .filter(l -> l.getAction() == AuditAction.USER_ROLES_UPDATED)
                .toList();
        assertThat(logs).isNotEmpty();
        assertThat(logs.get(0).getMetadataJson().toString()).doesNotContain("Secret123", "password", "token");

        // Admin still lacks CALIDAD_LIBERAR and MANTENIMIENTO_LIBERAR
        mockMvc.perform(withAuth(post("/api/v1/quality/inspections/" + UUID.randomUUID() + "/release"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(post("/api/v1/maintenance/failure-reports/" + UUID.randomUUID() + "/release"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationNotes":"Verification notes valid 10+ chars","observations":"ok"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Shared SecurityContext keeps CookieCsrfTokenRepository (X-XSRF-TOKEN) intact across requests")
    void csrfRepositoryRemainsCookieBasedAfterMutations() throws Exception {
        SessionContext auth = login(companyAdminUsername, "Secret123!");
        mockMvc.perform(withAuth(put("/api/v1/users/" + targetUserId + "/roles"), auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["OPERARIO"]}
                                """))
                .andExpect(status().isOk());

        Cookie freshCookie = fetchCsrfCookie();
        assertThat(freshCookie.getName()).isEqualTo("XSRF-TOKEN");
    }

    @Test
    void areaAdminContainmentUnscopedAndMultiScopeIsolation() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String areaAdminUser = "area.admin." + suffix;
        String multiAreaAdminUser = "multi.area." + suffix;
        String noScopeAdminUser = "noscope.admin." + suffix;
        String area1TargetUser = "area1.target." + suffix;
        String area1bTargetUser = "area1b.target." + suffix;
        String multiAreaTargetUser = "multi.target." + suffix;
        String unscopedTargetUser = "unscoped.target." + suffix;

        UUID[] ids = new TransactionTemplate(transactionManager).execute(status -> {
            Instant now = Instant.now();
            Plant p1 = plantRepository.findById(plant1Id).orElseThrow();
            Area a1 = areaRepository.findById(area1Id).orElseThrow();
            Area a1b = areaRepository.save(new Area(
                    UUID.randomUUID(), p1, "A1B-" + suffix, "Area 1B", AreaType.CALIDAD, AreaStatus.ACTIVA, now, now));
            Company c1 = p1.getCompany();

            Role delegateRole = roleRepository.findAll().stream()
                    .filter(r -> r.getCode().startsWith("DELEGADO_PLANTA_"))
                    .findFirst()
                    .orElseThrow();

            User areaAdmin = new User(UUID.randomUUID(), c1, null, areaAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            areaAdmin.addRole(delegateRole);
            areaAdmin.addScope(UserScope.ofArea(areaAdmin, a1, now));
            userRepository.save(areaAdmin);

            User multiAdmin = new User(UUID.randomUUID(), c1, null, multiAreaAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            multiAdmin.addRole(delegateRole);
            multiAdmin.addScope(UserScope.ofArea(multiAdmin, a1, now));
            multiAdmin.addScope(UserScope.ofArea(multiAdmin, a1b, now));
            userRepository.save(multiAdmin);

            User noScopeAdmin = new User(UUID.randomUUID(), c1, null, noScopeAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            noScopeAdmin.addRole(delegateRole);
            userRepository.save(noScopeAdmin);

            User a1Target = new User(UUID.randomUUID(), c1, null, area1TargetUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            a1Target.addScope(UserScope.ofArea(a1Target, a1, now));
            userRepository.save(a1Target);

            User a1bTarget = new User(UUID.randomUUID(), c1, null, area1bTargetUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            a1bTarget.addScope(UserScope.ofArea(a1bTarget, a1b, now));
            userRepository.save(a1bTarget);

            User mTarget = new User(UUID.randomUUID(), c1, null, multiAreaTargetUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            mTarget.addScope(UserScope.ofArea(mTarget, a1, now));
            mTarget.addScope(UserScope.ofArea(mTarget, a1b, now));
            userRepository.save(mTarget);

            User uTarget = new User(UUID.randomUUID(), c1, null, unscopedTargetUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            userRepository.save(uTarget);

            return new UUID[]{a1b.getId(), a1Target.getId(), a1bTarget.getId(), mTarget.getId(), uTarget.getId()};
        });

        UUID area1bId = ids[0];
        UUID a1TargetId = ids[1];
        UUID a1bTargetId = ids[2];
        UUID mTargetId = ids[3];
        UUID uTargetId = ids[4];

        SessionContext areaAuth = login(areaAdminUser, "Secret123!");

        // 1. AREA actor sees only users strictly inside area1 (not area1b, not multi-area, not plant, not unscoped)
        mockMvc.perform(withAuth(get("/api/v1/users"), areaAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(area1TargetUser)))
                .andExpect(jsonPath("$[*].username", not(hasItem(area1bTargetUser))))
                .andExpect(jsonPath("$[*].username", not(hasItem(multiAreaTargetUser))))
                .andExpect(jsonPath("$[*].username", not(hasItem(targetUsername))))
                .andExpect(jsonPath("$[*].username", not(hasItem(unscopedTargetUser))));

        // 2. AREA actor CAN manage user strictly in area1 (roles, AREA scope of area1, status)
        mockMvc.perform(withAuth(put("/api/v1/users/" + a1TargetId + "/roles"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["OPERARIO"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("OPERARIO")));

        mockMvc.perform(withAuth(post("/api/v1/users/" + a1TargetId + "/scopes"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"AREA","areaId":"%s"}]}
                                """.formatted(area1Id)))
                .andExpect(status().isOk());

        // 3. AREA actor CANNOT grant PLANT, COMPANY, or another AREA (even in same plant)
        mockMvc.perform(withAuth(post("/api/v1/users/" + a1TargetId + "/scopes"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(plant1Id)))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(post("/api/v1/users/" + a1TargetId + "/scopes"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"AREA","areaId":"%s"}]}
                                """.formatted(area1bId)))
                .andExpect(status().isForbidden());

        // 4. AREA actor CANNOT manage area1b user, multi-area user, plant user, or unscoped user
        for (UUID forbiddenTarget : List.of(a1bTargetId, mTargetId, targetUserId, uTargetId)) {
            mockMvc.perform(withAuth(patch("/api/v1/users/" + forbiddenTarget + "/status"), areaAuth)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status":"INACTIVE"}
                                    """))
                    .andExpect(status().isForbidden());
        }

        // 5. Actor with NO scopes sees empty list and cannot manage any user
        SessionContext noScopeAuth = login(noScopeAdminUser, "Secret123!");
        mockMvc.perform(withAuth(get("/api/v1/users"), noScopeAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(withAuth(patch("/api/v1/users/" + uTargetId + "/status"), noScopeAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isForbidden());

        // 6. Actor with multiple AREA scopes (area1 + area1b) CAN manage multi-area user, NOT plant user
        SessionContext multiAuth = login(multiAreaAdminUser, "Secret123!");
        mockMvc.perform(withAuth(patch("/api/v1/users/" + mTargetId + "/status"), multiAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        mockMvc.perform(withAuth(patch("/api/v1/users/" + targetUserId + "/status"), multiAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void createUserWithInitialScopes_companyPlantAreaMultiScopeNoPermissionAndRollback() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String areaAdminUser = "area.creator." + suffix;
        String multiAreaAdminUser = "multi.creator." + suffix;
        String noScopePermAdminUser = "noscopeperm.creator." + suffix;

        UUID[] areaIds = new TransactionTemplate(transactionManager).execute(status -> {
            Instant now = Instant.now();
            Plant p1 = plantRepository.findById(plant1Id).orElseThrow();
            Area a1 = areaRepository.findById(area1Id).orElseThrow();
            Area a1b = areaRepository.save(new Area(
                    UUID.randomUUID(), p1, "A1BC-" + suffix, "Area 1B Create", AreaType.CALIDAD, AreaStatus.ACTIVA, now, now));

            Role delegateRole = roleRepository.findAll().stream()
                    .filter(r -> r.getCode().startsWith("DELEGADO_PLANTA_"))
                    .findFirst()
                    .orElseThrow();

            Permission pUserVer = ensurePermission("USUARIO_VER", "Ver usuarios", "IDENTITY", now);
            Permission pUserGest = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", now);
            Role noScopePermRole = ensureRoleWithPermissions(
                    "NO_SCOPE_PERM_" + suffix, "Sin Scope Perm", List.of(pUserVer, pUserGest), now);

            User areaAdmin = new User(UUID.randomUUID(), p1.getCompany(), null, areaAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            areaAdmin.addRole(delegateRole);
            areaAdmin.addScope(UserScope.ofArea(areaAdmin, a1, now));
            userRepository.save(areaAdmin);

            User multiAdmin = new User(UUID.randomUUID(), p1.getCompany(), null, multiAreaAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            multiAdmin.addRole(delegateRole);
            multiAdmin.addScope(UserScope.ofArea(multiAdmin, a1, now));
            multiAdmin.addScope(UserScope.ofArea(multiAdmin, a1b, now));
            userRepository.save(multiAdmin);

            User noScopePermAdmin = new User(UUID.randomUUID(), p1.getCompany(), null, noScopePermAdminUser,
                    passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
            noScopePermAdmin.addRole(noScopePermRole);
            noScopePermAdmin.addScope(UserScope.ofCompany(noScopePermAdmin, p1.getCompany(), now));
            userRepository.save(noScopePermAdmin);

            return new UUID[]{a1b.getId()};
        });
        UUID area1bId = areaIds[0];

        // 1. COMPANY actor: backward-compatible without scopes, and with initial scopes
        SessionContext companyAuth = login(companyAdminUsername, "Secret123!");
        mockMvc.perform(withAuth(post("/api/v1/users"), companyAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"cmp.noscope.%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"]
                                }
                                """.formatted(company1Id, suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scopes", hasSize(0)));

        // 2. Actor with USUARIO_GESTIONAR but WITHOUT SCOPE_ADMINISTRAR cannot bypass via createUser(scopes)
        SessionContext noScopePermAuth = login(noScopePermAdminUser, "Secret123!");
        String bypassedUsername = "bypass.noscopeperm." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), noScopePermAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                }
                                """.formatted(company1Id, bypassedUsername, plant1Id)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername(bypassedUsername)).isFalse();

        // 3. PLANT actor: without scopes -> 403; out-of-scope -> 403; with plant1 scope -> 201 and full management
        SessionContext plantAuth = login(plantAdminUsername, "Secret123!");
        String plUnscoped = "pl.unscoped." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"]
                                }
                                """.formatted(company1Id, plUnscoped)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername(plUnscoped)).isFalse();

        String plEsc = "pl.esc." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                }
                                """.formatted(company1Id, plEsc, plant2Id)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername(plEsc)).isFalse();

        String plCreated = "pl.created." + suffix;
        MvcResult plRes = mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                }
                                """.formatted(company1Id, plCreated, plant1Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scopes", hasSize(1)))
                .andReturn();
        String plCreatedId = com.jayway.jsonpath.JsonPath.read(plRes.getResponse().getContentAsString(), "$.id");

        // Creator can list, update roles, update scopes, and update status of newly created user
        mockMvc.perform(withAuth(get("/api/v1/users"), plantAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(plCreated)));
        mockMvc.perform(withAuth(patch("/api/v1/users/" + plCreatedId + "/status"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // 4. AREA actor: without scopes -> 403; PLANT scope -> 403; AREA(area1) -> 201 and manageable
        SessionContext areaAuth = login(areaAdminUser, "Secret123!");
        String arUnscoped = "ar.unscoped." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"]
                                }
                                """.formatted(company1Id, arUnscoped)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername(arUnscoped)).isFalse();

        mockMvc.perform(withAuth(post("/api/v1/users"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"ar.plant.%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                }
                                """.formatted(company1Id, suffix, plant1Id)))
                .andExpect(status().isForbidden());

        String arCreated = "ar.created." + suffix;
        MvcResult arRes = mockMvc.perform(withAuth(post("/api/v1/users"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[{"scopeType":"AREA","areaId":"%s"}]
                                }
                                """.formatted(company1Id, arCreated, area1Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scopes[0].areaId").value(area1Id.toString()))
                .andReturn();
        String arCreatedId = com.jayway.jsonpath.JsonPath.read(arRes.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(withAuth(get("/api/v1/users"), areaAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(arCreated)));
        mockMvc.perform(withAuth(patch("/api/v1/users/" + arCreatedId + "/status"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk());

        // 5. Multiple scopes: multi-area actor succeeds on {area1, area1b}, rejects atomic on {area1, area2}
        SessionContext multiAuth = login(multiAreaAdminUser, "Secret123!");
        String multiMixed = "multi.mixed." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), multiAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[
                                    {"scopeType":"AREA","areaId":"%s"},
                                    {"scopeType":"AREA","areaId":"%s"}
                                  ]
                                }
                                """.formatted(company1Id, multiMixed, area1Id, area2Id)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.existsByUsername(multiMixed)).isFalse();

        String multiOk = "multi.ok." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), multiAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["OPERARIO"],
                                  "scopes":[
                                    {"scopeType":"AREA","areaId":"%s"},
                                    {"scopeType":"AREA","areaId":"%s"}
                                  ]
                                }
                                """.formatted(company1Id, multiOk, area1Id, area1bId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scopes", hasSize(2)));

        // 6. Atomic rollback on invalid roleCodes: user, scopes, and audit are NOT persisted
        String rollbackUser = "rollback.user." + suffix;
        mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyId":"%s",
                                  "username":"%s",
                                  "password":"Password123!",
                                  "roleCodes":["NONEXISTENT_ROLE"],
                                  "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                }
                                """.formatted(company1Id, rollbackUser, plant1Id)))
                .andExpect(status().isConflict());
        assertThat(userRepository.existsByUsername(rollbackUser)).isFalse();
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id))
                .noneMatch(l -> l.getSummary().contains(rollbackUser));
    }

    @Test
    @DisplayName("Si la auditoría falla después de hacer flush de usuario, roles y scopes, toda la transacción hace rollback")
    void createUserWithInitialScopes_rollsBackUserRolesScopesAndAuditWhenAuditFailsAfterFlush() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        Permission userManagePerm = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", now);
        Permission scopeAdminPerm = ensurePermission("SCOPE_ADMINISTRAR", "Administrar alcances", "IDENTITY", now);
        Role plantAdminRole = ensureRoleWithPermissions(
                "PLANT_AUDIT_RB_ADMIN_" + suffix,
                "Plant Audit Rollback Admin",
                List.of(userManagePerm, scopeAdminPerm),
                now
        );

        String plantActorUsername = "plant.auditrb." + suffix;
        User plantActor = new User(
                UUID.randomUUID(),
                companyRepository.findById(company1Id).orElseThrow(),
                null,
                plantActorUsername,
                passwordEncoder.encode("Password123!"),
                UserStatus.ACTIVE,
                now,
                now
        );
        plantActor.addRole(plantAdminRole);
        plantActor.addScope(new UserScope(
                UUID.randomUUID(),
                plantActor,
                com.mecapro.mes.identity.domain.ScopeType.PLANT,
                null,
                plantRepository.findById(plant1Id).orElseThrow(),
                null,
                now
        ));
        userRepository.save(plantActor);

        SessionContext plantAuth = login(plantActorUsername, "Password123!");
        String auditRollbackUser = "audit.rollback." + suffix;

        long usersBefore = userRepository.count();
        Long userRolesBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM app.user_roles", Long.class);
        Long userScopesBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM app.user_scopes", Long.class);
        Long auditLogsBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM app.audit_logs", Long.class);

        doAnswer(invocation -> {
            // Flush pending user, user_roles, user_scopes, and USER_CREATED audit row to PostgreSQL before failing
            userRepository.flush();
            throw new IllegalStateException("Simulated audit failure after flush");
        }).when(auditService).record(
                eq(company1Id),
                isNull(),
                any(UUID.class),
                anyString(),
                eq(AuditAction.USER_SCOPES_UPDATED),
                eq("USER"),
                any(UUID.class),
                any(AuditMetadata.class)
        );

        try {
            mockMvc.perform(withAuth(post("/api/v1/users"), plantAuth)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "companyId":"%s",
                                      "username":"%s",
                                      "password":"Password123!",
                                      "roleCodes":["OPERARIO"],
                                      "scopes":[{"scopeType":"PLANT","plantId":"%s"}]
                                    }
                                    """.formatted(company1Id, auditRollbackUser, plant1Id)))
                    .andExpect(status().is5xxServerError());
        } finally {
            reset(auditService);
        }

        assertThat(userRepository.existsByUsername(auditRollbackUser)).isFalse();
        assertThat(userRepository.count()).isEqualTo(usersBefore);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM app.user_roles", Long.class))
                .isEqualTo(userRolesBefore);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM app.user_scopes", Long.class))
                .isEqualTo(userScopesBefore);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM app.audit_logs", Long.class))
                .isEqualTo(auditLogsBefore);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company1Id))
                .noneMatch(l -> l.getSummary().contains(auditRollbackUser));
    }

    @Test
    @DisplayName("GET /api/v1/areas entrega únicamente áreas autorizadas para actor AREA sin ampliar GET /plants")
    void listAreas_areaActorReceivesOnlyAuthorizedAreasWithoutWideningPlantScope() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        Permission userViewPerm = ensurePermission("USUARIO_VER", "Ver usuarios", "IDENTITY", now);
        Role viewerRole = ensureRoleWithPermissions("AREA_VIEWER_" + suffix, "Area Viewer", List.of(userViewPerm), now);

        String areaUsername = "area.only." + suffix;
        User areaUser = new User(
                UUID.randomUUID(),
                companyRepository.findById(company1Id).orElseThrow(),
                null,
                areaUsername,
                passwordEncoder.encode("Secret123!"),
                UserStatus.ACTIVE,
                now,
                now
        );
        areaUser.addRole(viewerRole);
        areaUser.addScope(new UserScope(
                UUID.randomUUID(),
                areaUser,
                com.mecapro.mes.identity.domain.ScopeType.AREA,
                null,
                null,
                areaRepository.findById(area1Id).orElseThrow(),
                now
        ));
        userRepository.save(areaUser);

        SessionContext areaAuth = login(areaUsername, "Secret123!");

        // GET /api/v1/plants sigue vacío para actor AREA-only
        mockMvc.perform(withAuth(get("/api/v1/plants"), areaAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // GET /api/v1/plants/{id}/areas sigue bloqueado (403) porque no tiene scope PLANT
        mockMvc.perform(withAuth(get("/api/v1/plants/" + plant1Id + "/areas"), areaAuth))
                .andExpect(status().isForbidden());

        // GET /api/v1/areas entrega únicamente area1Id
        mockMvc.perform(withAuth(get("/api/v1/areas"), areaAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(area1Id.toString()));
    }

    @Test
    @DisplayName("Workers: creación COMPANY estricto; consulta filtrada por usuarios visibles sin documentNumber para PLANT/AREA y unión de scopes")
    void workerAuthorization_strictCompanyCreate_andScopedListWithoutPii() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        final String cmpActor = "wk.cmp." + sfx;
        final String plt1Actor = "wk.plt1." + sfx;
        final String area1Actor = "wk.are1." + sfx;
        final String multiActor = "wk.multi." + sfx;
        final String otherCmpActor = "wk.c2." + sfx;

        final String unlinkedCode = "WK-UNL-" + sfx;
        final String p1a1Code = "WK-P1A1-" + sfx;
        final String p1a2Code = "WK-P1A2-" + sfx;
        final String p2Code = "WK-P2-" + sfx;
        final String c2Code = "WK-C2-" + sfx;

        final UUID[] unlinkedWorkerId = new UUID[1];
        final UUID[] p2WorkerId = new UUID[1];

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Instant now = Instant.now();
            Company c1 = companyRepository.findById(company1Id).orElseThrow();
            Company c2 = companyRepository.findById(company2Id).orElseThrow();
            Plant p1 = plantRepository.findById(plant1Id).orElseThrow();
            Plant p2 = plantRepository.findById(plant2Id).orElseThrow();
            Area a1 = areaRepository.findById(area1Id).orElseThrow();
            Area a1b = areaRepository.save(new Area(
                    UUID.randomUUID(), p1, "AR-1B-" + sfx, "Área 1B " + sfx,
                    AreaType.CALIDAD, AreaStatus.ACTIVA, now, now));

            Permission uVer = ensurePermission("USUARIO_VER", "Ver usuarios", "IDENTITY", now);
            Permission uGest = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", now);
            Permission sAdm = ensurePermission("SCOPE_ADMINISTRAR", "Administrar scopes", "IDENTITY", now);
            Role wkRole = ensureRoleWithPermissions("WK_SEC_" + sfx, "Worker Sec", List.of(uVer, uGest, sAdm), now);
            String hash = passwordEncoder.encode("Secret123!");

            // Actors
            User uCmp = new User(UUID.randomUUID(), c1, null, cmpActor, hash, UserStatus.ACTIVE, now, now);
            uCmp.addRole(wkRole);
            uCmp.addScope(UserScope.ofCompany(uCmp, c1, now));
            userRepository.save(uCmp);

            User uPlt1 = new User(UUID.randomUUID(), c1, null, plt1Actor, hash, UserStatus.ACTIVE, now, now);
            uPlt1.addRole(wkRole);
            uPlt1.addScope(UserScope.ofPlant(uPlt1, p1, now));
            userRepository.save(uPlt1);

            User uArea1 = new User(UUID.randomUUID(), c1, null, area1Actor, hash, UserStatus.ACTIVE, now, now);
            uArea1.addRole(wkRole);
            uArea1.addScope(UserScope.ofArea(uArea1, a1, now));
            userRepository.save(uArea1);

            User uMulti = new User(UUID.randomUUID(), c1, null, multiActor, hash, UserStatus.ACTIVE, now, now);
            uMulti.addRole(wkRole);
            uMulti.addScope(UserScope.ofArea(uMulti, a1, now));
            uMulti.addScope(UserScope.ofPlant(uMulti, p2, now));
            userRepository.save(uMulti);

            User uOther = new User(UUID.randomUUID(), c2, null, otherCmpActor, hash, UserStatus.ACTIVE, now, now);
            uOther.addRole(wkRole);
            uOther.addScope(UserScope.ofCompany(uOther, c2, now));
            userRepository.save(uOther);

            // Workers & linked Users
            Worker wUnlinked = workerRepository.save(new Worker(
                    UUID.randomUUID(), c1, unlinkedCode, "Sin", "Usuario", "DOC-UNL-" + sfx, true, now, now));
            unlinkedWorkerId[0] = wUnlinked.getId();

            Worker wP1A1 = workerRepository.save(new Worker(
                    UUID.randomUUID(), c1, p1a1Code, "Uno", "AreaUno", "DOC-P1A1-" + sfx, true, now, now));
            User linkP1A1 = new User(UUID.randomUUID(), c1, wP1A1, "usr.p1a1." + sfx, hash, UserStatus.ACTIVE, now, now);
            linkP1A1.addScope(UserScope.ofArea(linkP1A1, a1, now));
            userRepository.save(linkP1A1);

            Worker wP1A2 = workerRepository.save(new Worker(
                    UUID.randomUUID(), c1, p1a2Code, "Dos", "AreaUnoB", "DOC-P1A2-" + sfx, true, now, now));
            User linkP1A2 = new User(UUID.randomUUID(), c1, wP1A2, "usr.p1a2." + sfx, hash, UserStatus.ACTIVE, now, now);
            linkP1A2.addScope(UserScope.ofArea(linkP1A2, a1b, now));
            userRepository.save(linkP1A2);

            Worker wP2 = workerRepository.save(new Worker(
                    UUID.randomUUID(), c1, p2Code, "Tres", "PlantaDos", "DOC-P2-" + sfx, true, now, now));
            p2WorkerId[0] = wP2.getId();
            User linkP2 = new User(UUID.randomUUID(), c1, wP2, "usr.p2." + sfx, hash, UserStatus.ACTIVE, now, now);
            linkP2.addScope(UserScope.ofPlant(linkP2, p2, now));
            userRepository.save(linkP2);

            Worker wC2 = workerRepository.save(new Worker(
                    UUID.randomUUID(), c2, c2Code, "Cuatro", "EmpresaDos", "DOC-C2-" + sfx, true, now, now));
            User linkC2 = new User(UUID.randomUUID(), c2, wC2, "usr.c2." + sfx, hash, UserStatus.ACTIVE, now, now);
            linkC2.addScope(UserScope.ofCompany(linkC2, c2, now));
            userRepository.save(linkC2);
        });

        SessionContext cmpAuth = login(cmpActor, "Secret123!");
        SessionContext plt1Auth = login(plt1Actor, "Secret123!");
        SessionContext area1Auth = login(area1Actor, "Secret123!");
        SessionContext multiAuth = login(multiActor, "Secret123!");
        SessionContext otherAuth = login(otherCmpActor, "Secret123!");

        // 1. POST /api/v1/workers: strict COMPANY only
        long workersBefore = workerRepository.count();
        for (SessionContext denied : List.of(plt1Auth, area1Auth, multiAuth, otherAuth)) {
            mockMvc.perform(withAuth(post("/api/v1/workers"), denied)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"companyId":"%s","employeeCode":"WK-DEN-%s","firstName":"No","lastName":"Perm","documentNumber":"999"}
                                    """.formatted(company1Id, UUID.randomUUID().toString().substring(0, 6))))
                    .andExpect(status().isForbidden());
        }
        assertThat(workerRepository.count()).isEqualTo(workersBefore);

        mockMvc.perform(withAuth(post("/api/v1/workers"), cmpAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","employeeCode":"WK-OK-%s","firstName":"Si","lastName":"Perm","documentNumber":"DOC-OK-%s"}
                                """.formatted(company1Id, sfx, sfx)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentNumber").value("DOC-OK-" + sfx));

        // 2. GET /api/v1/workers: COMPANY sees all company1 workers (including unlinked + documentNumber), isolated from company2
        mockMvc.perform(get("/api/v1/workers").session(cmpAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeCode", org.hamcrest.Matchers.hasItems(unlinkedCode, p1a1Code, p1a2Code, p2Code)))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(c2Code))))
                .andExpect(jsonPath("$[?(@.employeeCode=='" + unlinkedCode + "')].documentNumber", hasItem("DOC-UNL-" + sfx)))
                .andExpect(jsonPath("$[?(@.employeeCode=='" + p1a1Code + "')].documentNumber", hasItem("DOC-P1A1-" + sfx)));

        // 3. PLANT1 sees only p1a1 + p1a2 (no unlinked, no p2, no c2) and NO documentNumber
        String pltBody = mockMvc.perform(get("/api/v1/workers").session(plt1Auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeCode", org.hamcrest.Matchers.hasItems(p1a1Code, p1a2Code)))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(unlinkedCode))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(p2Code))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(c2Code))))
                .andReturn().getResponse().getContentAsString();
        assertThat(pltBody).doesNotContain("DOC-P1A1-" + sfx).doesNotContain("DOC-P1A2-" + sfx).doesNotContain("DOC-UNL-" + sfx);

        // 4. AREA1 sees only p1a1 (no unlinked, no p1a2, no p2, no c2) and NO documentNumber
        String areaBody = mockMvc.perform(get("/api/v1/workers").session(area1Auth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeCode", hasItem(p1a1Code)))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(unlinkedCode))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(p1a2Code))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(p2Code))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(c2Code))))
                .andReturn().getResponse().getContentAsString();
        assertThat(areaBody).doesNotContain("DOC-P1A1-" + sfx);

        // 5. Multi-scope (AREA1 + PLANT2) sees union: p1a1 + p2 (no unlinked, no p1a2, no c2) and NO documentNumber
        String multiBody = mockMvc.perform(get("/api/v1/workers").session(multiAuth.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeCode", org.hamcrest.Matchers.hasItems(p1a1Code, p2Code)))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(unlinkedCode))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(p1a2Code))))
                .andExpect(jsonPath("$[*].employeeCode", not(hasItem(c2Code))))
                .andReturn().getResponse().getContentAsString();
        assertThat(multiBody).doesNotContain("DOC-P1A1-" + sfx).doesNotContain("DOC-P2-" + sfx);

        // 6. PLANT1 (even with SCOPE_ADMINISTRAR + valid PLANT scope) cannot link unlinkedWorker or p2Worker when creating a User
        mockMvc.perform(withAuth(post("/api/v1/users"), plt1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","workerId":"%s","username":"probe.unl.%s","password":"Secret123!","scopes":[{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(company1Id, unlinkedWorkerId[0], sfx, plant1Id)))
                .andExpect(status().isForbidden());
        mockMvc.perform(withAuth(post("/api/v1/users"), plt1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","workerId":"%s","username":"probe.p2.%s","password":"Secret123!","scopes":[{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(company1Id, p2WorkerId[0], sfx, plant1Id)))
                .andExpect(status().isForbidden());
    }

    private Permission ensurePermission(String code, String name, String module, Instant now) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), code, name, name, module, now)));
    }

    private Role ensureRoleWithPermissions(String code, String name, List<Permission> permissions, Instant now) {
        Role role = roleRepository.findByCode(code)
                .orElseGet(() -> roleRepository.save(new Role(
                        UUID.randomUUID(), code, name, name, now)));
        permissions.forEach(role::addPermission);
        return roleRepository.save(role);
    }

    private Cookie fetchCsrfCookie() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        return xsrfCookie;
    }

    private SessionContext login(String username, String password) throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return new SessionContext(session, xsrfCookie);
    }

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder request, SessionContext auth) {
        return request.session(auth.session())
                .cookie(auth.xsrfCookie())
                .header("X-XSRF-TOKEN", auth.xsrfCookie().getValue());
    }
}
