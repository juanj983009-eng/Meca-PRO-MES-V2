package com.mecapro.mes.resources;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceService;
import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.PlanningService;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.api.dto.TransferMachineRequest;
import com.mecapro.mes.resources.application.MachineService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceAssignmentDomainService;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.MachineAssignmentDomainService;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("local")
@TestPropertySource(properties = {
    "mecapro.demo.seed.enabled=true",
    "mecapro.demo.seed.password=DemoTestSecret123!"
})
class MachineTransferIT extends PostgresContainerBase {

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired private MachineService machineService;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private MachineAssignmentDomainService machineAssignmentDomainService;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private DeviceAssignmentDomainService deviceAssignmentDomainService;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private PlanningService planningService;
    @Autowired private MaintenanceService maintenanceService;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;

    @MockitoSpyBean
    private AuditService auditService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
    }

    record SessionHolder(org.springframework.mock.web.MockHttpSession session, Cookie sessionCookie, Cookie xsrfCookie) {}

    private SessionHolder login(String username) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"DemoTestSecret123!\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        org.springframework.mock.web.MockHttpSession session =
                (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie, xsrfCookie);
    }

    private DocumentContext fetchTransferImpact(SessionHolder session, UUID machineId, UUID targetWsId) throws Exception {
        MvcResult impactResult = mockMvc.perform(get("/api/v1/machines/" + machineId + "/transfer-impact")
                .param("targetWorkstationId", targetWsId.toString())
                .session(session.session())
                .cookie(session.sessionCookie()))
            .andExpect(status().isOk())
            .andReturn();
        return JsonPath.parse(impactResult.getResponse().getContentAsString());
    }

    private String buildTransferPayload(UUID targetWsId, String reason, DocumentContext impactJson) {
        Boolean expectUnassigned = impactJson.read("$.expectUnassigned", Boolean.class);
        String expectedAssignmentId = impactJson.read("$.expectedAssignmentId", String.class);
        String digest = impactJson.read("$.impactDigest", String.class);
        String assignmentJson = expectedAssignmentId == null ? "null" : "\"" + expectedAssignmentId + "\"";
        return """
            {
                "targetWorkstationId": "%s",
                "reason": "%s",
                "expectUnassigned": %s,
                "expectedAssignmentId": %s,
                "expectedImpactDigest": "%s"
            }
            """.formatted(targetWsId, reason, expectUnassigned, assignmentJson, digest);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("Valid machine transfer closes previous assignment, keeps DeviceAssignment/OperationSchedule, and writes AuditLog without reason")
    void validMachineTransferSucceeds() throws Exception {
        SessionHolder session = login("admin.demo");

        Machine vf2 = machineRepository.findAll().stream()
            .filter(m -> "VF2YT-01".equals(m.getCode()))
            .findFirst().orElseThrow();

        Workstation sourceWs = machineAssignmentRepository.findByMachineIdAndValidToIsNull(vf2.getId())
            .orElseThrow().getWorkstation();
        Workstation targetWs = workstationRepository.findAll().stream()
            .filter(w -> "EST-HID-001".equals(w.getCode()))
            .findFirst().orElseThrow();

        List<UUID> sourceDevicesBefore = deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(sourceWs.getId())
            .stream().map(DeviceAssignment::getId).toList();
        List<UUID> sourceSchedulesBefore = operationScheduleRepository.findScheduledImpactByWorkstationId(sourceWs.getId())
            .stream().map(OperationSchedule::getId).toList();

        DocumentContext impactJson = fetchTransferImpact(session, vf2.getId(), targetWs.getId());
        String reason = "Reubicación para calibración hidráulica";

        mockMvc.perform(post("/api/v1/machines/" + vf2.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(targetWs.getId(), reason, impactJson))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("VF2YT-01"))
            .andExpect(jsonPath("$.currentLocation.workstationCode").value("EST-HID-001"));

        List<MachineAssignment> history = machineAssignmentRepository
            .findByMachineIdOrderByValidFromDesc(vf2.getId());
        assertThat(history).hasSize(2);
        assertThat(history.get(0).getValidTo()).isNull();
        assertThat(history.get(0).getWorkstation().getCode()).isEqualTo("EST-HID-001");
        assertThat(history.get(0).getReason()).isEqualTo(reason);
        assertThat(history.get(0).getAssignedBy()).isEqualTo("admin.demo");
        assertThat(history.get(1).getValidTo()).isNotNull();
        assertThat(history.get(1).getWorkstation().getCode()).isEqualTo("EST-CNC-015");

        // DeviceAssignment and OperationSchedule remain on source workstation
        List<UUID> sourceDevicesAfter = deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(sourceWs.getId())
            .stream().map(DeviceAssignment::getId).toList();
        List<UUID> sourceSchedulesAfter = operationScheduleRepository.findScheduledImpactByWorkstationId(sourceWs.getId())
            .stream().map(OperationSchedule::getId).toList();
        assertThat(sourceDevicesAfter).containsExactlyInAnyOrderElementsOf(sourceDevicesBefore);
        assertThat(sourceSchedulesAfter).containsExactlyInAnyOrderElementsOf(sourceSchedulesBefore);

        // AuditLog created without copying reason
        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(vf2.getCompany().getId()).stream()
            .filter(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED && l.getEntityId().equals(vf2.getId()))
            .toList();
        assertThat(logs).isNotEmpty();
        assertThat(logs.get(0).getSummary()).doesNotContain(reason);
        assertThat(logs.get(0).getMetadataJson().toString()).doesNotContain(reason);
    }

    @Test
    @DisplayName("Transfer to already occupied workstation returns 409 CONFLICT")
    void transferToOccupiedWorkstationReturns409() throws Exception {
        SessionHolder session = login("admin.demo");

        Machine st20 = machineRepository.findAll().stream()
            .filter(m -> "ST20-01".equals(m.getCode()))
            .findFirst().orElseThrow();

        Workstation occupiedWs = machineAssignmentRepository.findByMachineIdAndValidToIsNull(st20.getId())
            .orElseThrow().getWorkstation();

        DocumentContext impactJson = fetchTransferImpact(session, st20.getId(), occupiedWs.getId());

        mockMvc.perform(post("/api/v1/machines/" + st20.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(occupiedWs.getId(), "Transferir al mismo puesto ocupado", impactJson))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    @DisplayName("Supervisor of Planta 2 attempting preview or transfer to Planta 4 returns 403 ACCESS_DENIED without leaking station data")
    void supervisorPlanta2TransferringToPlanta4Returns403WithoutLeakage() throws Exception {
        SessionHolder session = login("supervisor.planta2");

        Machine st20 = machineRepository.findAll().stream()
            .filter(m -> "ST20-01".equals(m.getCode()))
            .findFirst().orElseThrow();

        Workstation wsPlanta4 = workstationRepository.findAll().stream()
            .filter(w -> "EST-ENS-001".equals(w.getCode())) // in PL-04
            .findFirst().orElseThrow();

        MachineAssignment st20Assignment = machineAssignmentRepository.findByMachineIdAndValidToIsNull(st20.getId())
            .orElseThrow();

        // Preview out-of-scope target -> 403 without target workstation leakage
        mockMvc.perform(get("/api/v1/machines/" + st20.getId() + "/transfer-impact")
                .param("targetWorkstationId", wsPlanta4.getId().toString())
                .session(session.session())
                .cookie(session.sessionCookie()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(content().string(not(containsString("EST-ENS-001"))));

        String payload = """
            {
                "targetWorkstationId": "%s",
                "reason": "Intento de traslado no autorizado a Planta 4",
                "expectUnassigned": false,
                "expectedAssignmentId": "%s",
                "expectedImpactDigest": "v1:unauthorized-preview-blocked"
            }
            """.formatted(wsPlanta4.getId(), st20Assignment.getId());

        mockMvc.perform(post("/api/v1/machines/" + st20.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload)
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(content().string(not(containsString("EST-ENS-001"))));
    }

    @Test
    @DisplayName("Transfer is blocked in MANTENIMIENTO, FUERA_DE_SERVICIO, and when active blocking FailureReport exists")
    void transferBlockedByMaintenanceOutOfServiceAndFailureReport() throws Exception {
        SessionHolder session = login("admin.demo");
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Plant pl02 = plantRepository.findAll().stream()
            .filter(p -> "PL-02".equals(p.getCode()))
            .findFirst().orElseThrow();
        Area area = areaRepository.findByPlantId(pl02.getId()).get(0);
        Instant now = Instant.now();

        Workstation wsA = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-MNT-A-" + suffix, "WS Mnt A", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Workstation wsB = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-MNT-B-" + suffix, "WS Mnt B", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));

        Machine maintMachine = machineRepository.save(new Machine(
            UUID.randomUUID(), pl02.getCompany(), "M-MNT-" + suffix, "Maint Machine", "CNC",
            "Haas", "VF2", "SN-" + suffix, OperationalStatus.MANTENIMIENTO, true, now, now));
        machineAssignmentRepository.save(MachineAssignment.create(maintMachine, wsA, "Initial", "test", now));

        DocumentContext impactMaint = fetchTransferImpact(session, maintMachine.getId(), wsB.getId());
        mockMvc.perform(post("/api/v1/machines/" + maintMachine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Intento en mantenimiento", impactMaint))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));

        maintMachine.setOperationalStatus(OperationalStatus.FUERA_DE_SERVICIO);
        machineRepository.save(maintMachine);
        mockMvc.perform(post("/api/v1/machines/" + maintMachine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Intento fuera de servicio", impactMaint))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Machine OPERATIVA but with active blocking FailureReport
        Workstation wsC = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-BLK-A-" + suffix, "WS Blk A", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Machine blockedMachine = machineRepository.save(new Machine(
            UUID.randomUUID(), pl02.getCompany(), "M-BLK-" + suffix, "Blocked Machine", "CNC",
            "Haas", "VF2", "SN-BLK-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
        machineAssignmentRepository.save(MachineAssignment.create(blockedMachine, wsC, "Initial", "test", now));

        UUID adminUserId = userRepository.findByUsername("admin.demo").orElseThrow().getId();
        maintenanceService.reportFailure(new ReportFailureCommand(
            blockedMachine.getId(),
            pl02.getId(),
            null,
            null,
            "Falla crítica bloqueante de prueba",
            FailureCategory.MECANICA,
            FailureSeverity.HIGH,
            true,
            adminUserId,
            null
        ));

        DocumentContext impactBlocked = fetchTransferImpact(session, blockedMachine.getId(), wsB.getId());
        mockMvc.perform(post("/api/v1/machines/" + blockedMachine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Intento con falla activa", impactBlocked))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    @DisplayName("A -> B -> A cycle invalidates stale expectedAssignmentId with 409 CONFLICT")
    void staleExpectedAssignmentIdRejectedAfterABACycle() throws Exception {
        SessionHolder session = login("admin.demo");
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Plant pl02 = plantRepository.findAll().stream()
            .filter(p -> "PL-02".equals(p.getCode()))
            .findFirst().orElseThrow();
        Area area = areaRepository.findByPlantId(pl02.getId()).get(0);
        Instant now = Instant.now();

        Workstation wsA = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-ABA-A-" + suffix, "WS A", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Workstation wsB = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-ABA-B-" + suffix, "WS B", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));

        Machine machine = machineRepository.save(new Machine(
            UUID.randomUUID(), pl02.getCompany(), "M-ABA-" + suffix, "ABA Machine", "CNC",
            "Haas", "VF2", "SN-ABA-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
        machineAssignmentRepository.save(MachineAssignment.create(machine, wsA, "Initial", "test", now));

        // Preview 1 at A (captures A1)
        DocumentContext stalePreview = fetchTransferImpact(session, machine.getId(), wsB.getId());

        // Transfer A -> B
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Move A to B", stalePreview))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isOk());

        // Transfer B -> A
        DocumentContext previewBtoA = fetchTransferImpact(session, machine.getId(), wsA.getId());
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsA.getId(), "Move B back to A", previewBtoA))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isOk());

        // Retry with stale A1 expectedAssignmentId -> 409 CONFLICT
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Stale A->B retry", stalePreview))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    @DisplayName("Schedule or DeviceAssignment change between preview and confirm returns 409 IMPACT_CHANGED, then succeeds after refresh")
    void impactChangedWhenScheduleOrDeviceChangesBetweenPreviewAndConfirm() throws Exception {
        SessionHolder session = login("admin.demo");
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Plant pl02 = plantRepository.findAll().stream()
            .filter(p -> "PL-02".equals(p.getCode()))
            .findFirst().orElseThrow();
        Area area = areaRepository.findByPlantId(pl02.getId()).get(0);
        Shift shift = shiftRepository.findAll().stream()
            .filter(s -> s.getCompany().getId().equals(pl02.getCompany().getId()))
            .findFirst().orElseThrow();
        Instant now = Instant.now();

        Workstation wsA = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-IMP-A-" + suffix, "WS Imp A", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Workstation wsB = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-IMP-B-" + suffix, "WS Imp B", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));

        Machine machine = machineRepository.save(new Machine(
            UUID.randomUUID(), pl02.getCompany(), "M-IMP-" + suffix, "Imp Machine", "CNC",
            "Haas", "VF2", "SN-IMP-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
        machineAssignmentRepository.save(MachineAssignment.create(machine, wsA, "Initial", "test", now));

        // Preview 1
        DocumentContext preview1 = fetchTransferImpact(session, machine.getId(), wsB.getId());

        // Mutate OperationSchedule on wsB before confirming
        User adminUser = userRepository.findByUsername("admin.demo").orElseThrow();
        Item item = itemRepository.save(new Item(
            UUID.randomUUID(), pl02.getCompany().getId(), "IT-IMP-" + suffix, "Item Imp", "Desc",
            ItemType.FINISHED_GOOD, "PZA", false, BigDecimal.ZERO, true, now, now));
        WorkOrder wo = workOrderRepository.save(new WorkOrder(
            UUID.randomUUID(), pl02.getCompany(), pl02, null, "WO-IMP-" + suffix,
            item.getId(), WorkOrderOrigin.INTERNAL, null, "Desc " + suffix,
            BigDecimal.TEN, "PZA", now, LocalDate.now(), WorkOrderStatus.CONFIRMED, adminUser, now, now));
        Hp hp = hpRepository.save(new Hp(
            UUID.randomUUID(), wo, "HP-IMP-" + suffix, 1, BigDecimal.TEN, "PZA",
            HpPriority.NORMAL, HpStatus.PLANNED, "Lote " + suffix, adminUser, now, now));
        Operation op = operationRepository.save(new Operation(
            UUID.randomUUID(), hp, 10, "OP10-" + suffix, "MECANIZADO", "Op 10", 60,
            OperationStatus.READY, adminUser, now, now));

        OperationSchedule schedule = planningService.scheduleOperation(new ScheduleOperationCommand(
            op.getId(), wsA.getId(), shift.getId(), LocalDate.now().plusDays(1), 1, adminUser.getId()));

        // Confirm with stale preview1 -> 409 IMPACT_CHANGED
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Stale schedule digest", preview1))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("IMPACT_CHANGED"));

        // Refresh preview -> preview2, then mutate DeviceAssignment on wsA
        DocumentContext preview2 = fetchTransferImpact(session, machine.getId(), wsB.getId());
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), pl02.getCompany(), "DEV-IMP-" + suffix, "Dev Imp", DeviceType.TABLET,
            DeviceStatus.ACTIVE, null, null, now, now));
        DeviceAssignment deviceAssignment = deviceAssignmentDomainService.reassignDevice(
            device, wsA, "Attach device before transfer", "admin.demo", now);

        // Confirm with stale preview2 -> 409 IMPACT_CHANGED
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Stale device digest", preview2))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("IMPACT_CHANGED"));

        // Refresh preview -> preview3 and confirm -> 200 OK
        DocumentContext preview3 = fetchTransferImpact(session, machine.getId(), wsB.getId());
        mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildTransferPayload(wsB.getId(), "Confirmed after refresh", preview3))
                .session(session.session())
                .cookie(session.sessionCookie())
                .cookie(session.xsrfCookie())
                .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentLocation.workstationCode").value(wsB.getCode()));

        // Verify DeviceAssignment and OperationSchedule both stayed on wsA
        assertThat(deviceAssignmentRepository.findById(deviceAssignment.getId()).orElseThrow().getWorkstation().getId())
            .isEqualTo(wsA.getId());
        assertThat(operationScheduleRepository.findById(schedule.getId()).orElseThrow().getWorkstation().getId())
            .isEqualTo(wsA.getId());
    }

    @Test
    @DisplayName("If AuditService fails during transfer, MachineAssignment and AuditLog both roll back")
    void auditFailureRollsBackTransferAndAuditLog() throws Exception {
        SessionHolder session = login("admin.demo");
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Plant pl02 = plantRepository.findAll().stream()
            .filter(p -> "PL-02".equals(p.getCode()))
            .findFirst().orElseThrow();
        Area area = areaRepository.findByPlantId(pl02.getId()).get(0);
        Instant now = Instant.now();

        Workstation wsA = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-RB-A-" + suffix, "WS RB A", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));
        Workstation wsB = workstationRepository.save(new Workstation(
            UUID.randomUUID(), area, "WS-RB-B-" + suffix, "WS RB B", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now));

        Machine machine = machineRepository.save(new Machine(
            UUID.randomUUID(), pl02.getCompany(), "M-RB-" + suffix, "RB Machine", "CNC",
            "Haas", "VF2", "SN-RB-" + suffix, OperationalStatus.OPERATIVA, true, now, now));
        MachineAssignment initial = machineAssignmentRepository.save(
            MachineAssignment.create(machine, wsA, "Initial", "test", now));

        DocumentContext preview = fetchTransferImpact(session, machine.getId(), wsB.getId());

        try {
            doThrow(new IllegalStateException("Simulated audit failure"))
                .when(auditService).record(any(), any(), any(), any(), any(), any(), any(), any());

            mockMvc.perform(post("/api/v1/machines/" + machine.getId() + "/transfer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(buildTransferPayload(wsB.getId(), "Rollback on audit failure", preview))
                    .session(session.session())
                    .cookie(session.sessionCookie())
                    .cookie(session.xsrfCookie())
                    .header("X-XSRF-TOKEN", session.xsrfCookie().getValue()))
                .andExpect(status().isInternalServerError());
        } finally {
            Mockito.reset(auditService);
        }

        MachineAssignment current = machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())
            .orElseThrow();
        assertThat(current.getId()).isEqualTo(initial.getId());
        assertThat(current.getWorkstation().getId()).isEqualTo(wsA.getId());

        var logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(pl02.getCompany().getId()).stream()
            .filter(l -> l.getEntityId().equals(machine.getId()) && l.getAction() == AuditAction.MACHINE_TRANSFERRED)
            .toList();
        assertThat(logs).isEmpty();
    }

    @Test
    void listAndGetMachineById_multiCompanyUnassignedAndHistoryIsolation() throws Exception {
        Plant pl02 = plantRepository.findAll().stream()
                .filter(p -> p.getCode().equals("PL-02")).findFirst().orElseThrow();
        Plant pl04 = plantRepository.findAll().stream()
                .filter(p -> p.getCode().equals("PL-04")).findFirst().orElseThrow();
        Company company1 = pl02.getCompany();

        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Company company2 = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP2-" + suffix, "Company 2 " + suffix, "TAX-" + suffix, true, now, now
        ));
        Machine c2Unassigned = machineRepository.save(new Machine(
                UUID.randomUUID(), company2, "C2-UN-" + suffix, "C2 Unassigned", "CNC",
                "Haas", "VF2", "SN-C2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        Machine c1Unassigned = machineRepository.save(new Machine(
                UUID.randomUUID(), company1, "C1-UN-" + suffix, "C1 Unassigned", "CNC",
                "Haas", "VF2", "SN-C1-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));

        Area areaMec = areaRepository.findAll().stream()
                .filter(a -> a.getCode().equals("ARE-MEC-01")).findFirst().orElseThrow();
        Area areaPl04 = areaRepository.findAll().stream()
                .filter(a -> a.getPlant().getId().equals(pl04.getId())).findFirst().orElseThrow();

        Workstation wsA = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec, "WS-PL02-" + suffix, "Estación PL-02 " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Workstation wsPl04 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaPl04, "WS-PL04-" + suffix, "Estación PL-04 " + suffix,
                WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, now, now
        ));

        // Create a machine in PL-02 (ARE-MEC-01) and transfer it to PL-04 so its history spans two plants
        Machine crossPlantMachine = machineRepository.save(new Machine(
                UUID.randomUUID(), company1, "XPL-" + suffix, "Cross Plant Machine", "CNC",
                "Haas", "ST20", "SN-XPL-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        MachineAssignment initialA = MachineAssignment.create(
                crossPlantMachine, wsA, "Motivo secreto PL-02", "admin.demo", now.minusSeconds(60)
        );
        machineAssignmentRepository.save(initialA);

        SessionHolder adminSession = login("admin.demo");
        DocumentContext impact = fetchTransferImpact(adminSession, crossPlantMachine.getId(), wsPl04.getId());
        mockMvc.perform(post("/api/v1/machines/" + crossPlantMachine.getId() + "/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildTransferPayload(wsPl04.getId(), "Traslado autorizado PL-04", impact))
                        .session(adminSession.session())
                        .cookie(adminSession.sessionCookie())
                        .cookie(adminSession.xsrfCookie())
                        .header("X-XSRF-TOKEN", adminSession.xsrfCookie().getValue()))
                .andExpect(status().isOk());

        // 1. COMPANY actor (admin.demo) sees C1 unassigned, does NOT see C2 unassigned, and gets 403 on C2 unassigned
        mockMvc.perform(get("/api/v1/machines")
                        .session(adminSession.session())
                        .cookie(adminSession.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(c1Unassigned.getCode())))
                .andExpect(content().string(not(containsString(c2Unassigned.getCode()))));

        mockMvc.perform(get("/api/v1/machines/" + c2Unassigned.getId())
                        .session(adminSession.session())
                        .cookie(adminSession.sessionCookie()))
                .andExpect(status().isForbidden());

        // COMPANY actor sees both history entries for crossPlantMachine
        mockMvc.perform(get("/api/v1/machines/" + crossPlantMachine.getId())
                        .session(adminSession.session())
                        .cookie(adminSession.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(wsA.getCode())))
                .andExpect(content().string(containsString(wsPl04.getCode())));

        // 2. PLANT actor (supervisor.planta4 in PL-04) does NOT see C2 unassigned (list or getById)
        //    and in crossPlantMachine history sees ONLY PL-04 (not PL-02 station, reason, or actor)
        SessionHolder pl04Session = login("supervisor.planta4");
        mockMvc.perform(get("/api/v1/machines")
                        .session(pl04Session.session())
                        .cookie(pl04Session.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(c2Unassigned.getCode()))));

        mockMvc.perform(get("/api/v1/machines/" + c2Unassigned.getId())
                        .session(pl04Session.session())
                        .cookie(pl04Session.sessionCookie()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/machines/" + crossPlantMachine.getId())
                        .session(pl04Session.session())
                        .cookie(pl04Session.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(wsPl04.getCode())))
                .andExpect(content().string(not(containsString(wsA.getCode()))))
                .andExpect(content().string(not(containsString("Motivo secreto PL-02"))));

        // 3. AREA actor (operario.carlos in ARE-MEC-01 of PL-02) does NOT see C1 or C2 unassigned,
        //    gets 403 on C1/C2 unassigned and 403 on crossPlantMachine (currently in PL-04)
        SessionHolder areaSession = login("operario.carlos");
        mockMvc.perform(get("/api/v1/machines")
                        .session(areaSession.session())
                        .cookie(areaSession.sessionCookie()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(c1Unassigned.getCode()))))
                .andExpect(content().string(not(containsString(c2Unassigned.getCode()))));

        mockMvc.perform(get("/api/v1/machines/" + c1Unassigned.getId())
                        .session(areaSession.session())
                        .cookie(areaSession.sessionCookie()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/machines/" + c2Unassigned.getId())
                        .session(areaSession.session())
                        .cookie(areaSession.sessionCookie()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/machines/" + crossPlantMachine.getId())
                        .session(areaSession.session())
                        .cookie(areaSession.sessionCookie()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Traslado concurrente movido fuera de alcance entre pre-lock y post-lock responde 403 sin filtrar IDs ni ubicación ajena")
    void concurrentTransfer_movedOutOfScopeBetweenPreLockAndPostLock_returns403WithoutLeakingIds() throws Exception {
        Plant pl02 = plantRepository.findAll().stream()
                .filter(p -> p.getCode().equals("PL-02")).findFirst().orElseThrow();
        Plant pl04 = plantRepository.findAll().stream()
                .filter(p -> p.getCode().equals("PL-04")).findFirst().orElseThrow();
        Company company = pl02.getCompany();
        Area areaMec = areaRepository.findAll().stream()
                .filter(a -> a.getCode().equals("ARE-MEC-01")).findFirst().orElseThrow();
        Area areaPl04 = areaRepository.findAll().stream()
                .filter(a -> a.getPlant().getId().equals(pl04.getId())).findFirst().orElseThrow();

        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Workstation wsA = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec, "WS-LEAK-A-" + suffix, "Estación Leak A " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Workstation wsB = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec, "WS-LEAK-B-" + suffix, "Estación Leak B " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Workstation wsC = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec, "WS-LEAK-C-" + suffix, "Estación Leak C " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Workstation wsPl04 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaPl04, "WS-LEAK-P4-" + suffix, "Estación Leak PL04 " + suffix,
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));

        Machine m = machineRepository.save(new Machine(
                UUID.randomUUID(),
                company,
                "MCH-LEAK-" + suffix,
                "Machine Leak",
                "CNC",
                "Haas",
                "VF-2",
                "SN-LEAK-" + suffix,
                OperationalStatus.OPERATIVA,
                true,
                now,
                now
        ));
        MachineAssignment initialA = machineAssignmentRepository.save(
                MachineAssignment.create(m, wsA, "Initial PL-02", "admin.demo", now)
        );

        SessionHolder pl02Session = login("supervisor.planta2");
        SessionHolder adminSession = login("admin.demo");
        DocumentContext pl02Impact = fetchTransferImpact(pl02Session, m.getId(), wsB.getId());
        DocumentContext adminImpact = fetchTransferImpact(adminSession, m.getId(), wsPl04.getId());

        UserDetails adminDetails = userDetailsService.loadUserByUsername("admin.demo");
        Authentication adminAuth = UsernamePasswordAuthenticationToken.authenticated(
                adminDetails, null, adminDetails.getAuthorities());

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch wsALocked = new CountDownLatch(1);
        CountDownLatch moveToPl04Now = new CountDownLatch(1);
        AtomicInteger holderPid = new AtomicInteger(-1);

        try {
            Future<?> adminFuture = pool.submit(() -> {
                txTemplate.executeWithoutResult(status -> {
                    jdbcTemplate.queryForObject(
                            "SELECT id FROM app.workstations WHERE id = ? FOR UPDATE",
                            UUID.class, wsA.getId()
                    );
                    Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                    holderPid.set(pid != null ? pid : -1);
                    wsALocked.countDown();
                    try {
                        assertThat(moveToPl04Now.await(10, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    machineService.transferMachine(
                            adminAuth,
                            m.getId(),
                            new TransferMachineRequest(
                                    wsPl04.getId(),
                                    "Move out of PL-02 scope",
                                    false,
                                    initialA.getId(),
                                    adminImpact.read("$.impactDigest")
                            )
                    );
                });
            });

            assertThat(wsALocked.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(holderPid.get()).isPositive();

            Future<MvcResult> pl02Future = pool.submit(() -> mockMvc.perform(
                            post("/api/v1/machines/" + m.getId() + "/transfer")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(buildTransferPayload(wsB.getId(), "Move inside PL-02", pl02Impact))
                                    .session(pl02Session.session())
                                    .cookie(pl02Session.sessionCookie())
                                    .cookie(pl02Session.xsrfCookie())
                                    .header("X-XSRF-TOKEN", pl02Session.xsrfCookie().getValue()))
                    .andReturn());

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean waiterBlocked = false;
            while (System.nanoTime() < deadline) {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM pg_stat_activity WHERE ? = ANY(pg_blocking_pids(pid))",
                        Integer.class, holderPid.get()
                );
                if (count != null && count >= 1) {
                    waiterBlocked = true;
                    break;
                }
                Thread.sleep(25);
            }
            assertThat(waiterBlocked).isTrue();

            moveToPl04Now.countDown();
            adminFuture.get(10, TimeUnit.SECONDS);
            MvcResult pl02Result = pl02Future.get(10, TimeUnit.SECONDS);

            assertThat(pl02Result.getResponse().getStatus()).isEqualTo(403);
            String body = pl02Result.getResponse().getContentAsString();
            DocumentContext errorDoc = JsonPath.parse(body);
            assertThat(errorDoc.read("$.code", String.class)).isEqualTo("ACCESS_DENIED");
            assertThat(errorDoc.read("$.status", Integer.class)).isEqualTo(403);
            assertThat(body)
                    .doesNotContain(wsPl04.getId().toString())
                    .doesNotContain(wsPl04.getCode())
                    .doesNotContain("PL-04")
                    .doesNotContain(initialA.getId().toString())
                    .doesNotContain(wsA.getId().toString());

            MachineAssignment current = machineAssignmentRepository.findByMachineIdAndValidToIsNull(m.getId())
                    .orElseThrow();
            assertThat(current.getWorkstation().getId()).isEqualTo(wsPl04.getId());

            // In-scope concurrent conflict returns 409 with generic message and zero UUIDs in detail
            Machine mInScope = machineRepository.save(new Machine(
                    UUID.randomUUID(),
                    company,
                    "MCH-CONF-" + suffix,
                    "Machine Conflict",
                    "CNC",
                    "Haas",
                    "VF-2",
                    "SN-CONF-" + suffix,
                    OperationalStatus.OPERATIVA,
                    true,
                    now,
                    now
            ));
            MachineAssignment initialInScope = machineAssignmentRepository.save(
                    MachineAssignment.create(mInScope, wsA, "Initial in-scope", "admin.demo", now)
            );
            DocumentContext inScopeImpactB = fetchTransferImpact(pl02Session, mInScope.getId(), wsB.getId());
            DocumentContext inScopeImpactC = fetchTransferImpact(adminSession, mInScope.getId(), wsC.getId());

            CountDownLatch wsALocked2 = new CountDownLatch(1);
            CountDownLatch moveInScopeNow = new CountDownLatch(1);
            AtomicInteger holderPid2 = new AtomicInteger(-1);

            Future<?> adminInScopeFuture = pool.submit(() -> {
                txTemplate.executeWithoutResult(status -> {
                    jdbcTemplate.queryForObject(
                            "SELECT id FROM app.workstations WHERE id = ? FOR UPDATE",
                            UUID.class, wsA.getId()
                    );
                    Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                    holderPid2.set(pid != null ? pid : -1);
                    wsALocked2.countDown();
                    try {
                        assertThat(moveInScopeNow.await(10, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    machineService.transferMachine(
                            adminAuth,
                            mInScope.getId(),
                            new TransferMachineRequest(
                                    wsC.getId(),
                                    "Concurrent in-scope move",
                                    false,
                                    initialInScope.getId(),
                                    inScopeImpactC.read("$.impactDigest")
                            )
                    );
                });
            });

            assertThat(wsALocked2.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(holderPid2.get()).isPositive();

            Future<MvcResult> pl02InScopeFuture = pool.submit(() -> mockMvc.perform(
                            post("/api/v1/machines/" + mInScope.getId() + "/transfer")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(buildTransferPayload(wsB.getId(), "Stale move inside PL-02", inScopeImpactB))
                                    .session(pl02Session.session())
                                    .cookie(pl02Session.sessionCookie())
                                    .cookie(pl02Session.xsrfCookie())
                                    .header("X-XSRF-TOKEN", pl02Session.xsrfCookie().getValue()))
                    .andReturn());

            long deadline2 = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean waiterBlocked2 = false;
            while (System.nanoTime() < deadline2) {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM pg_stat_activity WHERE ? = ANY(pg_blocking_pids(pid))",
                        Integer.class, holderPid2.get()
                );
                if (count != null && count >= 1) {
                    waiterBlocked2 = true;
                    break;
                }
                Thread.sleep(25);
            }
            assertThat(waiterBlocked2).isTrue();

            moveInScopeNow.countDown();
            adminInScopeFuture.get(10, TimeUnit.SECONDS);
            MvcResult conflictResult = pl02InScopeFuture.get(10, TimeUnit.SECONDS);

            assertThat(conflictResult.getResponse().getStatus()).isEqualTo(409);
            String conflictBody = conflictResult.getResponse().getContentAsString();
            DocumentContext conflictDoc = JsonPath.parse(conflictBody);
            assertThat(conflictDoc.read("$.code", String.class)).isEqualTo("CONFLICT");
            assertThat(conflictDoc.read("$.detail", String.class))
                    .isEqualTo("Machine assignment changed concurrently; please refresh and retry");
            assertThat(conflictBody)
                    .doesNotContain(wsA.getId().toString())
                    .doesNotContain(wsC.getId().toString())
                    .doesNotContain(initialInScope.getId().toString());
        } finally {
            moveToPl04Now.countDown();
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
