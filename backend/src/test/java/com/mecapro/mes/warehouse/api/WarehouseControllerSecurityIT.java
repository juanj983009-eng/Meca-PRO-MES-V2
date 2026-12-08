package com.mecapro.mes.warehouse.api;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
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
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Phase 8 Task 6 — Warehouse Controller Security & Authorization IT")
class WarehouseControllerSecurityIT extends PostgresContainerBase {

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
    @Autowired protected ItemRepository itemRepository;
    @Autowired protected WarehouseRepository warehouseRepository;
    @Autowired protected StorageLocationRepository storageLocationRepository;
    @Autowired protected org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Plant plant2;
    protected Plant plant4;
    protected Area area2;

    protected Item itemPl2;
    protected Warehouse whPl2;
    protected StorageLocation locPl2;
    protected Warehouse whPl4;
    protected StorageLocation locPl4;

    // Test Users
    protected String almacenUser;
    protected String supervisorUser;
    protected String jefeProdUser;
    protected String analistaProdUser;
    protected String calidadUser;
    protected String calidadOnlyUser;
    protected String sigUser;
    protected String adminUser;
    protected String operarioUser;
    protected String mantenimientoUser;

    // Scope Users
    protected String plant2AlmacenUser;
    protected String plant4AlmacenUser;
    protected String areaOnlyAlmacenUser;

    // Single permission users for segregation test
    protected String onlyRecibirUser;
    protected String onlyDespacharUser;
    protected String onlyTransferirUser;
    protected String onlyAjustarUser;

