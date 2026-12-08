package com.mecapro.mes.resources;

import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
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
import com.mecapro.mes.resources.api.dto.AssignWorkstationRequest;
import com.mecapro.mes.resources.api.dto.DeviceDetailDto;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.application.DeviceService;
import com.mecapro.mes.resources.domain.ConcurrentResourceMutationException;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 11 — DeviceService Scope Isolation, Option A & Concurrency IT")
class DeviceServiceIsolationIT extends PostgresContainerBase {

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
    private RoleRepository roleRepository;
    @Autowired
    private PermissionRepository permissionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private DeviceService deviceService;
    @Autowired
    private UserDetailsService userDetailsService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mockMvc;

    private Company companyA;
    private Company companyB;
    private Plant plantA;
    private Plant plantB;
    private Area areaA1;
    private Area areaA2;
    private Area areaB1;
    private Workstation wsA1;
    private Workstation wsA1Free;
    private Workstation wsA2;
    private Workstation wsB1;
    private Workstation wsB1Free;
    private Workstation wsCompB;
    private Device devicePlantA;
    private Device deviceAreaA2;
    private Device devicePlantB;
    private Device deviceUnassignedA;
    private Device deviceCompanyB;

    private String companyAUser;
    private String plantAUser;
    private String areaA1User;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();

        companyA = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-DA-" + suffix, "Company Dev A", null, true, now, now));
        companyB = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-DB-" + suffix, "Company Dev B", null, true, now, now));

        plantA = plantRepository.save(new Plant(
                UUID.randomUUID(), companyA, "PL-DA-" + suffix, "Plant A", null, null, PlantStatus.ACTIVA, now, now));
        plantB = plantRepository.save(new Plant(
                UUID.randomUUID(), companyA, "PL-DB-" + suffix, "Plant B", null, null, PlantStatus.ACTIVA, now, now));
        Plant plantCompB = plantRepository.save(new Plant(
                UUID.randomUUID(), companyB, "PL-DC-" + suffix, "Plant Comp B", null, null, PlantStatus.ACTIVA, now, now));

