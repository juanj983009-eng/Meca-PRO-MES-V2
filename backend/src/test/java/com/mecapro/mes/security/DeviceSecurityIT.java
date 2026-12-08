package com.mecapro.mes.security;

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
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DeviceSecurityIT extends PostgresContainerBase {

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
    private MachineRepository machineRepository;

    @Autowired
    private MachineAssignmentRepository machineAssignmentRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private DeviceAssignmentRepository deviceAssignmentRepository;

    @Autowired
    private DeviceTokenService deviceTokenService;

    private MockMvc mockMvc;
    private Company company;
    private Plant plant;
    private Area area;
    private Workstation wsWithMachine;
    private Workstation wsWithoutMachine;
    private Machine machine;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();

        Instant now = Instant.now();
        company = companyRepository.findByCode("CMP-DEV-01")
            .orElseGet(() -> companyRepository.save(new Company(UUID.randomUUID(), "CMP-DEV-01", "Meca-PRO Device Testing S.A.", null, true, now, now)));

        plant = plantRepository.findByCompanyIdAndCode(company.getId(), "PL-DEV-01")
            .orElseGet(() -> plantRepository.save(new Plant(UUID.randomUUID(), company, "PL-DEV-01", "Planta Devices", null, null, PlantStatus.ACTIVA, now, now)));

        area = areaRepository.findByPlantIdAndCode(plant.getId(), "ARE-DEV-01")
            .orElseGet(() -> areaRepository.save(new Area(UUID.randomUUID(), plant, "ARE-DEV-01", "Area Mecanizado Dev", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now)));

        wsWithMachine = workstationRepository.findByAreaIdAndCode(area.getId(), "WS-DEV-01")
            .orElseGet(() -> workstationRepository.save(new Workstation(UUID.randomUUID(), area, "WS-DEV-01", "Estacion Con Maquina", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now)));

        wsWithoutMachine = workstationRepository.findByAreaIdAndCode(area.getId(), "WS-DEV-02")
            .orElseGet(() -> workstationRepository.save(new Workstation(UUID.randomUUID(), area, "WS-DEV-02", "Estacion Sin Maquina", WorkstationType.OTRO, WorkstationStatus.ACTIVA, now, now)));

        machine = machineRepository.findByCompanyIdAndCode(company.getId(), "MCH-DEV-01")
            .orElseGet(() -> machineRepository.save(new Machine(UUID.randomUUID(), company, "MCH-DEV-01", "Haas VF2", "CNC", "Haas", "VF2", "SN-999", OperationalStatus.OPERATIVA, true, now, now)));

        // Ensure machine assignment on wsWithMachine
        if (machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsWithMachine.getId()).isEmpty()) {
            machineAssignmentRepository.save(MachineAssignment.create(machine, wsWithMachine, "Initial assign", "admin", now));
        }

        // Ensure wsWithoutMachine has no active machine assignment
        machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsWithoutMachine.getId())
            .ifPresent(ma -> {
                ma.close(Instant.now());
                machineAssignmentRepository.saveAndFlush(ma);
            });

        // Ensure workstations have no active device assignments initially
        deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsWithMachine.getId())
            .ifPresent(da -> {
                da.close(Instant.now());
                deviceAssignmentRepository.saveAndFlush(da);
            });
        deviceAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsWithoutMachine.getId())
            .ifPresent(da -> {
                da.close(Instant.now());
                deviceAssignmentRepository.saveAndFlush(da);
            });
    }

    @Test
    @DisplayName("12. DeviceTokenService aprovisiona token de 256 bits, persiste solo SHA-256 y token en claro se resuelve correctamente")
    void provisionTokenPersistsSha256AndResolvesRawToken() {
        Instant now = Instant.now();
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), company, "TAB-TEST-12", "Tablet Test 12",
            DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));

        DeviceProvisionResponse response = deviceTokenService.provisionToken(device.getId());

        assertThat(response.deviceId()).isEqualTo(device.getId());
        assertThat(response.deviceToken()).startsWith("sec_dev_");
        assertThat(response.warning()).isNotEmpty();

        // Verify token_hash in database is 64 hex characters (SHA-256)
        Device updatedDevice = deviceRepository.findById(device.getId()).orElseThrow();
        assertThat(updatedDevice.getTokenHash()).hasSize(64);
        assertThat(updatedDevice.getTokenHash()).isEqualTo(deviceTokenService.hashToken(response.deviceToken()));

        // Resolve raw token
        Optional<Device> resolved = deviceTokenService.resolveDevice(response.deviceToken());
        assertThat(resolved).isPresent();
        assertThat(resolved.get().getId()).isEqualTo(device.getId());
    }

    @Test
    @DisplayName("13. Token revocado no resuelve DeviceContext -> 401 UNAUTHENTICATED")
    void revokedTokenCannotResolveDeviceContextReturns401() throws Exception {
        Instant now = Instant.now();
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), company, "TAB-TEST-13", "Tablet Test 13",
            DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));

        DeviceProvisionResponse provision = deviceTokenService.provisionToken(device.getId());
        String rawToken = provision.deviceToken();

        // Assign to workstation
        deviceAssignmentRepository.save(DeviceAssignment.create(device, wsWithMachine, "Assign", "admin", now));

        // Revoke token
        deviceTokenService.revokeToken(device.getId());

        Device reloaded = deviceRepository.findById(device.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(DeviceStatus.REVOKED);
        assertThat(reloaded.getTokenHash()).isNull();

        // HTTP request with revoked token
        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", rawToken))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("14. Token rotado invalida token previo y solo nuevo token funciona")
    void rotateTokenInvalidatesPreviousToken() throws Exception {
        Instant now = Instant.now();
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), company, "TAB-TEST-14", "Tablet Test 14",
            DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));

        DeviceProvisionResponse initialProvision = deviceTokenService.provisionToken(device.getId());
        String oldToken = initialProvision.deviceToken();

        // Rotate token
        DeviceProvisionResponse rotateResponse = deviceTokenService.rotateToken(device.getId());
        String newToken = rotateResponse.deviceToken();

        assertThat(newToken).isNotEqualTo(oldToken);

        // Old token should be rejected
        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", oldToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        // New token succeeds (unconfigured if not assigned)
        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", newToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(false));
    }

    @Test
    @DisplayName("15. DeviceContext resuelve estación sin máquina devolviendo currentMachine: null y configured: true")
    void deviceContextResolvesStationWithoutMachine() throws Exception {
        Instant now = Instant.now();
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), company, "TAB-TEST-15", "Tablet Test 15",
            DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));

        DeviceProvisionResponse provision = deviceTokenService.provisionToken(device.getId());
        String rawToken = provision.deviceToken();

        // Assign to wsWithoutMachine
        deviceAssignmentRepository.save(DeviceAssignment.create(device, wsWithoutMachine, "Assign to station without machine", "admin", now));

        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", rawToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.device.id").value(device.getId().toString()))
            .andExpect(jsonPath("$.device.code").value("TAB-TEST-15"))
            .andExpect(jsonPath("$.workstation.id").value(wsWithoutMachine.getId().toString()))
            .andExpect(jsonPath("$.workstation.code").value("WS-DEV-02"))
            .andExpect(jsonPath("$.area.id").value(area.getId().toString()))
            .andExpect(jsonPath("$.plant.id").value(plant.getId().toString()))
            .andExpect(jsonPath("$.currentMachine").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    @DisplayName("DeviceContext resuelve estación con máquina activa")
    void deviceContextResolvesStationWithActiveMachine() throws Exception {
        Instant now = Instant.now();
        Device device = deviceRepository.save(new Device(
            UUID.randomUUID(), company, "TAB-TEST-16", "Tablet Test 16",
            DeviceType.TABLET, DeviceStatus.ACTIVE, null, null, now, now
        ));

        DeviceProvisionResponse provision = deviceTokenService.provisionToken(device.getId());
        String rawToken = provision.deviceToken();

        // Assign to wsWithMachine
        deviceAssignmentRepository.save(DeviceAssignment.create(device, wsWithMachine, "Assign to station with machine", "admin", now));

        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", rawToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.workstation.id").value(wsWithMachine.getId().toString()))
            .andExpect(jsonPath("$.currentMachine.id").value(machine.getId().toString()))
            .andExpect(jsonPath("$.currentMachine.code").value("MCH-DEV-01"))
            .andExpect(jsonPath("$.currentMachine.status").value("OPERATIVA"));
    }
}
