package com.mecapro.mes.config;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityConfigurationWebTest extends PostgresContainerBase {
    @Autowired WebApplicationContext context;
    private MockMvc mockMvc() { return org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context).apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build(); }
    @Test void anonymousProtectedRequestUsesProblemDetails() throws Exception { mockMvc().perform(get("/protected")).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/problem+json")).andExpect(jsonPath("$.code").value("UNAUTHENTICATED")); }
    @Test void authenticatedRequestWithoutAuthorizationUsesProblemDetails() throws Exception { mockMvc().perform(get("/protected").with(user("test-user"))).andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith("application/problem+json")).andExpect(jsonPath("$.code").value("ACCESS_DENIED")); }
}
