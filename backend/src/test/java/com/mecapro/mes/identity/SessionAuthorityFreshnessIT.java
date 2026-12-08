package com.mecapro.mes.identity;

import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.CustomUserDetailsService;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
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
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 11 — Regresión estricta: Revalidación de sesión por petición")
class SessionAuthorityFreshnessIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private PlantRepository plantRepository;
    @Autowired
    private AreaRepository areaRepository;
    @Autowired
    private WorkstationRepository workstationRepository;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired
    private DeviceTokenService deviceTokenService;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PermissionRepository permissionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @MockitoSpyBean
    private CustomUserDetailsService customUserDetailsService;

    private MockMvc mockMvc;

    private Company company;
    private Plant plantA;
    private Plant plantB;
    private Role adminRole;
    private Role plantMgrRole;
    private Role basicRole;
    private String adminUsername;
    private String basicRoleCode;
    private String plantMgrRoleCode;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-SF-" + suffix, "Session Freshness SA", null, true, now, now));
        plantA = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-SFA-" + suffix, "Plant A", null, null, PlantStatus.ACTIVA, now, now));
        plantB = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-SFB-" + suffix, "Plant B", null, null, PlantStatus.ACTIVA, now, now));

        Permission pUserManage = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", now);
        Permission pScopeAdmin = ensurePermission("SCOPE_ADMINISTRAR", "Administrar alcances", "IDENTITY", now);
        Permission pPlantManage = ensurePermission("PLANTA_GESTIONAR", "Gestionar planta", "ORGANIZATION", now);
        Permission pPlantView = ensurePermission("PLANTA_VER", "Ver planta", "ORGANIZATION", now);

        adminRole = ensureRoleWithPermissions("SF_ADMIN_" + suffix, "Admin SF",
                List.of(pUserManage, pScopeAdmin, pPlantManage, pPlantView), now);
        plantMgrRoleCode = "SF_PMGR_" + suffix;
        plantMgrRole = ensureRoleWithPermissions(plantMgrRoleCode, "Plant Mgr SF",
                List.of(pPlantManage, pPlantView), now);
        basicRoleCode = "SF_BASIC_" + suffix;
        basicRole = ensureRoleWithPermissions(basicRoleCode, "Basic SF",
                List.of(pPlantView), now);

        adminUsername = "sf.admin." + suffix;
        User admin = new User(UUID.randomUUID(), company, null, adminUsername,
                passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        admin.addRole(adminRole);
        admin.addScope(new UserScope(UUID.randomUUID(), admin, ScopeType.COMPANY, company, null, null, now));
        userRepository.save(admin);
    }

    @Test
    @DisplayName("Revocación de rol, reducción de scope, desactivación (401 + invalidación) y concesiones nuevas (+ /auth/me) en sesión abierta")
    void revalidatesRolesScopesStatusAndNewGrantsPerRequest() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        String userBName = "sf.userb." + suffix;
        User userB = new User(UUID.randomUUID(), company, null, userBName,
                passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        userB.addRole(plantMgrRole);
        userB.addScope(new UserScope(UUID.randomUUID(), userB, ScopeType.PLANT, null, plantA, null, now));
        userB.addScope(new UserScope(UUID.randomUUID(), userB, ScopeType.PLANT, null, plantB, null, now));
        userB = userRepository.save(userB);

        SessionContext adminAuth = login(adminUsername, "Secret123!");
        SessionContext userBAuth = login(userBName, "Secret123!");

        // 1. Revocación de rol: antes 201, después 403 ProblemDetail en la misma sesión
        mockMvc.perform(withAuth(post("/api/v1/plants/" + plantA.getId() + "/areas"), userBAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AR-B1-%s","name":"Area B1","areaType":"MECANIZADO"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated());

        mockMvc.perform(withAuth(put("/api/v1/users/" + userB.getId() + "/roles"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["%s"]}
                                """.formatted(basicRoleCode)))
                .andExpect(status().isOk());

        mockMvc.perform(withAuth(post("/api/v1/plants/" + plantA.getId() + "/areas"), userBAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AR-B2-%s","name":"Area B2","areaType":"MECANIZADO"}
                                """.formatted(suffix)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:mecapro:problem:access-denied"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value("/api/v1/plants/" + plantA.getId() + "/areas"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        // 2. Reducción de scope: antes 200 en plantB, después 403 ProblemDetail en la misma sesión
        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantB.getId() + "/areas"), userBAuth))
                .andExpect(status().isOk());

        mockMvc.perform(withAuth(post("/api/v1/users/" + userB.getId() + "/scopes"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(plantA.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantB.getId() + "/areas"), userBAuth))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:mecapro:problem:access-denied"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value("/api/v1/plants/" + plantB.getId() + "/areas"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        // 3. Desactivación: 401 ProblemDetail e invalidación de sesión
        mockMvc.perform(withAuth(patch("/api/v1/users/" + userB.getId() + "/status"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"INACTIVE"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantA.getId() + "/areas"), userBAuth))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:mecapro:problem:unauthenticated"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Authentication session is no longer active"))
                .andExpect(jsonPath("$.instance").value("/api/v1/plants/" + plantA.getId() + "/areas"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        assertThat(userBAuth.session().isInvalid()).isTrue();

        // 4. Caso inverso: concesiones nuevas en sesión abierta + GET /api/v1/auth/me actualizado + CSRF
        String userCName = "sf.userc." + suffix;
        User userC = new User(UUID.randomUUID(), company, null, userCName,
                passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        userC.addRole(basicRole);
        userC.addScope(new UserScope(UUID.randomUUID(), userC, ScopeType.PLANT, null, plantA, null, now));
        userC = userRepository.save(userC);

        SessionContext userCAuth = login(userCName, "Secret123!");
        mockMvc.perform(withAuth(post("/api/v1/plants/" + plantA.getId() + "/areas"), userCAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AR-C1-%s","name":"Area C1","areaType":"MECANIZADO"}
                                """.formatted(suffix)))
                .andExpect(status().isForbidden());
        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantB.getId() + "/areas"), userCAuth))
                .andExpect(status().isForbidden());

        mockMvc.perform(withAuth(put("/api/v1/users/" + userC.getId() + "/roles"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["%s"]}
                                """.formatted(plantMgrRoleCode)))
                .andExpect(status().isOk());
        mockMvc.perform(withAuth(post("/api/v1/users/" + userC.getId() + "/scopes"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[{"scopeType":"PLANT","plantId":"%s"},{"scopeType":"PLANT","plantId":"%s"}]}
                                """.formatted(plantA.getId(), plantB.getId())))
                .andExpect(status().isOk());

        // CSRF sin token sigue rechazando 403
        mockMvc.perform(post("/api/v1/plants/" + plantA.getId() + "/areas")
                        .session(userCAuth.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AR-NOCSRF-%s","name":"No CSRF","areaType":"MECANIZADO"}
                                """.formatted(suffix)))
                .andExpect(status().isForbidden());

        // Con CSRF, las nuevas concesiones aplican en la misma sesión y /auth/me las refleja
        mockMvc.perform(withAuth(post("/api/v1/plants/" + plantA.getId() + "/areas"), userCAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AR-C2-%s","name":"Area C2","areaType":"MECANIZADO"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated());
        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantB.getId() + "/areas"), userCAuth))
                .andExpect(status().isOk());
        mockMvc.perform(withAuth(get("/api/v1/auth/me"), userCAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles", hasItem(plantMgrRoleCode)))
                .andExpect(jsonPath("$.user.permissions", hasItem("PLANTA_GESTIONAR")))
                .andExpect(jsonPath("$.user.scopes[*].plantId", hasItem(plantB.getId().toString())));
    }

    @Test
    @DisplayName("Fallo de BD en revalidación responde 503 ProblemDetail seguro, no conserva permisos obsoletos y no invalida sesión")
    void dbFailureDuringRevalidationReturnsSafe503WithoutRetainingStalePermissionsOrInvalidatingSession() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        String username = "sf.dboutage." + suffix;
        User user = new User(UUID.randomUUID(), company, null, username,
                passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        user.addRole(plantMgrRole);
        user.addScope(new UserScope(UUID.randomUUID(), user, ScopeType.PLANT, null, plantA, null, now));
        user = userRepository.save(user);

        SessionContext userAuth = login(username, "Secret123!");

        doThrow(new DataAccessResourceFailureException("Simulated PostgreSQL outage: jdbc:postgresql://secret-db:5432/prod"))
                .when(customUserDetailsService).loadActiveUserById(user.getId());
        try {
            MvcResult outageResult = mockMvc.perform(withAuth(get("/api/v1/plants/" + plantA.getId() + "/areas"), userAuth))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:mecapro:problem:service-unavailable"))
                    .andExpect(jsonPath("$.title").value("Service Unavailable"))
                    .andExpect(jsonPath("$.status").value(503))
                    .andExpect(jsonPath("$.detail").value("Authentication state could not be verified. Please retry."))
                    .andExpect(jsonPath("$.instance").value("/api/v1/plants/" + plantA.getId() + "/areas"))
                    .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                    .andExpect(jsonPath("$.timestamp").isNotEmpty())
                    .andExpect(jsonPath("$.fieldErrors").doesNotExist())
                    .andReturn();
            String body = outageResult.getResponse().getContentAsString();
            assertThat(body).doesNotContain("secret-db").doesNotContain("Simulated PostgreSQL outage");
            assertThat(userAuth.session().isInvalid()).isFalse();
        } finally {
            reset(customUserDetailsService);
        }

        // Tras recuperarse la BD, la sesión sigue válida y funciona
        mockMvc.perform(withAuth(get("/api/v1/plants/" + plantA.getId() + "/areas"), userAuth))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Peticiones concurrentes sobre la misma sesión no sobrescriben el contexto compartido de sesión y rutas públicas siguen operando")
    void concurrentRequestsDoNotOverwriteSessionContextAndPublicRoutesWork() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        String username = "sf.conc." + suffix;
        User user = new User(UUID.randomUUID(), company, null, username,
                passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        user.addRole(basicRole);
        user.addScope(new UserScope(UUID.randomUUID(), user, ScopeType.PLANT, null, plantA, null, now));
        user = userRepository.save(user);

        SessionContext userAuth = login(username, "Secret123!");
        SecurityContext initialSessionContext = (SecurityContext) userAuth.session()
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(initialSessionContext).isNotNull();
        AppUserDetails initialPrincipal = (AppUserDetails) initialSessionContext.getAuthentication().getPrincipal();
        assertThat(initialPrincipal.getRoles()).containsExactly(basicRoleCode);

        // Cambiar rol en BD a plantMgrRole
        SessionContext adminAuth = login(adminUsername, "Secret123!");
        mockMvc.perform(withAuth(put("/api/v1/users/" + user.getId() + "/roles"), adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleCodes":["%s"]}
                                """.formatted(plantMgrRoleCode)))
                .andExpect(status().isOk());

        // Lanzar peticiones concurrentes reutilizando la misma sesión
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch ready = new CountDownLatch(4);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(i -> pool.submit(() -> {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        return mockMvc.perform(withAuth(get("/api/v1/auth/me"), userAuth))
                                .andReturn().getResponse().getStatus();
                    }))
                    .toList();
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<Integer> f : futures) {
                assertThat(f.get(10, TimeUnit.SECONDS)).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        // El objeto SecurityContext almacenado en HttpSession no fue mutado ni sobrescrito por las peticiones concurrentes
        SecurityContext postSessionContext = (SecurityContext) userAuth.session()
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(postSessionContext).isSameAs(initialSessionContext);
        assertThat(((AppUserDetails) postSessionContext.getAuthentication().getPrincipal()).getRoles())
                .containsExactly(basicRoleCode);

        // /actuator/health anónimo y /api/v1/device-context (401 sin token y 200 con X-Device-Token válido)
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/device-context"))
                .andExpect(status().isUnauthorized());

        Area area = areaRepository.save(new Area(
                UUID.randomUUID(), plantA, "AR-SF-" + suffix, "Area SF", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
        Workstation ws = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area, "WS-SF-" + suffix, "WS SF", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Device device = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "DEV-SF-" + suffix, "Tablet SF", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));
        deviceAssignmentRepository.save(DeviceAssignment.create(device, ws, "seed", "admin", now));
        DeviceProvisionResponse provision = deviceTokenService.provisionToken(device.getId());

        mockMvc.perform(get("/api/v1/device-context")
                        .header("X-Device-Token", provision.deviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.workstation.code").value(ws.getCode()));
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

    private record SessionContext(MockHttpSession session, Cookie csrfCookie, String csrfToken) {
    }

    private SessionContext login(String username, String password) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrfToken = com.jayway.jsonpath.JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.token");

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        Cookie refreshedCsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeCsrf = refreshedCsrf != null ? refreshedCsrf : csrfCookie;
        String activeToken = activeCsrf != null ? activeCsrf.getValue() : csrfToken;
        return new SessionContext(session, activeCsrf, activeToken);
    }

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder builder, SessionContext auth) {
        if (auth.session() != null) {
            builder.session(auth.session());
        }
        if (auth.csrfCookie() != null) {
            builder.cookie(auth.csrfCookie());
        }
        if (auth.csrfToken() != null) {
            builder.header("X-XSRF-TOKEN", auth.csrfToken());
        }
        return builder;
    }
}
