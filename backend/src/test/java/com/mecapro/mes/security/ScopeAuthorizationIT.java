package com.mecapro.mes.security;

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
import com.mecapro.mes.organization.infrastructure.AreaRepository;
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

class ScopeAuthorizationIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PlantRepository plantRepository;

    @Autowired
    private AreaRepository areaRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    private MockMvc mockMvc;
    private Plant planta2;
    private Plant planta4;
    private Area areaMecanizado;
    private Area areaHidraulica;

    private final String password = "Password123!";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();

        Instant now = Instant.now();
        Company company = companyRepository.findByCode("CMP-SCOPE-01")
            .orElseGet(() -> companyRepository.save(new Company(UUID.randomUUID(), "CMP-SCOPE-01", "Meca-PRO Scope Testing S.A.", null, true, now, now)));

        planta2 = plantRepository.findByCompanyIdAndCode(company.getId(), "PL-02")
            .orElseGet(() -> plantRepository.save(new Plant(UUID.randomUUID(), company, "PL-02", "Planta 2", null, null, PlantStatus.ACTIVA, now, now)));

        planta4 = plantRepository.findByCompanyIdAndCode(company.getId(), "PL-04")
            .orElseGet(() -> plantRepository.save(new Plant(UUID.randomUUID(), company, "PL-04", "Planta 4", null, null, PlantStatus.ACTIVA, now, now)));

        areaMecanizado = areaRepository.findByPlantIdAndCode(planta2.getId(), "ARE-MEC")
            .orElseGet(() -> areaRepository.save(new Area(UUID.randomUUID(), planta2, "ARE-MEC", "Mecanizado P2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now)));

        areaHidraulica = areaRepository.findByPlantIdAndCode(planta2.getId(), "ARE-HID")
            .orElseGet(() -> areaRepository.save(new Area(UUID.randomUUID(), planta2, "ARE-HID", "Hidraulica P2", AreaType.HIDRAULICA, AreaStatus.ACTIVA, now, now)));

        Permission permPlantaVer = permissionRepository.findByCode("PLANTA_VER")
            .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), "PLANTA_VER", "Ver Planta", null, "ORGANIZACION", now)));

        Permission permAreaVer = permissionRepository.findByCode("AREA_VER")
            .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), "AREA_VER", "Ver Area", null, "ORGANIZACION", now)));

        Role supervisorRole = roleRepository.findByCode("SUPERVISOR_TEST")
            .orElseGet(() -> {
                Role r = new Role(UUID.randomUUID(), "SUPERVISOR_TEST", "Supervisor Role", null, now);
                r.addPermission(permPlantaVer);
                r.addPermission(permAreaVer);
                return roleRepository.save(r);
            });

        Role roleWithoutPlantaVer = roleRepository.findByCode("NO_PERM_ROLE")
            .orElseGet(() -> roleRepository.save(new Role(UUID.randomUUID(), "NO_PERM_ROLE", "Role without permissions", null, now)));

        // Clean prior test users
        userRepository.findByUsername("supervisor.planta2.test").ifPresent(userRepository::delete);
        userRepository.findByUsername("operario.noperm").ifPresent(userRepository::delete);
        userRepository.findByUsername("gerente.company").ifPresent(userRepository::delete);
        userRepository.findByUsername("operario.mecanizado").ifPresent(userRepository::delete);

        // 1. Supervisor con Scope Planta 2
        User sup2 = new User(UUID.randomUUID(), company, null, "supervisor.planta2.test", passwordEncoder.encode(password), UserStatus.ACTIVE, now, now);
        sup2.addRole(supervisorRole);
        sup2.addScope(UserScope.ofPlant(sup2, planta2, now));
        userRepository.save(sup2);

        // 2. Usuario sin permiso PLANTA_VER pero con Scope Planta 2
        User noPermUser = new User(UUID.randomUUID(), company, null, "operario.noperm", passwordEncoder.encode(password), UserStatus.ACTIVE, now, now);
        noPermUser.addRole(roleWithoutPlantaVer);
        noPermUser.addScope(UserScope.ofPlant(noPermUser, planta2, now));
        userRepository.save(noPermUser);

        // 3. Usuario con Scope COMPANY
        User companyUser = new User(UUID.randomUUID(), company, null, "gerente.company", passwordEncoder.encode(password), UserStatus.ACTIVE, now, now);
        companyUser.addRole(supervisorRole);
        companyUser.addScope(UserScope.ofCompany(companyUser, company, now));
        userRepository.save(companyUser);

        // 4. Usuario con Scope AREA (ARE-MEC)
        User areaUser = new User(UUID.randomUUID(), company, null, "operario.mecanizado", passwordEncoder.encode(password), UserStatus.ACTIVE, now, now);
        areaUser.addRole(supervisorRole);
        areaUser.addScope(UserScope.ofArea(areaUser, areaMecanizado, now));
        userRepository.save(areaUser);
    }

    record SessionHolder(org.springframework.mock.web.MockHttpSession session, Cookie cookie) {}

    private SessionHolder login(String username) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        org.springframework.mock.web.MockHttpSession session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie);
    }

    @Test
    @DisplayName("10. Endpoint protegido sin permiso responde 403 ACCESS_DENIED")
    void userWithoutPermissionReturns403AccessDenied() throws Exception {
        SessionHolder session = login("operario.noperm");

        mockMvc.perform(get("/api/v1/test/scope/plants/" + planta2.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("11. Prueba negativa obligatoria de Scope: Supervisor con Scope en Planta 2 intenta acceder a recurso de Planta 4 -> 403 ACCESS_DENIED")
    void supervisorPlanta2AccessingPlanta4Returns403Forbidden() throws Exception {
        SessionHolder session = login("supervisor.planta2.test");

        // Attempting to access Planta 4 with scope exclusively in Planta 2
        mockMvc.perform(get("/api/v1/test/scope/plants/" + planta4.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Supervisor con Scope Planta 2 accede exitosamente a Planta 2 -> 200 OK")
    void supervisorPlanta2AccessingPlanta2Succeeds() throws Exception {
        SessionHolder session = login("supervisor.planta2.test");

        mockMvc.perform(get("/api/v1/test/scope/plants/" + planta2.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.plantId").value(planta2.getId().toString()))
            .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    @DisplayName("Usuario con Scope COMPANY accede exitosamente a Planta 2 y Planta 4 -> 200 OK")
    void companyScopeUserCanAccessAllPlantsInCompany() throws Exception {
        SessionHolder session = login("gerente.company");

        mockMvc.perform(get("/api/v1/test/scope/plants/" + planta2.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.plantId").value(planta2.getId().toString()));

        mockMvc.perform(get("/api/v1/test/scope/plants/" + planta4.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.plantId").value(planta4.getId().toString()));
    }

    @Test
    @DisplayName("Usuario con Scope AREA accede a su área pero recibe 403 en otra área de la misma planta")
    void areaScopeUserConfinedStrictlyToHisArea() throws Exception {
        SessionHolder session = login("operario.mecanizado");

        // Can access Mecanizado
        mockMvc.perform(get("/api/v1/test/scope/areas/" + areaMecanizado.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.areaId").value(areaMecanizado.getId().toString()));

        // Cannot access Hidraulica in the same plant -> 403 ACCESS_DENIED
        mockMvc.perform(get("/api/v1/test/scope/areas/" + areaHidraulica.getId())
                .session(session.session())
                .cookie(session.cookie()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }
}
