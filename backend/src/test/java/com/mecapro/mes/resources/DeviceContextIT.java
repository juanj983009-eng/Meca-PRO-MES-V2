package com.mecapro.mes.resources;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("local")
@org.springframework.transaction.annotation.Transactional
@TestPropertySource(properties = {
    "mecapro.demo.seed.enabled=true",
    "mecapro.demo.seed.password=DemoTestSecret123!"
})
class DeviceContextIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private DeviceTokenService deviceTokenService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
    }

    @Test
    @DisplayName("Configured device resolves operational context (workstation, area, plant, machine)")
    void configuredDeviceResolvesCompleteOperationalContext() throws Exception {
        Device tab017 = deviceRepository.findAll().stream()
            .filter(d -> "TAB-017".equals(d.getCode()))
            .findFirst().orElseThrow();
        String rawToken = deviceTokenService.provisionToken(tab017.getId()).deviceToken();

        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", rawToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.device.code").value("TAB-017"))
            .andExpect(jsonPath("$.workstation.code").value("EST-CNC-014"))
            .andExpect(jsonPath("$.area.code").value("ARE-MEC-01"))
            .andExpect(jsonPath("$.plant.code").value("PL-02"))
            .andExpect(jsonPath("$.currentMachine.code").value("ST20-01"));
    }

    @Test
    @DisplayName("Unassigned device resolves configured=false with informative message")
    void unassignedDeviceResolvesConfiguredFalse() throws Exception {
        Device tab044 = deviceRepository.findAll().stream()
            .filter(d -> "TAB-044".equals(d.getCode()))
            .findFirst().orElseThrow();
        String rawToken = deviceTokenService.provisionToken(tab044.getId()).deviceToken();

        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", rawToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(false))
            .andExpect(jsonPath("$.device.code").value("TAB-044"))
            .andExpect(jsonPath("$.message").value("Dispositivo no asignado a ninguna estación de trabajo. Solicite configuración a un administrador."));
    }

    @Test
    @DisplayName("Missing or invalid device token returns 401 UNAUTHENTICATED")
    void invalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/device-context"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/v1/device-context")
                .header("X-Device-Token", "invalid_random_token_123"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