        areaA1 = areaRepository.save(new Area(
                UUID.randomUUID(), plantA, "AR-DA1-" + suffix, "Area A1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
        areaA2 = areaRepository.save(new Area(
                UUID.randomUUID(), plantA, "AR-DA2-" + suffix, "Area A2", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
        areaB1 = areaRepository.save(new Area(
                UUID.randomUUID(), plantB, "AR-DB1-" + suffix, "Area B1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));
        Area areaCompB = areaRepository.save(new Area(
                UUID.randomUUID(), plantCompB, "AR-DC1-" + suffix, "Area Comp B", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now));

        wsA1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaA1, "WS-DA1-" + suffix, "WS A1", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        wsA1Free = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaA1, "WS-DA1F-" + suffix, "WS A1 Free", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        wsA2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaA2, "WS-DA2-" + suffix, "WS A2", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        wsB1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaB1, "WS-DB1-" + suffix, "WS B1", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        wsB1Free = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaB1, "WS-DB1F-" + suffix, "WS B1 Free", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        wsCompB = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaCompB, "WS-DC1-" + suffix, "WS Comp B", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));

        devicePlantA = deviceRepository.save(new Device(
                UUID.randomUUID(), companyA, "DEV-A1-" + suffix, "Device Plant A", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));
        deviceAssignmentRepository.save(DeviceAssignment.create(devicePlantA, wsA1, "seed", "system", now));

        deviceAreaA2 = deviceRepository.save(new Device(
                UUID.randomUUID(), companyA, "DEV-A2-" + suffix, "Device Area A2", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));
        deviceAssignmentRepository.save(DeviceAssignment.create(deviceAreaA2, wsA2, "seed", "system", now));

        devicePlantB = deviceRepository.save(new Device(
                UUID.randomUUID(), companyA, "DEV-B1-" + suffix, "Device Plant B", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));
        deviceAssignmentRepository.save(DeviceAssignment.create(devicePlantB, wsB1, "seed", "system", now));

        deviceUnassignedA = deviceRepository.save(new Device(
                UUID.randomUUID(), companyA, "DEV-UN-" + suffix, "Device Unassigned A", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));

        deviceCompanyB = deviceRepository.save(new Device(
                UUID.randomUUID(), companyB, "DEV-CB-" + suffix, "Device Company B", DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now));
        deviceAssignmentRepository.save(DeviceAssignment.create(deviceCompanyB, wsCompB, "seed", "system", now));

        Permission devView = ensurePermission("DISPOSITIVO_VER", "Ver dispositivos", "RESOURCES", now);
        Permission devManage = ensurePermission("DISPOSITIVO_GESTIONAR", "Gestionar dispositivos", "RESOURCES", now);
        Permission devAssign = ensurePermission("DISPOSITIVO_ASIGNAR_ESTACION", "Asignar dispositivo a estacion", "RESOURCES", now);

        Role devRole = ensureRoleWithPermissions("DEV_ISO_ROLE_" + suffix, "Dev Iso Role", List.of(devView, devManage, devAssign), now);

        companyAUser = "dev.compa." + suffix;
        User uCompany = new User(UUID.randomUUID(), companyA, null, companyAUser, passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        uCompany.addRole(devRole);
        uCompany.addScope(new UserScope(UUID.randomUUID(), uCompany, ScopeType.COMPANY, companyA, null, null, now));
        userRepository.save(uCompany);

        plantAUser = "dev.planta." + suffix;
        User uPlant = new User(UUID.randomUUID(), companyA, null, plantAUser, passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        uPlant.addRole(devRole);
        uPlant.addScope(new UserScope(UUID.randomUUID(), uPlant, ScopeType.PLANT, null, plantA, null, now));
        userRepository.save(uPlant);

        areaA1User = "dev.areaa1." + suffix;
        User uArea = new User(UUID.randomUUID(), companyA, null, areaA1User, passwordEncoder.encode("Secret123!"), UserStatus.ACTIVE, now, now);
        uArea.addRole(devRole);
        uArea.addScope(new UserScope(UUID.randomUUID(), uArea, ScopeType.AREA, null, null, areaA1, now));
        userRepository.save(uArea);
    }

    @Test
    @DisplayName("assignWorkstation: rechaza cross-company, cross-plant, cross-area y sin asignar para PLANT/AREA sin mutar ni auditar")
    void assignWorkstation_enforcesCompanyOriginDestinationAndUnassignedOptionA() throws Exception {
        SessionContext companyAuth = login(companyAUser, "Secret123!");
        SessionContext plantAuth = login(plantAUser, "Secret123!");
        SessionContext areaAuth = login(areaA1User, "Secret123!");

        long auditBeforeA = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId()).size();
        long auditBeforeB = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyB.getId()).size();

        // 1. PLANT A -> device de empresa B -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceCompanyB.getId() + "/assign-workstation"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Cross company"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isForbidden());
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(deviceCompanyB.getId())
                .orElseThrow().getWorkstation().getId()).isEqualTo(wsCompB.getId());

        // 2. PLANT A -> device en PLANT B -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantB.getId() + "/assign-workstation"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Cross plant"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isForbidden());
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(devicePlantB.getId())
                .orElseThrow().getWorkstation().getId()).isEqualTo(wsB1.getId());

        // 3. PLANT A y AREA A1 -> device sin asignar -> 403 (Opción A: solo COMPANY estricto)
        mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceUnassignedA.getId() + "/assign-workstation"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Unassigned by plant"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceUnassignedA.getId() + "/assign-workstation"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Unassigned by area"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isForbidden());
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(deviceUnassignedA.getId())).isEmpty();

