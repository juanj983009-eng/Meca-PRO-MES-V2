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
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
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

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Phase 8 Task 6 — Warehouse Controller REST Contract IT")
class WarehouseControllerIT extends PostgresContainerBase {

    protected static final String TEST_PASSWORD = "Password123!";

    @Autowired protected WebApplicationContext context;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected CompanyRepository companyRepository;
    @Autowired protected PlantRepository plantRepository;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected UserScopeRepository userScopeRepository;
    @Autowired protected ItemRepository itemRepository;
    @Autowired protected WarehouseRepository warehouseRepository;
    @Autowired protected StorageLocationRepository storageLocationRepository;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;
    protected String suffix;
    protected Company company;
    protected Plant plant;
    protected Warehouse warehouse;
    protected StorageLocation locA;
    protected StorageLocation locB;
    protected Item rawItem;
    protected Item trackedItem;
    protected Item fgItem;

    protected User actorUser;
    protected String almacenUsername;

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

        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta Principal", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        warehouse = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plant.getId(), "WH-" + suffix, "Almacén Central",
                WarehouseType.GENERAL, true, now, now
        ));

        locA = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), warehouse.getId(), "LOC-A-" + suffix, "Ubicación A",
                true, now, now
        ));

        locB = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), warehouse.getId(), "LOC-B-" + suffix, "Ubicación B",
                true, now, now
        ));

        rawItem = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "RAW-" + suffix, "Materia Prima Acero", "Barra",
                ItemType.RAW_MATERIAL, "KG", false, BigDecimal.valueOf(10), true, now, now
        ));

        trackedItem = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "TRK-" + suffix, "Eje Loteado", "Eje",
                ItemType.COMPONENT, "UND", true, BigDecimal.valueOf(5), true, now, now
        ));

        fgItem = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "FG-" + suffix, "Producto Terminado", "Final",
                ItemType.FINISHED_GOOD, "UND", true, BigDecimal.valueOf(2), true, now, now
        ));

        // Create Full Warehouse Role
        List<String> permCodes = List.of(
                "ALMACEN_VER", "ALMACEN_RECIBIR", "ALMACEN_DESPACHAR",
                "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR"
        );
        Role roleAlmacen = new Role(UUID.randomUUID(), "ROLE_ALM_TEST_" + suffix, "Almacén Test", null, now);
        for (String c : permCodes) {
            Permission p = permissionRepository.findByCode(c)
                    .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), c, c, null, "WAREHOUSE", now)));
            roleAlmacen.addPermission(p);
        }
        roleAlmacen = roleRepository.save(roleAlmacen);

        almacenUsername = "alm.contract." + suffix;
        actorUser = new User(UUID.randomUUID(), company, null, almacenUsername, passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now);
        actorUser.addRole(roleAlmacen);
        actorUser = userRepository.save(actorUser);
        userScopeRepository.save(UserScope.ofCompany(actorUser, company, now));
    }

    public SessionHolder login() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + almacenUsername + "\",\"password\":\"" + TEST_PASSWORD + "\"}")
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
    @DisplayName("GET /api/v1/warehouse/items: lists items and filters by itemType")
    void listItemsFilter() throws Exception {
        SessionHolder session = login();

        getWithAuth("/api/v1/warehouse/items?itemType=RAW_MATERIAL", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].itemType", is("RAW_MATERIAL")));

        getWithAuth("/api/v1/warehouse/items/" + rawItem.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(rawItem.getId().toString())))
                .andExpect(jsonPath("$.code", is(rawItem.getCode())))
                .andExpect(jsonPath("$.lotTracked", is(false)));
    }

    @Test
    @DisplayName("POST /api/v1/warehouse/items & PUT /api/v1/warehouse/items/{id}: CRUD item contract")
    void createAndUpdateItemContract() throws Exception {
        SessionHolder session = login();

        String createPayload = """
                {
                    "code": "ITM-NEW-%s",
                    "name": "Nuevo Articulo",
                    "description": "Descripcion nueva",
                    "itemType": "RAW_MATERIAL",
                    "unitOfMeasure": "KG",
                    "lotTracked": false,
                    "minStock": 20,
                    "active": true
                }
                """.formatted(suffix);

        MvcResult result = postWithAuth("/api/v1/warehouse/items", createPayload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code", is("ITM-NEW-" + suffix)))
                .andExpect(jsonPath("$.name", is("Nuevo Articulo")))
                .andExpect(jsonPath("$.active", is(true)))
                .andReturn();

        String createdId = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id");

        // Update item name and minStock
        String updatePayload = """
                {
                    "code": "ITM-NEW-%s",
                    "name": "Articulo Renombrado",
                    "description": "Nueva descripcion",
                    "itemType": "RAW_MATERIAL",
                    "unitOfMeasure": "KG",
                    "lotTracked": false,
                    "minStock": 35,
                    "active": true
                }
                """.formatted(suffix);

        putWithAuth("/api/v1/warehouse/items/" + createdId, updatePayload, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Articulo Renombrado")))
                .andExpect(jsonPath("$.minStock", is(35)));

        // Forbidden structural change: lotTracked false -> true produces 400 Bad Request
        String invalidUpdatePayload = """
                {
                    "code": "ITM-NEW-%s",
                    "name": "Articulo Renombrado",
                    "description": "Nueva descripcion",
                    "itemType": "RAW_MATERIAL",
                    "unitOfMeasure": "KG",
                    "lotTracked": true,
                    "minStock": 35,
                    "active": true
                }
                """.formatted(suffix);

        putWithAuth("/api/v1/warehouse/items/" + createdId, invalidUpdatePayload, session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    @Test
    @DisplayName("POST /api/v1/warehouse/warehouses & POST /locations: Master data creation")
    void createWarehouseAndLocation() throws Exception {
        SessionHolder session = login();

        String whPayload = """
                {
                    "plantId": "%s",
                    "code": "WH-NEW-%s",
                    "name": "Almacen Secundario",
                    "warehouseType": "GENERAL"
                }
                """.formatted(plant.getId(), suffix);

        MvcResult whResult = postWithAuth("/api/v1/warehouse/warehouses", whPayload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code", is("WH-NEW-" + suffix)))
                .andReturn();

        String whId = com.jayway.jsonpath.JsonPath.read(whResult.getResponse().getContentAsString(), "$.id");

        String locPayload = """
                {
                    "warehouseId": "%s",
                    "code": "LOC-NEW-%s",
                    "name": "Estanteria 1"
                }
                """.formatted(whId, suffix);

        postWithAuth("/api/v1/warehouse/locations", locPayload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code", is("LOC-NEW-" + suffix)));
    }

    @Test
    @DisplayName("POST /movements/receipts: External receipt generates internal lot, supplierLot preserved")
    void externalReceiptGeneratesAuthoritativeLot() throws Exception {
        SessionHolder session = login();

        String payload = """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 100.0,
                    "supplierLot": "SL-PROV-999",
                    "notes": "Recepcion de proveedor"
                }
                """.formatted(trackedItem.getId(), locA.getId());

        postWithAuth("/api/v1/warehouse/movements/receipts", payload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.movementType", is("RECEIPT")))
                .andExpect(jsonPath("$.movementNumber", org.hamcrest.Matchers.startsWith("MOV-")))
                .andExpect(jsonPath("$.lines", hasSize(1)))
                .andExpect(jsonPath("$.lines[0].quantity", is(100.0)))
                .andExpect(jsonPath("$.lines[0].lotNumber", org.hamcrest.Matchers.startsWith("LOT-")));

        // Verify stock balance now shows 100
        getWithAuth("/api/v1/warehouse/stock?itemId=" + trackedItem.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].quantity", is(100.0)))
                .andExpect(jsonPath("$[0].availableQty", is(100.0)));
    }

    @Test
    @DisplayName("POST /movements/issues: Issue reduces stock; insufficient stock returns 409 CONFLICT")
    void issueStockAndInsufficientStockConflict() throws Exception {
        SessionHolder session = login();

        // Initial credit via receipt
        String recPayload = """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 15.0
                }
                """.formatted(rawItem.getId(), locA.getId());
        postWithAuth("/api/v1/warehouse/movements/receipts", recPayload, session)
                .andExpect(status().isCreated());

        // Issue 5 units
        String issuePayload = """
                {
                    "itemId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 5.0,
                    "notes": "Despacho parcial"
                }
                """.formatted(rawItem.getId(), locA.getId());
        postWithAuth("/api/v1/warehouse/movements/issues", issuePayload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementType", is("ISSUE")))
                .andExpect(jsonPath("$.lines[0].quantity", is(5.0)));

        // Issue 20 units (only 10 remaining) -> 409 CONFLICT
        String excessPayload = """
                {
                    "itemId": "%s",
                    "sourceLocationId": "%s",
                    "quantity": 20.0
                }
                """.formatted(rawItem.getId(), locA.getId());
        postWithAuth("/api/v1/warehouse/movements/issues", excessPayload, session)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("CONFLICT")));
    }

    @Test
    @DisplayName("POST /movements/transfers: Transfer moves stock between locations")
    void transferStockBetweenLocations() throws Exception {
        SessionHolder session = login();

        // Initial credit in LocA
        String recPayload = """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 25.0
                }
                """.formatted(rawItem.getId(), locA.getId());
        postWithAuth("/api/v1/warehouse/movements/receipts", recPayload, session)
                .andExpect(status().isCreated());

        // Transfer 10 from LocA to LocB
        String transferPayload = """
                {
                    "itemId": "%s",
                    "fromLocationId": "%s",
                    "toLocationId": "%s",
                    "quantity": 10.0,
                    "notes": "Reubicacion interna"
                }
                """.formatted(rawItem.getId(), locA.getId(), locB.getId());

        postWithAuth("/api/v1/warehouse/movements/transfers", transferPayload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementType", is("TRANSFER")))
                .andExpect(jsonPath("$.lines[0].fromLocationId", is(locA.getId().toString())))
                .andExpect(jsonPath("$.lines[0].toLocationId", is(locB.getId().toString())))
                .andExpect(jsonPath("$.lines[0].quantity", is(10.0)));
    }

    @Test
    @DisplayName("POST /movements/adjustments: Validation on reason length and successful adjustment")
    void adjustmentsContractAndValidation() throws Exception {
        SessionHolder session = login();

        // Reason < 10 characters -> 400 Bad Request
        String shortReasonPayload = """
                {
                    "adjustmentType": "ADJUSTMENT_IN",
                    "itemId": "%s",
                    "locationId": "%s",
                    "quantity": 10.0,
                    "reason": "Corto"
                }
                """.formatted(rawItem.getId(), locA.getId());
        postWithAuth("/api/v1/warehouse/movements/adjustments", shortReasonPayload, session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));

        // Valid adjustment IN
        String validPayload = """
                {
                    "adjustmentType": "ADJUSTMENT_IN",
                    "itemId": "%s",
                    "locationId": "%s",
                    "quantity": 8.0,
                    "reason": "Inventario ciclico mensual de almacen"
                }
                """.formatted(rawItem.getId(), locA.getId());

        postWithAuth("/api/v1/warehouse/movements/adjustments", validPayload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementType", is("ADJUSTMENT_IN")))
                .andExpect(jsonPath("$.lines[0].quantity", is(8.0)));
    }

    @Test
    @DisplayName("POST /movements/production-receipts: Canonical plural endpoint derives item, HP, and quantity")
    void productionReceiptDerivesItemAndQuantity() throws Exception {
        SessionHolder session = login();

        // Setup production pipeline with QualityRelease
        Instant now = Instant.now();
        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID inspId = UUID.randomUUID();
        UUID releaseId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Area P', 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plant.getId(), "AR-P-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'WS P', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, areaId, "WS-P-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, 'Turno P', '07:00:00', '15:30:00', true, ?)",
                shiftId, company.getId(), "SH-P-" + suffix, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First', 'Last', true, ?, ?)",
                workerId, company.getId(), "W-P-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Dev P', 'TABLET', 'ACTIVE', ?, ?)",
                devId, company.getId(), "DEV-P-" + suffix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc', 50, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, company.getId(), plant.getId(), "WO-P-" + suffix, fgItem.getId(), Timestamp.from(now), actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) VALUES (?, ?, 'HP-01', 1, 50, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, woId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) VALUES (?, ?, 10, 'OP-10', 'TORNEADO', 'Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, 50.000, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, actorUser.getId(), shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, inspected_qty, conforming_qty, nonconforming_qty, result, inspector_user_id, started_at, completed_at, created_at, updated_at, version) VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 50.000, 50.000, 0.000, 'CONFORMING', ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, actorUser.getId(), Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, notes, created_at, version) VALUES (?, ?, ?, 50.000, ?, ?, 'Release conforme', ?, 0)",
                releaseId, inspId, hpId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );

        // POST /api/v1/warehouse/movements/production-receipts
        String payload = """
                {
                    "qualityReleaseId": "%s",
                    "destinationLocationId": "%s",
                    "notes": "Ingreso a almacen de produccion terminada"
                }
                """.formatted(releaseId, locB.getId());

        MvcResult prResult = postWithAuth("/api/v1/warehouse/movements/production-receipts", payload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.movementType", is("PRODUCTION_RECEIPT")))
                .andExpect(jsonPath("$.referenceType", is("QUALITY_RELEASE")))
                .andExpect(jsonPath("$.referenceId", is(releaseId.toString())))
                .andExpect(jsonPath("$.lines", hasSize(1)))
                .andExpect(jsonPath("$.lines[0].itemId", is(fgItem.getId().toString())))
                .andExpect(jsonPath("$.lines[0].quantity", is(50.0)))
                .andExpect(jsonPath("$.lines[0].lotNumber", notNullValue()))
                .andReturn();

        String prLotId = com.jayway.jsonpath.JsonPath.read(prResult.getResponse().getContentAsString(), "$.lines[0].lotId");
        getWithAuth("/api/v1/warehouse/lots/" + prLotId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(prLotId)))
                .andExpect(jsonPath("$.hpId", is(hpId.toString())))
                .andExpect(jsonPath("$.isProductionLot").doesNotExist());

        // Double submit returns 409 CONFLICT
        postWithAuth("/api/v1/warehouse/movements/production-receipts", payload, session)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("CONFLICT")));
    }

    @Test
    @DisplayName("DTO Contract Assertions: strictly audit exact fields and absence of extra fields")
    void dtoContractReflections() {
        // ReceiptRequest
        List<String> receiptFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.ReceiptRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(receiptFields).containsExactlyInAnyOrder("itemId", "destinationLocationId", "quantity", "supplierLot", "notes");
        assertThat(receiptFields).doesNotContain("referenceType", "referenceId", "lotNumber");

        // IssueRequest
        List<String> issueFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.IssueRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(issueFields).containsExactlyInAnyOrder("itemId", "sourceLocationId", "lotId", "quantity", "notes");
        assertThat(issueFields).doesNotContain("referenceType", "referenceId");

        // TransferRequest
        List<String> transferFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.TransferRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(transferFields).contains("fromLocationId", "toLocationId");
        assertThat(transferFields).doesNotContain("sourceLocationId", "destinationLocationId");

        // AdjustmentRequest
        List<String> adjFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.AdjustmentRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(adjFields).contains("adjustmentType");
        assertThat(adjFields).doesNotContain("movementType");

        // CreateItemRequest
        List<String> itemFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.CreateItemRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(itemFields).contains("active");

        // ProductionReceiptRequest
        List<String> prodReceiptFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.ProductionReceiptRequest.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(prodReceiptFields).containsExactlyInAnyOrder("qualityReleaseId", "destinationLocationId", "notes");

        // LotResponse (canonical REST contract: hpId is sole origin authority, no isProductionLot)
        List<String> lotResponseFields = java.util.Arrays.stream(com.mecapro.mes.warehouse.api.dto.LotResponse.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName).toList();
        assertThat(lotResponseFields).containsExactlyInAnyOrder("id", "itemId", "itemCode", "lotNumber", "supplierLot", "hpId", "createdAt");
        assertThat(lotResponseFields).doesNotContain("isProductionLot", "sourceType", "origin");
    }

    @Test
    @DisplayName("GET warehouses, locations, lots, movements details")
    void readDetailEndpoints() throws Exception {
        SessionHolder session = login();

        // GET /warehouses & /warehouses/{id}
        getWithAuth("/api/v1/warehouse/warehouses?plantId=" + plant.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        getWithAuth("/api/v1/warehouse/warehouses/" + warehouse.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(warehouse.getId().toString())))
                .andExpect(jsonPath("$.code", is(warehouse.getCode())));

        // GET /locations & /locations/{id}
        getWithAuth("/api/v1/warehouse/locations?warehouseId=" + warehouse.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));

        getWithAuth("/api/v1/warehouse/locations/" + locA.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(locA.getId().toString())))
                .andExpect(jsonPath("$.code", is(locA.getCode())));

        // Create receipt of tracked item to have lot and movement
        String receiptPayload = """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 20.0,
                    "supplierLot": "SL-DET-1"
                }
                """.formatted(trackedItem.getId(), locA.getId());
        MvcResult recResult = postWithAuth("/api/v1/warehouse/movements/receipts", receiptPayload, session)
                .andExpect(status().isCreated())
                .andReturn();

        String movId = com.jayway.jsonpath.JsonPath.read(recResult.getResponse().getContentAsString(), "$.id");
        String lotId = com.jayway.jsonpath.JsonPath.read(recResult.getResponse().getContentAsString(), "$.lines[0].lotId");

        // GET /lots & /lots/{id}
        getWithAuth("/api/v1/warehouse/lots?itemId=" + trackedItem.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].hpId").value(nullValue()))
                .andExpect(jsonPath("$[0].isProductionLot").doesNotExist());

        getWithAuth("/api/v1/warehouse/lots/" + lotId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(lotId)))
                .andExpect(jsonPath("$.supplierLot", is("SL-DET-1")))
                .andExpect(jsonPath("$.hpId").value(nullValue()))
                .andExpect(jsonPath("$.isProductionLot").doesNotExist());

        // GET /movements & /movements/{id}
        getWithAuth("/api/v1/warehouse/movements?plantId=" + plant.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        getWithAuth("/api/v1/warehouse/movements/" + movId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(movId)))
                .andExpect(jsonPath("$.lines", hasSize(1)));
    }

    @Test
    @DisplayName("GET /stock with filters and low-stock boundary tests")
    void stockFiltersAndLowStockBoundary() throws Exception {
        SessionHolder session = login();

        // Create dedicated item with minStock = 10
        Item itemMin10 = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-MIN10-" + suffix, "Item Min 10", "Desc",
                ItemType.RAW_MATERIAL, "KG", false, BigDecimal.valueOf(10), true, Instant.now(), Instant.now()
        ));

        // Credit 9 units -> lowStock == true (9 < 10)
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 9.0
                }
                """.formatted(itemMin10.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        getWithAuth("/api/v1/warehouse/stock?itemId=" + itemMin10.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity", is(9.0)))
                .andExpect(jsonPath("$[0].lowStock", is(true)));

        // Filter lowStock=true returns it
        getWithAuth("/api/v1/warehouse/stock?itemId=" + itemMin10.getId() + "&lowStock=true", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Credit 1 more unit -> total = 10 -> lowStock == false (10 < 10 is false, equality is NOT low stock)
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 1.0
                }
                """.formatted(itemMin10.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        getWithAuth("/api/v1/warehouse/stock?itemId=" + itemMin10.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity", is(10.0)))
                .andExpect(jsonPath("$[0].lowStock", is(false)));

        // Credit 1 more unit -> total = 11 -> lowStock == false (11 < 10 is false)
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 1.0
                }
                """.formatted(itemMin10.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        getWithAuth("/api/v1/warehouse/stock?itemId=" + itemMin10.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity", is(11.0)))
                .andExpect(jsonPath("$[0].lowStock", is(false)));

        // Item with minStock null -> lowStock is false
        Item itemNullMin = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-NULLMIN-" + suffix, "Item Null Min", "Desc",
                ItemType.RAW_MATERIAL, "KG", false, null, true, Instant.now(), Instant.now()
        ));
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 5.0
                }
                """.formatted(itemNullMin.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        getWithAuth("/api/v1/warehouse/stock?itemId=" + itemNullMin.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lowStock", is(false)));

        // Test locationId and warehouseId filters on GET /stock
        getWithAuth("/api/v1/warehouse/stock?locationId=" + locA.getId() + "&warehouseId=" + warehouse.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("POST /movements/production-consumptions: Allowed types (RAW_MATERIAL) succeed, FINISHED_GOOD rejected")
    void productionConsumptionChecksAllowedItemTypes() throws Exception {
        SessionHolder session = login();
        Instant now = Instant.now();

        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc', 50, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, company.getId(), plant.getId(), "WO-CONS-" + suffix, fgItem.getId(), Timestamp.from(now), actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) VALUES (?, ?, 'HP-C01', 1, 50, 'UND', 'NORMAL', 'IN_PRODUCTION', ?, ?, ?, 0)",
                hpId, woId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );

        // Credit 30 of rawItem
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 30.0
                }
                """.formatted(rawItem.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        // Consuming RAW_MATERIAL into HP succeeds
        postWithAuth("/api/v1/warehouse/movements/production-consumptions", """
                {
                    "hpId": "%s",
                    "sourceLocationId": "%s",
                    "itemId": "%s",
                    "quantity": 5.0,
                    "notes": "Consumo de materia prima para orden"
                }
                """.formatted(hpId, locA.getId(), rawItem.getId()), session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementType", is("PRODUCTION_CONSUMPTION")))
                .andExpect(jsonPath("$.referenceType", is("HP")))
                .andExpect(jsonPath("$.referenceId", is(hpId.toString())))
                .andExpect(jsonPath("$.lines[0].quantity", is(5.0)));

        // Credit fgItem
        postWithAuth("/api/v1/warehouse/movements/receipts", """
                {
                    "itemId": "%s",
                    "destinationLocationId": "%s",
                    "quantity": 10.0
                }
                """.formatted(fgItem.getId(), locA.getId()), session)
                .andExpect(status().isCreated());

        // Consuming FINISHED_GOOD into HP is rejected (400 Bad Request)
        postWithAuth("/api/v1/warehouse/movements/production-consumptions", """
                {
                    "hpId": "%s",
                    "sourceLocationId": "%s",
                    "itemId": "%s",
                    "quantity": 2.0
                }
                """.formatted(hpId, locA.getId(), fgItem.getId()), session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    @Test
    @DisplayName("CreateItemRequest active field: createItemActiveTrue -> 201 and active true")
    void createItemActiveTrue() throws Exception {
        SessionHolder session = login();

        String payload = """
                {
                    "code": "ITM-ACT-%s",
                    "name": "Articulo Activo Inicial",
                    "description": "Desc",
                    "itemType": "COMPONENT",
                    "unitOfMeasure": "UND",
                    "lotTracked": false,
                    "active": true
                }
                """.formatted(suffix);

        postWithAuth("/api/v1/warehouse/items", payload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active", is(true)));
    }

    @Test
    @DisplayName("CreateItemRequest active field: createItemActiveFalse -> 201 and active false")
    void createItemActiveFalse() throws Exception {
        SessionHolder session = login();

        String payload = """
                {
                    "code": "ITM-INACT-%s",
                    "name": "Articulo Inactivo Inicial",
                    "description": "Desc",
                    "itemType": "COMPONENT",
                    "unitOfMeasure": "UND",
                    "lotTracked": false,
                    "active": false
                }
                """.formatted(suffix);

        postWithAuth("/api/v1/warehouse/items", payload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active", is(false)));
    }

    @Test
    @DisplayName("CreateItemRequest active field: createItemMissingActive -> 400")
    void createItemMissingActive() throws Exception {
        SessionHolder session = login();

        String payload = """
                {
                    "code": "ITM-NOACT-%s",
                    "name": "Articulo Sin Active",
                    "description": "Desc",
                    "itemType": "COMPONENT",
                    "unitOfMeasure": "UND",
                    "lotTracked": false
                }
                """.formatted(suffix);

        postWithAuth("/api/v1/warehouse/items", payload, session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    @Test
    @DisplayName("CreateItemRequest active field: createItemNullActive -> 400")
    void createItemNullActive() throws Exception {
        SessionHolder session = login();

        String payload = """
                {
                    "code": "ITM-NULLACT-%s",
                    "name": "Articulo Null Active",
                    "description": "Desc",
                    "itemType": "COMPONENT",
                    "unitOfMeasure": "UND",
                    "lotTracked": false,
                    "active": null
                }
                """.formatted(suffix);

        postWithAuth("/api/v1/warehouse/items", payload, session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    // ==========================================
    // SECTION 14: PENDING PRODUCTION RELEASES CONTRACT TESTS
    // ==========================================

    private record ReleaseTestFixture(UUID releaseId, UUID hpId, UUID woId, UUID inspId, BigDecimal qty, Instant releasedAt) {}

    private ReleaseTestFixture insertQualityRelease(String hpCode, BigDecimal qty, Instant releasedAt) {
        Instant now = Instant.now();
        UUID areaId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID inspId = UUID.randomUUID();
        UUID releaseId = UUID.randomUUID();

        UUID workerId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Area P', 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plant.getId(), "AR-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'WS P', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, areaId, "WS-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, 'Turno P', '07:00:00', '15:30:00', true, ?)",
                shiftId, company.getId(), "SH-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First', 'Last', true, ?, ?)",
                workerId, company.getId(), "W-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Dev P', 'TABLET', 'ACTIVE', ?, ?)",
                devId, company.getId(), "DEV-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc OT Contrato', 100, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, company.getId(), plant.getId(), "WO-CTR-" + UUID.randomUUID().toString().substring(0, 8), fgItem.getId(),
                Timestamp.from(now), actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, 1, 100, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, woId, hpCode, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                "VALUES (?, ?, 10, 'OP-CTR', 'TORNEADO', 'Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, actorUser.getId(), shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), qty, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, inspected_qty, conforming_qty, nonconforming_qty, result, inspector_user_id, started_at, completed_at, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', ?, ?, 0.000, 'CONFORMING', ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, qty, qty, actorUser.getId(), Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, notes, created_at, version) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'Release conforme test', ?, 0)",
                releaseId, inspId, hpId, qty, actorUser.getId(), Timestamp.from(releasedAt), Timestamp.from(now)
        );

        return new ReleaseTestFixture(releaseId, hpId, woId, inspId, qty, releasedAt);
    }

    private ReleaseTestFixture insertSecondQualityReleaseOnSameHp(UUID hpId, BigDecimal qty, Instant releasedAt) {
        Instant now = Instant.now();
        UUID areaId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID inspId = UUID.randomUUID();
        UUID releaseId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Area P2', 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plant.getId(), "AR2-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, 'WS P2', 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, areaId, "WS2-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, 'Turno P2', '07:00:00', '15:30:00', true, ?)",
                shiftId, company.getId(), "SH2-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First2', 'Last2', true, ?, ?)",
                workerId, company.getId(), "W2-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Dev P2', 'TABLET', 'ACTIVE', ?, ?)",
                devId, company.getId(), "DEV2-" + UUID.randomUUID().toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                "VALUES (?, ?, 20, 'OP-CTR-2', 'TORNEADO', 'Desc 2', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, ?, CURRENT_DATE, 2, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, actorUser.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, actorUser.getId(), shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), qty, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, inspected_qty, conforming_qty, nonconforming_qty, result, inspector_user_id, started_at, completed_at, created_at, updated_at, version) " +
                "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', ?, ?, 0.000, 'CONFORMING', ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, qty, qty, actorUser.getId(), Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, notes, created_at, version) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'Release 2 conforme test', ?, 0)",
                releaseId, inspId, hpId, qty, actorUser.getId(), Timestamp.from(releasedAt), Timestamp.from(now)
        );

        return new ReleaseTestFixture(releaseId, hpId, null, inspId, qty, releasedAt);
    }

    @Test
    @DisplayName("A. releasedQualityAppearsAsPendingProductionRelease: quality release appears in pending feed")
    void releasedQualityAppearsAsPendingProductionRelease() throws Exception {
        SessionHolder session = login();
        ReleaseTestFixture fixture = insertQualityRelease("HP-CTR-A", new BigDecimal("25.000"), Instant.now().minusSeconds(120));

        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(fixture.releaseId())).exists())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].releasedQty".formatted(fixture.releaseId())).value(25.0));
    }

    @Test
    @DisplayName("B. alreadyReceivedQualityReleaseDoesNotAppear: release with existing PRODUCTION_RECEIPT movement is excluded")
    void alreadyReceivedQualityReleaseDoesNotAppear() throws Exception {
        SessionHolder session = login();
        ReleaseTestFixture fixture = insertQualityRelease("HP-CTR-B", new BigDecimal("30.000"), Instant.now().minusSeconds(300));

        // Mark as already received by posting production receipt
        String payload = """
                {
                    "qualityReleaseId": "%s",
                    "destinationLocationId": "%s",
                    "notes": "Recepcionado para prueba B"
                }
                """.formatted(fixture.releaseId(), locB.getId());

        postWithAuth("/api/v1/warehouse/movements/production-receipts", payload, session)
                .andExpect(status().isCreated());

        // Pending feed must NOT contain this release
        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(fixture.releaseId())).doesNotExist());
    }

    @Test
    @DisplayName("C. twoReleasesSameHpPendingAppearSeparately: multiple releases on the same HP appear as distinct items")
    void twoReleasesSameHpPendingAppearSeparately() throws Exception {
        SessionHolder session = login();
        ReleaseTestFixture rel1 = insertQualityRelease("HP-CTR-C", new BigDecimal("15.000"), Instant.now().minusSeconds(200));
        ReleaseTestFixture rel2 = insertSecondQualityReleaseOnSameHp(rel1.hpId(), new BigDecimal("35.000"), Instant.now().minusSeconds(100));

        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(rel1.releaseId())).exists())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].releasedQty".formatted(rel1.releaseId())).value(15.0))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(rel2.releaseId())).exists())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].releasedQty".formatted(rel2.releaseId())).value(35.0));
    }

    @Test
    @DisplayName("D. afterProductionReceiptReleaseDisappearsFromPending: lifecycle transition from pending to received")
    void afterProductionReceiptReleaseDisappearsFromPending() throws Exception {
        SessionHolder session = login();
        ReleaseTestFixture fixture = insertQualityRelease("HP-CTR-D", new BigDecimal("40.000"), Instant.now().minusSeconds(60));

        // First verify it IS pending
        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(fixture.releaseId())).exists());

        // Perform production receipt
        String payload = """
                {
                    "qualityReleaseId": "%s",
                    "destinationLocationId": "%s",
                    "notes": "Recepcionando D"
                }
                """.formatted(fixture.releaseId(), locB.getId());

        postWithAuth("/api/v1/warehouse/movements/production-receipts", payload, session)
                .andExpect(status().isCreated());

        // Now verify it has disappeared from pending
        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')]".formatted(fixture.releaseId())).doesNotExist());
    }

    @Test
    @DisplayName("E. responseDerivesItemHpWorkOrderAndQuantityCorrectly: complete DTO field assertions")
    void responseDerivesItemHpWorkOrderAndQuantityCorrectly() throws Exception {
        SessionHolder session = login();
        ReleaseTestFixture fixture = insertQualityRelease("HP-CTR-E", new BigDecimal("12.500"), Instant.now().minusSeconds(50));

        getWithAuth("/api/v1/warehouse/production-releases/pending", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].qualityReleaseId".formatted(fixture.releaseId())).value(fixture.releaseId().toString()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].releasedQty".formatted(fixture.releaseId())).value(12.5))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].releasedAt".formatted(fixture.releaseId())).exists())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].hpId".formatted(fixture.releaseId())).value(fixture.hpId().toString()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].hpCode".formatted(fixture.releaseId())).value("HP-CTR-E"))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].workOrderId".formatted(fixture.releaseId())).value(fixture.woId().toString()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].workOrderCode".formatted(fixture.releaseId())).exists())
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].itemId".formatted(fixture.releaseId())).value(fgItem.getId().toString()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].itemCode".formatted(fixture.releaseId())).value(fgItem.getCode()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].itemName".formatted(fixture.releaseId())).value(fgItem.getName()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].unitOfMeasure".formatted(fixture.releaseId())).value(fgItem.getUnitOfMeasure()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].plantId".formatted(fixture.releaseId())).value(plant.getId().toString()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].plantCode".formatted(fixture.releaseId())).value(plant.getCode()))
                .andExpect(jsonPath("$[?(@.qualityReleaseId == '%s')].plantName".formatted(fixture.releaseId())).value(plant.getName()));
    }
}
