package com.mecapro.mes.config;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.web.WebEndpointsSupplier;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ActuatorHealthIT extends PostgresContainerBase {
    @Autowired WebEndpointsSupplier webEndpointsSupplier;
    @Autowired WebApplicationContext context;

    private MockMvc mockMvc() { return org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context).apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build(); }

    @Test void exposesOnlyAnonymousHealthWithoutDetails() throws Exception {
        assertThat(webEndpointsSupplier.getEndpoints()).extracting(endpoint -> endpoint.getEndpointId().toString()).containsExactly("health");
        mockMvc().perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.groups").doesNotExist());
        mockMvc().perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }
}