        // 4. AREA A1 -> device en AREA A2 -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceAreaA2.getId() + "/assign-workstation"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Cross area"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isForbidden());
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(deviceAreaA2.getId())
                .orElseThrow().getWorkstation().getId()).isEqualTo(wsA2.getId());

        // 5. COMPANY A -> device de empresa A hacia estación de empresa B -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/assign-workstation"), companyAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Target foreign company"}
                                """.formatted(wsCompB.getId())))
                .andExpect(status().isForbidden());

        // Ningún AuditLog generado tras rechazos
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId())).hasSize((int) auditBeforeA);
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyB.getId())).hasSize((int) auditBeforeB);

        // 6. Positivo: COMPANY A asigna dispositivo sin asignar a wsA1Free -> 200
        mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceUnassignedA.getId() + "/assign-workstation"), companyAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Initial company assign"}
                                """.formatted(wsA1Free.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentWorkstation.id").value(wsA1Free.getId().toString()));
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(deviceUnassignedA.getId())
                .orElseThrow().getWorkstation().getId()).isEqualTo(wsA1Free.getId());

        // 7. Positivo: AREA A1 reasigna deviceUnassignedA (ahora en AREA A1) a wsA1Free -> ya en wsA1Free, o reasigna devicePlantA a otra wsA1
        // Liberar wsA1 moviendo devicePlantA? Creamos wsA1Second en areaA1
        Workstation wsA1Second = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaA1, "WS-DA1S-" + UUID.randomUUID().toString().substring(0, 4),
                "WS A1 Second", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Instant.now(), Instant.now()));
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/assign-workstation"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"workstationId":"%s","reason":"Same area move"}
                                """.formatted(wsA1Second.getId())))
                .andExpect(status().isOk());
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId()))
                .anyMatch(l -> l.getAction() == AuditAction.DEVICE_ASSIGNED && l.getEntityId().equals(devicePlantA.getId()));
    }

    @Test
    @DisplayName("Credenciales y createDevice: rechaza fuera de alcance y sin asignar para PLANT/AREA sin mutar hash ni auditar")
    void credentialsAndCreateDevice_enforceScopeAndPreserveHashAndAudit() throws Exception {
        SessionContext companyAuth = login(companyAUser, "Secret123!");
        SessionContext plantAuth = login(plantAUser, "Secret123!");
        SessionContext areaAuth = login(areaA1User, "Secret123!");

        // Provisionar devicePlantB como COMPANY A (o seeded) para tener hash conocido que no debe cambiar
        String initialBHash = deviceRepository.findById(devicePlantB.getId()).orElseThrow().getTokenHash();
        long auditBefore = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId()).size();

        // 1. PLANT A y AREA A1 no pueden crear dispositivos sin asignar (Opción A) -> 403
        mockMvc.perform(withAuth(post("/api/v1/devices"), plantAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","code":"DEV-DENY-P","name":"Denied","deviceType":"TABLET"}
                                """.formatted(companyA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(withAuth(post("/api/v1/devices"), areaAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyId":"%s","code":"DEV-DENY-A","name":"Denied","deviceType":"TABLET"}
                                """.formatted(companyA.getId())))
                .andExpect(status().isForbidden());
        assertThat(deviceRepository.findByCompanyIdAndCode(companyA.getId(), "DEV-DENY-P")).isEmpty();

        // 2. PLANT A -> provision/rotate/revoke sobre devicePlantB y deviceUnassignedA -> 403
        for (UUID forbiddenId : List.of(devicePlantB.getId(), deviceUnassignedA.getId(), deviceCompanyB.getId())) {
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/provision"), plantAuth))
                    .andExpect(status().isForbidden());
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/rotate-token"), plantAuth))
                    .andExpect(status().isForbidden());
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/revoke-token"), plantAuth))
                    .andExpect(status().isForbidden());
        }

        // 3. AREA A1 -> provision/rotate/revoke sobre deviceAreaA2 y deviceUnassignedA -> 403
        for (UUID forbiddenId : List.of(deviceAreaA2.getId(), deviceUnassignedA.getId())) {
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/provision"), areaAuth))
                    .andExpect(status().isForbidden());
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/rotate-token"), areaAuth))
                    .andExpect(status().isForbidden());
            mockMvc.perform(withAuth(post("/api/v1/devices/" + forbiddenId + "/revoke-token"), areaAuth))
                    .andExpect(status().isForbidden());
        }

        assertThat(deviceRepository.findById(devicePlantB.getId()).orElseThrow().getTokenHash()).isEqualTo(initialBHash);
        assertThat(deviceRepository.findById(deviceUnassignedA.getId()).orElseThrow().getTokenHash()).isNull();
        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId())).hasSize((int) auditBefore);

        // 4. Positivo: COMPANY A provisiona deviceUnassignedA sin filtrar token en AuditLog
        MvcResult provUnassigned = mockMvc.perform(withAuth(post("/api/v1/devices/" + deviceUnassignedA.getId() + "/provision"), companyAuth))
                .andExpect(status().isOk())
                .andReturn();
        String rawUnassignedToken = com.jayway.jsonpath.JsonPath.read(provUnassigned.getResponse().getContentAsString(), "$.deviceToken");
        assertThat(rawUnassignedToken).isNotBlank();

        // 5. Positivo: AREA A1 provisiona, rota y revoca devicePlantA (en AREA A1) sin filtrar token en AuditLog
        MvcResult provA1 = mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/provision"), areaAuth))
                .andExpect(status().isOk())
                .andReturn();
        String rawA1Token = com.jayway.jsonpath.JsonPath.read(provA1.getResponse().getContentAsString(), "$.deviceToken");
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/rotate-token"), plantAuth))
                .andExpect(status().isOk());
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/revoke-token"), plantAuth))
                .andExpect(status().isNoContent());

        Device reloadedA1 = deviceRepository.findById(devicePlantA.getId()).orElseThrow();
        assertThat(reloadedA1.getTokenHash()).isNull();
        assertThat(reloadedA1.getStatus()).isEqualTo(DeviceStatus.REVOKED);

        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId());
        assertThat(logs).noneMatch(l -> l.getSummary().contains(rawUnassignedToken)
                || l.getSummary().contains(rawA1Token)
                || l.getMetadataJson().values().stream().anyMatch(v -> String.valueOf(v).contains(rawA1Token)));
    }

    @Test
    @DisplayName("listDevices: COMPANY ve asignados+sin asignar de su empresa; PLANT solo su planta; AREA solo su área")
    void listDevices_filtersStrictlyByCompanyPlantAreaAndOptionA() throws Exception {
        SessionContext companyAuth = login(companyAUser, "Secret123!");
        SessionContext plantAuth = login(plantAUser, "Secret123!");
        SessionContext areaAuth = login(areaA1User, "Secret123!");

        mockMvc.perform(withAuth(get("/api/v1/devices"), companyAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(devicePlantA.getCode())))
                .andExpect(jsonPath("$[*].code", hasItem(deviceAreaA2.getCode())))
                .andExpect(jsonPath("$[*].code", hasItem(devicePlantB.getCode())))
                .andExpect(jsonPath("$[*].code", hasItem(deviceUnassignedA.getCode())))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceCompanyB.getCode()))));

        mockMvc.perform(withAuth(get("/api/v1/devices"), plantAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(devicePlantA.getCode())))
                .andExpect(jsonPath("$[*].code", hasItem(deviceAreaA2.getCode())))
                .andExpect(jsonPath("$[*].code", not(hasItem(devicePlantB.getCode()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceUnassignedA.getCode()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceCompanyB.getCode()))));

        mockMvc.perform(withAuth(get("/api/v1/devices"), areaAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(devicePlantA.getCode())))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceAreaA2.getCode()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(devicePlantB.getCode()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceUnassignedA.getCode()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(deviceCompanyB.getCode()))));
    }

    @Test
    @DisplayName("Concurrencia: reasignación a PLANT B frente a rotateToken de PLANT A fuerza el lock sobre wsA1, identifica ambos PIDs y preserva invariantes")
    void concurrentReassignAndRotateToken_preservesLockOrderAndScopeInvariants() throws Exception {
        SessionContext companySession = login(companyAUser, "Secret123!");
        // Provisionar inicialmente para poder rotar
        mockMvc.perform(withAuth(post("/api/v1/devices/" + devicePlantA.getId() + "/provision"), companySession))
                .andExpect(status().isOk());

        Authentication companyAuth = buildAuth(companyAUser);
        Authentication plantAuth = buildAuth(plantAUser);

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CountDownLatch wsLocked = new CountDownLatch(1);
        CountDownLatch releaseWs = new CountDownLatch(1);
        AtomicInteger holderPid = new AtomicInteger(-1);
        AtomicInteger task1Pid = new AtomicInteger(-1);
        AtomicInteger task2Pid = new AtomicInteger(-1);
        AtomicReference<Throwable> holderError = new AtomicReference<>();

        Future<?> holderFuture = pool.submit(() -> {
            try {
                txTemplate.executeWithoutResult(status -> {
                    jdbcTemplate.queryForObject(
                            "SELECT id FROM app.workstations WHERE id = ? FOR UPDATE",
                            UUID.class, wsA1.getId()
                    );
                    Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                    holderPid.set(pid != null ? pid : -1);
                    wsLocked.countDown();
                    try {
                        assertThat(releaseWs.await(10, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            } catch (Throwable t) {
                holderError.set(t);
                wsLocked.countDown();
            }
        });

        DeviceDetailDto reassignResult = null;
        DeviceProvisionResponse rotateResult = null;
        Throwable reassignError = null;
        Throwable rotateError = null;

        try {
            assertThat(wsLocked.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(holderError.get()).isNull();
            assertThat(holderPid.get()).isPositive();

            Callable<DeviceDetailDto> reassignTask = () -> txTemplate.execute(status -> {
                Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                task1Pid.set(pid != null ? pid : -1);
                return deviceService.assignWorkstation(
                        companyAuth,
                        devicePlantA.getId(),
                        new AssignWorkstationRequest(wsB1Free.getId(), "Concurrent move to plant B")
                );
            });

            Callable<DeviceProvisionResponse> rotateTask = () -> txTemplate.execute(status -> {
                Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                task2Pid.set(pid != null ? pid : -1);
                return deviceService.rotateToken(plantAuth, devicePlantA.getId());
            });

            Future<DeviceDetailDto> reassignFuture = pool.submit(reassignTask);
            Future<DeviceProvisionResponse> rotateFuture = pool.submit(rotateTask);

            // Confirmar en PostgreSQL que AMBAS conexiones participantes (task1Pid y task2Pid)
            // están bloqueadas directa o transitivamente por holderPid sobre wsA1
            awaitBothTasksBlockedByHolder(holderPid.get(), task1Pid, task2Pid, reassignFuture, rotateFuture);
            assertThat(task1Pid.get()).isNotEqualTo(task2Pid.get());

            releaseWs.countDown();
            holderFuture.get(10, TimeUnit.SECONDS);
            assertThat(holderError.get()).isNull();

            try {
                reassignResult = reassignFuture.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                reassignError = e.getCause();
            }
            try {
                rotateResult = rotateFuture.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                rotateError = e.getCause();
            }
        } finally {
            releaseWs.countDown();
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }

        // Sin deadlocks ni fallos inesperados; assignWorkstation debe haber completado o detectado concurrencia
        if (reassignError != null) {
            assertThat(reassignError).isInstanceOf(ConcurrentResourceMutationException.class);
        } else {
            assertThat(reassignResult).isNotNull();
            assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(devicePlantA.getId())
                    .orElseThrow().getWorkstation().getId()).isEqualTo(wsB1Free.getId());
        }

        if (rotateError != null) {
            assertThat(rotateError)
                    .isInstanceOfAny(AccessDeniedException.class, ConcurrentResourceMutationException.class);
            assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(companyA.getId()))
                    .noneMatch(l -> l.getAction() == AuditAction.DEVICE_TOKEN_ROTATED
                            && l.getEntityId().equals(devicePlantA.getId()));
        } else {
            assertThat(rotateResult).isNotNull();
        }
    }

    private Authentication buildAuth(String username) {
        UserDetails details = userDetailsService.loadUserByUsername(username);
        return UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
    }

    private void awaitBothTasksBlockedByHolder(
            int holderBackendPid,
            AtomicInteger task1Pid,
            AtomicInteger task2Pid,
            Future<?> f1,
            Future<?> f2) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean p1Blocked = false;
        boolean p2Blocked = false;
        while (System.nanoTime() < deadline) {
            int p1 = task1Pid.get();
            int p2 = task2Pid.get();
            if (p1 > 0 && p2 > 0) {
                p1Blocked = isTransitivelyBlockedBy(p1, holderBackendPid);
                p2Blocked = isTransitivelyBlockedBy(p2, holderBackendPid);
                if (p1Blocked && p2Blocked) {
                    return;
                }
            }
            if (f1.isDone() || f2.isDone()) {
                break;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("Timed out waiting for task1Pid=" + task1Pid.get() + " (blocked=" + p1Blocked
                + ") and task2Pid=" + task2Pid.get() + " (blocked=" + p2Blocked + ") to block on holderPid="
                + holderBackendPid);
    }

    private boolean isTransitivelyBlockedBy(int waiterPid, int holderBackendPid) {
        Boolean blocked = jdbcTemplate.queryForObject(
                "WITH RECURSIVE chain(pid) AS (" +
                        "  SELECT unnest(pg_blocking_pids(?)) " +
                        "  UNION " +
                        "  SELECT unnest(pg_blocking_pids(c.pid)) FROM chain c" +
                        ") SELECT EXISTS(SELECT 1 FROM chain WHERE pid = ?)",
                Boolean.class, waiterPid, holderBackendPid
        );
        return Boolean.TRUE.equals(blocked);
    }

    private Permission ensurePermission(String code, String name, String module, Instant now) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(
                        UUID.randomUUID(), code, name, name, module, now)));
    }

    private Role ensureRoleWithPermissions(String code, String name, List<Permission> permissions, Instant now) {
        Role role = roleRepository.findByCode(code)
                .orElseGet(() -> new Role(UUID.randomUUID(), code, name, name, now));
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
