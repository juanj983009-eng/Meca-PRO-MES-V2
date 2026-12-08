package com.mecapro.mes.production.api;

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
import com.mecapro.mes.production.application.HpService;
import com.mecapro.mes.production.application.OperationService;
import com.mecapro.mes.production.application.WorkOrderService;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.CustomerStatus;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public abstract class ProductionApiBaseIT extends PostgresContainerBase {

    protected static final String TEST_PASSWORD = "Password123!";

    @Autowired protected WebApplicationContext context;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected Clock clock;

    @Autowired protected CompanyRepository companyRepository;
    @Autowired protected PlantRepository plantRepository;
    @Autowired protected AreaRepository areaRepository;
    @Autowired protected CapabilityRepository capabilityRepository;

    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected UserScopeRepository userScopeRepository;

    @Autowired protected CustomerRepository customerRepository;
    @Autowired protected WorkOrderRepository workOrderRepository;
    @Autowired protected ItemRepository itemRepository;
    @Autowired protected HpRepository hpRepository;
    @Autowired protected OperationRepository operationRepository;

    @Autowired protected WorkOrderService workOrderService;
    @Autowired protected HpService hpService;
    @Autowired protected OperationService operationService;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Item item;
    protected Plant plant2;
    protected Plant plant4;
    protected Area areaMec2;
    protected Capability capTorno;
    protected Capability capFresa;
    protected Customer customer;

    protected String adminUsername;
    protected String supervisorPlant2Username;
    protected String supervisorPlant4Username;
    protected String operarioArea2Username;
    protected String noPermUsername;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void baseSetUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Base " + suffix, "Item de prueba",
                ItemType.FINISHED_GOOD, "UND", false, java.math.BigDecimal.ZERO, true, now, now
        ));

        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL2-" + suffix, "Planta 2", "Planta 2 Desc", "Loc 2",
                PlantStatus.ACTIVA, now, now
        ));

        plant4 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL4-" + suffix, "Planta 4", "Planta 4 Desc", "Loc 4",
                PlantStatus.ACTIVA, now, now
        ));

        areaMec2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "ARE-MEC-" + suffix, "Area Mecanizado P2",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        capTorno = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-TORNO-" + suffix, "Torneado CNC", "Capacidad Torno", now
        ));

        capFresa = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-FRESA-" + suffix, "Fresado 4 Ejes", "Capacidad Fresa", now
        ));

        customer = customerRepository.save(new Customer(
                UUID.randomUUID(), company, "CLI-" + suffix, "Cliente Minero " + suffix, "RUC-" + suffix,
                CustomerStatus.ACTIVE, now, now
        ));

        // Create Permissions
        List<Permission> allProdPerms = new ArrayList<>();
        allProdPerms.add(getOrCreatePermission("ORDEN_TRABAJO_VER", "Ver OT", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("ORDEN_TRABAJO_CREAR", "Crear OT", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("ORDEN_TRABAJO_EDITAR", "Editar OT", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("ORDEN_TRABAJO_CONFIRMAR", "Confirmar OT", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("ORDEN_TRABAJO_CANCELAR", "Cancelar OT", "PRODUCTION"));

        allProdPerms.add(getOrCreatePermission("HP_VER", "Ver HP", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("HP_CREAR", "Crear HP", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("HP_EDITAR", "Editar HP", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("HP_PRIORIZAR", "Priorizar HP", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("HP_CANCELAR", "Cancelar HP", "PRODUCTION"));

        allProdPerms.add(getOrCreatePermission("OPERACION_VER", "Ver Operacion", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("OPERACION_CREAR", "Crear Operacion", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("OPERACION_EDITAR", "Editar Operacion", "PRODUCTION"));
        allProdPerms.add(getOrCreatePermission("OPERACION_CANCELAR", "Cancelar Operacion", "PRODUCTION"));

        Permission permClienteVer = getOrCreatePermission("CLIENTE_VER", "Ver Cliente", "PRODUCTION");
        Permission permClienteGest = getOrCreatePermission("CLIENTE_GESTIONAR", "Gestionar Cliente", "PRODUCTION");
        allProdPerms.add(permClienteVer);

        // Role with all permissions including CLIENTE_GESTIONAR
        Role roleAdmin = new Role(UUID.randomUUID(), "ROLE_ADMIN_" + suffix, "Admin Role", null, now);
        for (Permission p : allProdPerms) {
            roleAdmin.addPermission(p);
        }
        roleAdmin.addPermission(permClienteGest);
        roleAdmin = roleRepository.save(roleAdmin);

        // Supervisor role: all production permissions + CLIENTE_VER, but NOT CLIENTE_GESTIONAR
        Role roleSupervisor = new Role(UUID.randomUUID(), "ROLE_SUP_" + suffix, "Supervisor Role", null, now);
        for (Permission p : allProdPerms) {
            roleSupervisor.addPermission(p);
        }
        roleSupervisor = roleRepository.save(roleSupervisor);

        // Role with no permissions
        Role roleNoPerm = roleRepository.save(new Role(UUID.randomUUID(), "ROLE_NO_PERM_" + suffix, "No Perm Role", null, now));

        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // Admin: Company Scope
        adminUsername = "admin." + suffix;
        User userAdmin = new User(UUID.randomUUID(), company, null, adminUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        userAdmin.addRole(roleAdmin);
        userAdmin = userRepository.save(userAdmin);
        userScopeRepository.save(UserScope.ofCompany(userAdmin, company, now));

        // Supervisor Plant 2: Plant Scope PL-02
        supervisorPlant2Username = "sup.pl2." + suffix;
        User userSup2 = new User(UUID.randomUUID(), company, null, supervisorPlant2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userSup2.addRole(roleSupervisor);
        userSup2 = userRepository.save(userSup2);
        userScopeRepository.save(UserScope.ofPlant(userSup2, plant2, now));

        // Supervisor Plant 4: Plant Scope PL-04
        supervisorPlant4Username = "sup.pl4." + suffix;
        User userSup4 = new User(UUID.randomUUID(), company, null, supervisorPlant4Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userSup4.addRole(roleSupervisor);
        userSup4 = userRepository.save(userSup4);
        userScopeRepository.save(UserScope.ofPlant(userSup4, plant4, now));

        // Operario Area: Area Scope in Plant 2
        operarioArea2Username = "op.area." + suffix;
        User userArea = new User(UUID.randomUUID(), company, null, operarioArea2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userArea.addRole(roleSupervisor);
        userArea = userRepository.save(userArea);
        userScopeRepository.save(UserScope.ofArea(userArea, areaMec2, now));

        // User without permissions
        noPermUsername = "user.noperm." + suffix;
        User userNoPerm = new User(UUID.randomUUID(), company, null, noPermUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        userNoPerm.addRole(roleNoPerm);
        userNoPerm = userRepository.save(userNoPerm);
        userScopeRepository.save(UserScope.ofPlant(userNoPerm, plant2, now));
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

    public ResultActions patchWithAuth(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(patch(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions postWithoutCsrf(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(post(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions patchWithoutCsrf(String url, String json, SessionHolder session) throws Exception {
        return mockMvc.perform(patch(url)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions getUnauthenticated(String url) throws Exception {
        return mockMvc.perform(get(url)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    public ResultActions postUnauthenticated(String url, String json) throws Exception {
        return mockMvc.perform(post(url)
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
}
