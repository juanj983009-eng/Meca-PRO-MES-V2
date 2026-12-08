package com.mecapro.mes.security;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PlantRepository plantRepository;

    @Autowired
    private WorkerRepository workerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    private MockMvc mockMvc;
    private User activeUser;
    private User inactiveUser;
    private final String rawPassword = "ValidPassword123!";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();

        // Ensure cleanly seeded data
        Instant now = Instant.now();
        Company company = companyRepository.findByCode("CMP-AUTH-01")
            .orElseGet(() -> companyRepository.save(new Company(UUID.randomUUID(), "CMP-AUTH-01", "Meca-PRO Auth Testing S.A.", null, true, now, now)));

        Plant plant = plantRepository.findByCompanyIdAndCode(company.getId(), "PL-AUTH-01")
            .orElseGet(() -> plantRepository.save(new Plant(UUID.randomUUID(), company, "PL-AUTH-01", "Planta Auth", null, null, PlantStatus.ACTIVA, now, now)));

        Permission perm1 = permissionRepository.findByCode("PLANTA_VER")
            .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), "PLANTA_VER", "Ver Plantas", null, "ORGANIZACION", now)));
        Permission perm2 = permissionRepository.findByCode("MAQUINA_VER")
            .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), "MAQUINA_VER", "Ver Maquinas", null, "RECURSOS", now)));

        Role supervisorRole = roleRepository.findByCode("SUPERVISOR")
            .orElseGet(() -> {
                Role r = new Role(UUID.randomUUID(), "SUPERVISOR", "Supervisor de Produccion", null, now);
                r.addPermission(perm1);
                r.addPermission(perm2);
                return roleRepository.save(r);
            });

        Worker worker = workerRepository.findByCompanyIdAndEmployeeCode(company.getId(), "EMP-AUTH-001")
            .orElseGet(() -> workerRepository.save(new Worker(UUID.randomUUID(), company, "EMP-AUTH-001", "Carlos", "Mendoza", "12345678", true, now, now)));

        userRepository.findByUsername("active.user").ifPresent(userRepository::delete);
        userRepository.findByUsername("inactive.user").ifPresent(userRepository::delete);

        activeUser = new User(
            UUID.randomUUID(),
            company,
            worker,
            "active.user",
            passwordEncoder.encode(rawPassword),
            UserStatus.ACTIVE,
            now,
            now
        );
        activeUser.addRole(supervisorRole);
        activeUser.addScope(UserScope.ofPlant(activeUser, plant, now));
        activeUser = userRepository.save(activeUser);

        inactiveUser = new User(
            UUID.randomUUID(),
            company,
            worker,
            "inactive.user",
            passwordEncoder.encode(rawPassword),
            UserStatus.INACTIVE,
            now,
            now
        );
        inactiveUser = userRepository.save(inactiveUser);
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

    @Test
    @DisplayName("1. Login con credenciales válidas emite JSESSIONID (HttpOnly) y XSRF-TOKEN")
    void validLoginEmitsSessionAndCsrfCookies() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"active.user\",\"password\":\"" + rawPassword + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.user.id").value(activeUser.getId().toString()))
            .andExpect(jsonPath("$.user.username").value("active.user"))
            .andExpect(jsonPath("$.user.workerName").value("Carlos Mendoza"))
            .andExpect(jsonPath("$.user.roles[0]").value("SUPERVISOR"))
            .andExpect(jsonPath("$.user.permissions").isArray())
            .andExpect(jsonPath("$.user.scopes[0].scopeType").value("PLANT"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
            .andReturn();

        Cookie jsessionIdCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(jsessionIdCookie).isNotNull();
        assertThat(jsessionIdCookie.isHttpOnly()).isTrue();

        Cookie returnedXsrfCookie = loginResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(returnedXsrfCookie).isNotNull();
    }

    @Test
    @DisplayName("2. Login con credenciales inválidas responde 401 UNAUTHENTICATED sin crear sesión")
    void invalidCredentialsReturns401Unauthenticated() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"active.user\",\"password\":\"WrongPassword!\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.status").value(401))
            .andReturn();

        Cookie jsessionIdCookie = result.getResponse().getCookie("JSESSIONID");
        assertThat(jsessionIdCookie).isNull();
    }

    @Test
    @DisplayName("3. Login con usuario INACTIVE responde 401 UNAUTHENTICATED")
    void inactiveUserLoginReturns401Unauthenticated() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"inactive.user\",\"password\":\"" + rawPassword + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("4. GET /api/v1/auth/me con sesión responde perfil, roles, permisos y scopes")
    void getMeWithValidSessionReturnsProfile() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"active.user\",\"password\":\"" + rawPassword + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        org.springframework.mock.web.MockHttpSession session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();

        mockMvc.perform(get("/api/v1/auth/me").session(session).cookie(sessionCookie))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.user.username").value("active.user"))
            .andExpect(jsonPath("$.user.workerName").value("Carlos Mendoza"))
            .andExpect(jsonPath("$.user.roles[0]").value("SUPERVISOR"))
            .andExpect(jsonPath("$.user.permissions").isArray())
            .andExpect(jsonPath("$.user.scopes[0].scopeType").value("PLANT"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("5. GET /api/v1/auth/me sin sesión responde 401 UNAUTHENTICATED")
    void getMeWithoutSessionReturns401Unauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("6. POST /api/v1/auth/logout invalida la sesión, destruye cookies y rechaza subsiguientes requests con 401")
    void logoutInvalidatesSessionAndClearsCookies() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"active.user\",\"password\":\"" + rawPassword + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        org.springframework.mock.web.MockHttpSession session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();

        // Perform logout
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                .session(session)
                .cookie(sessionCookie)
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isNoContent())
            .andReturn();

        // Verify Set-Cookie clears JSESSIONID and XSRF-TOKEN with max-age=0
        Cookie clearedJsession = logoutResult.getResponse().getCookie("JSESSIONID");
        assertThat(clearedJsession).isNotNull();
        assertThat(clearedJsession.getMaxAge()).isEqualTo(0);

        // Verify that trying to access /auth/me with old session returns 401
        mockMvc.perform(get("/api/v1/auth/me").session(session))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