    public record SessionHolder(MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        suffix = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL2-" + suffix, "Planta 2", "Desc", "Loc 2",
                PlantStatus.ACTIVA, now, now
        ));

        plant4 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL4-" + suffix, "Planta 4", "Desc", "Loc 4",
                PlantStatus.ACTIVA, now, now
        ));

        area2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "ARE2-" + suffix, "Area 2",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        itemPl2 = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Sec", "Desc",
                ItemType.RAW_MATERIAL, "KG", false, BigDecimal.valueOf(10), true, now, now
        ));

        whPl2 = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plant2.getId(), "WH-PL2-" + suffix, "Almacen Pl2",
                WarehouseType.GENERAL, true, now, now
        ));

        locPl2 = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), whPl2.getId(), "LOC-PL2-" + suffix, "Loc Pl2",
                true, now, now
        ));

        whPl4 = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plant4.getId(), "WH-PL4-" + suffix, "Almacen Pl4",
                WarehouseType.GENERAL, true, now, now
        ));

        locPl4 = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), whPl4.getId(), "LOC-PL4-" + suffix, "Loc Pl4",
                true, now, now
        ));

        // Create Permissions
        Permission pAlmVer = getOrCreatePermission("ALMACEN_VER", "Ver almacén", "WAREHOUSE");
        Permission pAlmRec = getOrCreatePermission("ALMACEN_RECIBIR", "Recibir almacén", "WAREHOUSE");
        Permission pAlmDes = getOrCreatePermission("ALMACEN_DESPACHAR", "Despachar almacén", "WAREHOUSE");
        Permission pAlmTra = getOrCreatePermission("ALMACEN_TRANSFERIR", "Transferir almacén", "WAREHOUSE");
        Permission pAlmAju = getOrCreatePermission("ALMACEN_AJUSTAR", "Ajustar almacén", "WAREHOUSE");
        Permission pItmGes = getOrCreatePermission("ITEM_GESTIONAR", "Gestionar ítems", "WAREHOUSE");
        Permission pAlmGes = getOrCreatePermission("ALMACEN_GESTIONAR", "Gestionar almacenes", "WAREHOUSE");

        // Roles
        Role roleAlmacen = createRole("ROLE_ALM_" + suffix, "Almacen",
                List.of(pAlmVer, pAlmRec, pAlmDes, pAlmTra, pAlmAju, pItmGes, pAlmGes), now);

        Role roleSupervisor = createRole("ROLE_SUP_" + suffix, "Supervisor", List.of(pAlmVer), now);
        Role roleJefeProd = createRole("ROLE_JEF_" + suffix, "Jefe Prod", List.of(pAlmVer), now);
        Role roleAnalistaProd = createRole("ROLE_ANA_" + suffix, "Analista Prod", List.of(pAlmVer), now);
        Role roleCalidad = createRole("ROLE_CAL_" + suffix, "Calidad", List.of(pAlmVer), now);
        Role roleSig = createRole("ROLE_SIG_" + suffix, "SIG", List.of(pAlmVer), now);

        // Administrator receives read & master data, NO operational mutations
        Role roleAdmin = createRole("ROLE_ADM_" + suffix, "Admin", List.of(pAlmVer, pItmGes, pAlmGes), now);

        // Operario & Mantenimiento: NO warehouse permissions
        Role roleOperario = createRole("ROLE_OP_" + suffix, "Operario", List.of(), now);
        Role roleMantenimiento = createRole("ROLE_MAN_" + suffix, "Mantenimiento", List.of(), now);

        // Segregation roles
        Role roleOnlyRec = createRole("ROLE_REC_" + suffix, "Only Recibir", List.of(pAlmVer, pAlmRec), now);
        Role roleOnlyDes = createRole("ROLE_DES_" + suffix, "Only Despachar", List.of(pAlmVer, pAlmDes), now);
        Role roleOnlyTra = createRole("ROLE_TRA_" + suffix, "Only Transferir", List.of(pAlmVer, pAlmTra), now);
        Role roleOnlyAju = createRole("ROLE_AJU_" + suffix, "Only Ajustar", List.of(pAlmVer, pAlmAju), now);

        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // Setup Users
        almacenUser = "alm." + suffix;
        createUserWithScope(almacenUser, roleAlmacen, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        supervisorUser = "sup." + suffix;
        createUserWithScope(supervisorUser, roleSupervisor, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        jefeProdUser = "jef." + suffix;
        createUserWithScope(jefeProdUser, roleJefeProd, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        analistaProdUser = "ana." + suffix;
        createUserWithScope(analistaProdUser, roleAnalistaProd, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        calidadUser = "cal." + suffix;
        createUserWithScope(calidadUser, roleCalidad, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        sigUser = "sig." + suffix;
        createUserWithScope(sigUser, roleSig, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        adminUser = "admin." + suffix;
        createUserWithScope(adminUser, roleAdmin, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        operarioUser = "op." + suffix;
        createUserWithScope(operarioUser, roleOperario, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        mantenimientoUser = "man." + suffix;
        createUserWithScope(mantenimientoUser, roleMantenimiento, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        // Scope specific users (all have roleAlmacen)
        plant2AlmacenUser = "alm.pl2." + suffix;
        createUserWithScope(plant2AlmacenUser, roleAlmacen, encodedPwd, now, ScopeType.PLANT, null, plant2.getId(), null);

        plant4AlmacenUser = "alm.pl4." + suffix;
        createUserWithScope(plant4AlmacenUser, roleAlmacen, encodedPwd, now, ScopeType.PLANT, null, plant4.getId(), null);

        areaOnlyAlmacenUser = "alm.are2." + suffix;
        createUserWithScope(areaOnlyAlmacenUser, roleAlmacen, encodedPwd, now, ScopeType.AREA, null, null, area2.getId());

        // Single permission users
        onlyRecibirUser = "rec." + suffix;
        createUserWithScope(onlyRecibirUser, roleOnlyRec, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        onlyDespacharUser = "des." + suffix;
        createUserWithScope(onlyDespacharUser, roleOnlyDes, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        onlyTransferirUser = "tra." + suffix;
        createUserWithScope(onlyTransferirUser, roleOnlyTra, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        onlyAjustarUser = "aju." + suffix;
        createUserWithScope(onlyAjustarUser, roleOnlyAju, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);

        Permission pCalVer = getOrCreatePermission("CALIDAD_VER", "Ver calidad", "QUALITY");
        Role roleOnlyCalVer = createRole("ROLE_CALVER_" + suffix, "Only Calidad Ver", List.of(pCalVer), now);
        calidadOnlyUser = "calonly." + suffix;
        createUserWithScope(calidadOnlyUser, roleOnlyCalVer, encodedPwd, now, ScopeType.COMPANY, company.getId(), null, null);
    }

    private Role createRole(String code, String name, List<Permission> permissions, Instant now) {
        Role role = new Role(UUID.randomUUID(), code, name, null, now);
        for (Permission p : permissions) {
            role.addPermission(p);
        }
        return roleRepository.save(role);
    }

    private User createUserWithScope(String username, Role role, String pwd, Instant now,
                                     ScopeType scopeType, UUID companyId, UUID plantId, UUID areaId) {
        User user = new User(UUID.randomUUID(), company, null, username, pwd, UserStatus.ACTIVE, now, now);
        user.addRole(role);
        User saved = userRepository.save(user);

        if (scopeType == ScopeType.COMPANY) {
            userScopeRepository.save(UserScope.ofCompany(saved, company, now));
        } else if (scopeType == ScopeType.PLANT) {
            Plant p = plantRepository.findById(plantId).orElseThrow();
            userScopeRepository.save(UserScope.ofPlant(saved, p, now));
        } else if (scopeType == ScopeType.AREA) {
            Area a = areaRepository.findById(areaId).orElseThrow();
            userScopeRepository.save(UserScope.ofArea(saved, a, now));
        }
        return saved;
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

    // ==========================================
    // 1. AUTHENTICATION & CSRF
    // ==========================================

    @Nested
    @DisplayName("1. Authentication & CSRF Controls")
    class AuthAndCsrfTests {

        @Test
        @DisplayName("Anonymous request to GET /items returns 401 UNAUTHENTICATED")
        void anonymousGetReturns401() throws Exception {
            mockMvc.perform(get("/api/v1/warehouse/items")
                            .accept(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("POST request without CSRF token returns 403 ACCESS_DENIED")
        void postWithoutCsrfReturns403() throws Exception {
            SessionHolder session = login(almacenUser);
            mockMvc.perform(post("/api/v1/warehouse/items")
                            .session(session.session())
                            .cookie(session.sessionCookie())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"X\",\"name\":\"X\",\"itemType\":\"RAW_MATERIAL\",\"unitOfMeasure\":\"KG\",\"lotTracked\":false}")
                            .accept(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    // ==========================================
    // 2. READ ENDPOINT PERMISSIONS
    // ==========================================

    @Nested
    @DisplayName("2. Read Permissions (ALMACEN_VER)")
    class ReadPermissionsTests {

        @Test
        @DisplayName("ALMACEN, SUPERVISOR, JEFE_PRODUCCION, ANALISTA_PRODUCCION, CALIDAD, SIG, ADMIN return 200 OK")
        void authorizedRolesCanRead() throws Exception {
            List<String> authorizedUsers = List.of(
                    almacenUser, supervisorUser, jefeProdUser, analistaProdUser, calidadUser, sigUser, adminUser
            );

            for (String username : authorizedUsers) {
                SessionHolder session = login(username);
                getWithAuth("/api/v1/warehouse/items", session)
                        .andExpect(status().isOk());
                getWithAuth("/api/v1/warehouse/warehouses", session)
                        .andExpect(status().isOk());
                getWithAuth("/api/v1/warehouse/stock", session)
                        .andExpect(status().isOk());
                getWithAuth("/api/v1/warehouse/lots", session)
                        .andExpect(status().isOk());
                getWithAuth("/api/v1/warehouse/movements", session)
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("OPERARIO without ALMACEN_VER returns 403 ACCESS_DENIED")
        void operarioReturns403() throws Exception {
            SessionHolder session = login(operarioUser);
            getWithAuth("/api/v1/warehouse/items", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("MANTENIMIENTO without ALMACEN_VER returns 403 ACCESS_DENIED")
        void mantenimientoReturns403() throws Exception {
            SessionHolder session = login(mantenimientoUser);
            getWithAuth("/api/v1/warehouse/items", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    // ==========================================
    // 3. SCOPE AUTHORIZATION (COMPANY, PLANT, AREA)
    // ==========================================

    @Nested
    @DisplayName("3. Scope Authorization Controls")
    class ScopeAuthorizationTests {

        @Test
        @DisplayName("COMPANY scope user can read warehouses and locations across plants")
        void companyScopeCanAccess() throws Exception {
            SessionHolder session = login(almacenUser);
            getWithAuth("/api/v1/warehouse/warehouses/" + whPl2.getId(), session)
                    .andExpect(status().isOk());
            getWithAuth("/api/v1/warehouse/warehouses/" + whPl4.getId(), session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("PLANT scope user can access own plant warehouse (200) but denied for other plant warehouse (403)")
        void plantScopeBoundaryEnforced() throws Exception {
            SessionHolder pl2Session = login(plant2AlmacenUser);

            // Accessing own plant warehouse succeeds
            getWithAuth("/api/v1/warehouse/warehouses/" + whPl2.getId(), pl2Session)
                    .andExpect(status().isOk());

            // Accessing plant 4 warehouse is forbidden
            getWithAuth("/api/v1/warehouse/warehouses/" + whPl4.getId(), pl2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("AREA-only user is strictly DENIED 403 on Warehouse endpoints even if Area is in Plant 2")
        void areaOnlyScopeDenied403() throws Exception {
            SessionHolder areaSession = login(areaOnlyAlmacenUser);

            getWithAuth("/api/v1/warehouse/items", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            getWithAuth("/api/v1/warehouse/warehouses", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            getWithAuth("/api/v1/warehouse/warehouses/" + whPl2.getId(), areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            getWithAuth("/api/v1/warehouse/stock", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    // ==========================================
    // 4. MUTATION PERMISSIONS & ADMINISTRADOR BEHAVIOR
    // ==========================================

    @Nested
    @DisplayName("4. Mutation Permissions & Admin Separation")
    class MutationPermissionsTests {

        @Test
        @DisplayName("ADMINISTRADOR has ITEM_GESTIONAR and ALMACEN_GESTIONAR (201) but NO physical movement mutation bypass (403)")
        void adminMasterDataAllowedPhysicalMutationsDenied() throws Exception {
            SessionHolder adminSession = login(adminUser);

            // Master data POST item succeeds (201)
            String itemPayload = """
                    {
                        "code": "ITM-ADM-%s",
                        "name": "Item Admin Created",
                        "itemType": "RAW_MATERIAL",
                        "unitOfMeasure": "KG",
                        "lotTracked": false,
                        "minStock": 5,
                        "active": true
                    }
                    """.formatted(suffix);
            postWithAuth("/api/v1/warehouse/items", itemPayload, adminSession)
                    .andExpect(status().isCreated());

            // Master data POST warehouse succeeds (201)
            String whPayload = """
                    {
                        "plantId": "%s",
                        "code": "WH-ADM-%s",
                        "name": "Admin Warehouse",
                        "warehouseType": "GENERAL"
                    }
                    """.formatted(plant2.getId(), suffix);
            postWithAuth("/api/v1/warehouse/warehouses", whPayload, adminSession)
                    .andExpect(status().isCreated());

            // Operational physical movements: Receipts -> 403 ACCESS_DENIED
            String receiptPayload = """
                    {
                        "itemId": "%s",
                        "destinationLocationId": "%s",
                        "quantity": 10.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/receipts", receiptPayload, adminSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Operational physical movements: Issues -> 403 ACCESS_DENIED
            String issuePayload = """
                    {
                        "itemId": "%s",
                        "sourceLocationId": "%s",
                        "quantity": 5.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/issues", issuePayload, adminSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Operational physical movements: Transfers -> 403 ACCESS_DENIED
            String transferPayload = """
                    {
                        "itemId": "%s",
                        "fromLocationId": "%s",
                        "toLocationId": "%s",
                        "quantity": 1.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/transfers", transferPayload, adminSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Operational physical movements: Adjustments -> 403 ACCESS_DENIED
            String adjustPayload = """
                    {
                        "adjustmentType": "ADJUSTMENT_IN",
                        "itemId": "%s",
                        "locationId": "%s",
                        "quantity": 10.0,
                        "reason": "Ajuste anual de inventario"
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/adjustments", adjustPayload, adminSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Read-only role SUPERVISOR fails 403 on all mutations")
        void supervisorFailsAllMutations() throws Exception {
            SessionHolder supSession = login(supervisorUser);

            String itemPayload = """
                    {
                        "code": "ITM-SUP-%s",
                        "name": "Item Sup",
                        "itemType": "RAW_MATERIAL",
                        "unitOfMeasure": "KG",
                        "lotTracked": false,
                        "active": true
                    }
                    """.formatted(suffix);
            postWithAuth("/api/v1/warehouse/items", itemPayload, supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            String receiptPayload = """
                    {
                        "itemId": "%s",
                        "destinationLocationId": "%s",
                        "quantity": 10.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/receipts", receiptPayload, supSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Permission segregation: ALMACEN_RECIBIR does not grant transfer or issue")
        void permissionSegregationRecibir() throws Exception {
            SessionHolder recSession = login(onlyRecibirUser);

            // Receipt succeeds (or reaches domain check)
            String receiptPayload = """
                    {
                        "itemId": "%s",
                        "destinationLocationId": "%s",
                        "quantity": 10.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/receipts", receiptPayload, recSession)
                    .andExpect(status().isCreated());

            // Transfer fails 403
            String transferPayload = """
                    {
                        "itemId": "%s",
                        "fromLocationId": "%s",
                        "toLocationId": "%s",
                        "quantity": 1.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/transfers", transferPayload, recSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Issue fails 403
            String issuePayload = """
                    {
                        "itemId": "%s",
                        "sourceLocationId": "%s",
                        "quantity": 1.0
                    }
                    """.formatted(itemPl2.getId(), locPl2.getId());
            postWithAuth("/api/v1/warehouse/movements/issues", issuePayload, recSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("Pending Production Releases Read Security Tests (Section 13)")
    class PendingProductionReleasesSecurityTests {

        @Test
        @DisplayName("A. ALMACEN_RECIBIR + COMPANY scope returns 200")
        void testAlmacenRecibirCompanyScope() throws Exception {
            SessionHolder session = login(almacenUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("B. ALMACEN_RECIBIR + correct PLANT scope returns 200")
        void testAlmacenRecibirCorrectPlantScope() throws Exception {
            SessionHolder session = login(plant2AlmacenUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("C. wrong PLANT scope: release in plant4 is not visible to plant2 user, but visible to plant4 user")
        void testWrongPlantScopeNoCrossLeak() throws Exception {
            Instant now = Instant.now();
            UUID woId = UUID.randomUUID();
            UUID hpId = UUID.randomUUID();
            UUID opId = UUID.randomUUID();
            UUID schId = UUID.randomUUID();
            UUID execId = UUID.randomUUID();
            UUID inspId = UUID.randomUUID();
            UUID releaseId = UUID.randomUUID();
            User user = userRepository.findByUsername(almacenUser).orElseThrow();

            UUID areaId = UUID.randomUUID();
            UUID wsId = UUID.randomUUID();
            UUID shiftId = UUID.randomUUID();

            UUID workerId = UUID.randomUUID();
            UUID devId = UUID.randomUUID();

            jdbcTemplate.update(
                    "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Area P4', 'MECANIZADO', 'ACTIVA', ?, ?)",
                    areaId, plant4.getId(), "AR-P4-" + UUID.randomUUID().toString().substring(0, 8), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'WS P4', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                    wsId, areaId, "WS-P4-" + UUID.randomUUID().toString().substring(0, 8), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, 'Turno P4', '07:00:00', '15:30:00', true, ?)",
                    shiftId, company.getId(), "SH-P4-" + UUID.randomUUID().toString().substring(0, 8), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First4', 'Last4', true, ?, ?)",
                    workerId, company.getId(), "W-P4-" + UUID.randomUUID().toString().substring(0, 8), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Dev P4', 'TABLET', 'ACTIVE', ?, ?)",
                    devId, company.getId(), "DEV-P4-" + UUID.randomUUID().toString().substring(0, 8), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );

            jdbcTemplate.update(
                    "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                    "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc', 20, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                    woId, company.getId(), plant4.getId(), "WO-PL4-" + suffix, itemPl2.getId(),
                    java.sql.Timestamp.from(now), user.getId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                    "VALUES (?, ?, 'HP-PL4', 1, 20, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                    hpId, woId, user.getId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                    "VALUES (?, ?, 10, 'OP-PL4', 'TORNEADO', 'Desc', 'COMPLETED', ?, ?, ?, 0)",
                    opId, hpId, user.getId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                    "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                    schId, opId, wsId, shiftId, user.getId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                    "VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, 20.000, 'COMPLETED', ?, ?, 0)",
                    execId, opId, schId, wsId, devId, workerId, user.getId(), shiftId, java.sql.Timestamp.from(now.minusSeconds(3600)), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, inspected_qty, conforming_qty, nonconforming_qty, result, inspector_user_id, started_at, completed_at, created_at, updated_at, version) " +
                    "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 20.000, 20.000, 0.000, 'CONFORMING', ?, ?, ?, ?, ?, 0)",
                    inspId, hpId, execId, user.getId(), java.sql.Timestamp.from(now.minusSeconds(1800)), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
            jdbcTemplate.update(
                    "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, notes, created_at, version) " +
                    "VALUES (?, ?, ?, 20.000, ?, ?, 'Release Pl4', ?, 0)",
                    releaseId, inspId, hpId, user.getId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );

            // Plant 2 user cannot see plant 4 release
            SessionHolder pl2Session = login(plant2AlmacenUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", pl2Session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(releaseId)).doesNotExist());

            // Plant 4 user sees plant 4 release
            SessionHolder pl4Session = login(plant4AlmacenUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", pl4Session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(releaseId)).exists());
        }

        @Test
        @DisplayName("D. AREA-only scope returns 403 Forbidden")
        void testAreaOnlyScopeForbidden() throws Exception {
            SessionHolder session = login(areaOnlyAlmacenUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("E. ALMACEN_VER without ALMACEN_RECIBIR returns 403 Forbidden")
        void testAlmacenVerWithoutAlmacenRecibirForbidden() throws Exception {
            SessionHolder session = login(supervisorUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("F. CALIDAD_VER without ALMACEN_RECIBIR returns 403 Forbidden")
        void testCalidadVerWithoutAlmacenRecibirForbidden() throws Exception {
            SessionHolder session = login(calidadOnlyUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("G. ADMINISTRADOR without ALMACEN_RECIBIR returns 403 Forbidden (no role bypass)")
        void testAdminWithoutAlmacenRecibirForbidden() throws Exception {
            SessionHolder session = login(adminUser);
            getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }
}
