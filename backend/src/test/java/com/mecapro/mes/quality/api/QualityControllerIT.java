package com.mecapro.mes.quality.api;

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
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 7 — Quality Controller Functional End-to-End IT")
class QualityControllerIT extends PostgresContainerBase {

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
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected MockMvc mockMvc;

    protected String suffix;
    protected Company company;
    protected Plant plant;
    protected Area area;
    protected User userCalidad;

    protected UUID hpId;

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
                UUID.randomUUID(), company, "PL-" + suffix, "Planta QL", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        area = areaRepository.save(new Area(
                UUID.randomUUID(), plant, "ARE-" + suffix, "Area Mec",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        Permission pCalidadVer = getOrCreatePermission("CALIDAD_VER", "Ver calidad", "QUALITY");
        Permission pCalidadInsp = getOrCreatePermission("CALIDAD_INSPECCIONAR", "Inspeccionar calidad", "QUALITY");
        Permission pCalidadLib = getOrCreatePermission("CALIDAD_LIBERAR", "Liberar calidad", "QUALITY");
        Permission pNcCrear = getOrCreatePermission("NC_CREAR", "Crear NC", "QUALITY");
        Permission pNcDisponer = getOrCreatePermission("NC_DISPONER", "Disponer NC", "QUALITY");

        Role roleCalidad = new Role(UUID.randomUUID(), "ROLE_CALIDAD_" + suffix, "Calidad", null, now);
        roleCalidad.addPermission(pCalidadVer);
        roleCalidad.addPermission(pCalidadInsp);
        roleCalidad.addPermission(pCalidadLib);
        roleCalidad.addPermission(pNcCrear);
        roleCalidad.addPermission(pNcDisponer);
        roleCalidad = roleRepository.save(roleCalidad);

        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);
        userCalidad = new User(UUID.randomUUID(), company, null, "calidad." + suffix, encodedPwd, UserStatus.ACTIVE, now, now);
        userCalidad.addRole(roleCalidad);
        userCalidad = userRepository.save(userCalidad);
        userScopeRepository.save(UserScope.ofPlant(userCalidad, plant, now));

        // Create HP pipeline in plant
        UUID woId = UUID.randomUUID();
        hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item Quality', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, company.getId(), "ITM-QC-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                wsId, area.getId(), "WS-" + wsId.toString().substring(0, 8), "WS", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, company.getId(), "SH-" + shiftId.toString().substring(0, 8), "Turno", Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'Desc', 10, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, company.getId(), plant.getId(), "WO-" + woId.toString().substring(0, 8), itemId, Timestamp.from(now), userCalidad.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) VALUES (?, ?, ?, 1, 10, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, woId, "HP-" + hpId.toString().substring(0, 8), userCalidad.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) VALUES (?, ?, 10, 'OP-10', 'TORNEADO', 'Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, userCalidad.getId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, userCalidad.getId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        UUID devId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'TABLET', 'ACTIVE', ?, ?)",
                devId, company.getId(), "DEV-" + devId.toString().substring(0, 8), "Dev", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, 'First', 'Last', true, ?, ?)",
                workerId, company.getId(), "W-" + workerId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, 10.000, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, userCalidad.getId(), shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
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

    @Test
    @DisplayName("Complete Quality HTTP workflow: Queue -> Start -> Complete -> NC -> Rework -> Release")
    void fullQualityWorkflow() throws Exception {
        SessionHolder session = login(userCalidad.getUsername());

        // 1. Queue query
        getWithAuth("/api/v1/quality/queue?plantId=" + plant.getId(), session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].hpId").value(hpId.toString()))
                .andExpect(jsonPath("$[0].qualityState").value("WAITING_INSPECTION"));

        // 2. Start inspection
        String startPayload = """
                {
                    "hpId": "%s"
                }
                """.formatted(hpId);

        MvcResult startResult = postWithAuth("/api/v1/quality/inspections", startPayload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.hpId").value(hpId.toString()))
                .andReturn();

        String inspectionId = com.jayway.jsonpath.JsonPath.read(startResult.getResponse().getContentAsString(), "$.id");

        // 3. Active inspection query returns 200
        getWithAuth("/api/v1/quality/hps/" + hpId + "/active-inspection", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inspectionId))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 4. Complete inspection with 8 conforming, 2 nonconforming and 1 measurement
        String completePayload = """
                {
                    "inspectedQty": 10.000,
                    "conformingQty": 8.000,
                    "nonconformingQty": 2.000,
                    "observations": "8 conforming, 2 non-conforming",
                    "measurements": [
                        {
                            "characteristic": "Diametro",
                            "measurementType": "NUMERIC",
                            "nominalValue": 50.000,
                            "toleranceMin": 49.950,
                            "toleranceMax": 50.050,
                            "measuredValue": 50.010,
                            "conforming": true,
                            "notes": "OK"
                        }
                    ]
                }
                """;

        postWithAuth("/api/v1/quality/inspections/" + inspectionId + "/complete", completePayload, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inspectionId))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.result").value("PARTIALLY_CONFORMING"))
                .andExpect(jsonPath("$.inspectedQty").value(10.0))
                .andExpect(jsonPath("$.conformingQty").value(8.0))
                .andExpect(jsonPath("$.nonconformingQty").value(2.0))
                .andExpect(jsonPath("$.measurements", hasSize(1)));

        // 5. Active inspection query now returns 404
        getWithAuth("/api/v1/quality/hps/" + hpId + "/active-inspection", session)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 6. Create NonConformity for the 2 defective units
        String ncPayload = """
                {
                    "affectedQty": 2.000,
                    "defectCode": "DIMENSION_FUERA_TOLERANCIA",
                    "description": "Diametro fuera de rango por 0.08mm"
                }
                """;

        MvcResult ncResult = postWithAuth("/api/v1/quality/inspections/" + inspectionId + "/non-conformities", ncPayload, session)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.affectedQty").value(2.0))
                .andExpect(jsonPath("$.disposition").value("PENDING"))
                .andReturn();

        String ncId = com.jayway.jsonpath.JsonPath.read(ncResult.getResponse().getContentAsString(), "$.id");

        // 7. Query NCs of inspection
        getWithAuth("/api/v1/quality/inspections/" + inspectionId + "/non-conformities", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ncId));

        // 8. Query NC detail
        getWithAuth("/api/v1/quality/non-conformities/" + ncId, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ncId))
                .andExpect(jsonPath("$.disposition").value("PENDING"));

        // 9. Dispose NC as REWORK
        String dispositionPayload = """
                {
                    "disposition": "REWORK",
                    "reworkDescription": "Repasado en torno de precision",
                    "estimatedMinutes": 25
                }
                """;

        postWithAuth("/api/v1/quality/non-conformities/" + ncId + "/disposition", dispositionPayload, session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ncId))
                .andExpect(jsonPath("$.disposition").value("REWORK"))
                .andExpect(jsonPath("$.reworkCycle").isNotEmpty())
                .andExpect(jsonPath("$.reworkCycle.cycleNumber").value(1));

        // 10. Issue Release for the 8 conforming units
        String releasePayload = """
                {
                    "notes": "Liberacion parcial de 8 unidades aptas"
                }
                """;

        postWithAuth("/api/v1/quality/inspections/" + inspectionId + "/release", releasePayload, session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inspectionId").value(inspectionId))
                .andExpect(jsonPath("$.releasedQty").value(8.0));

        // 11. Double release returns 409 CONFLICT
        postWithAuth("/api/v1/quality/inspections/" + inspectionId + "/release", releasePayload, session)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // 12. Query HP summary: 8 released, rework in progress
        getWithAuth("/api/v1/quality/hps/" + hpId + "/summary", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hpId").value(hpId.toString()))
                .andExpect(jsonPath("$.qualityState").value("IN_REWORK"))
                .andExpect(jsonPath("$.totalReleasedQty").value(8.0))
                .andExpect(jsonPath("$.reworkCyclesCount").value(1));

        // 13. Query inspection history
        getWithAuth("/api/v1/quality/hps/" + hpId + "/inspections", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(inspectionId))
                .andExpect(jsonPath("$[0].released").value(true));
    }
}
