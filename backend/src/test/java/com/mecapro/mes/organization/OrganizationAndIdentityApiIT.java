package com.mecapro.mes.organization;

import com.mecapro.mes.config.DemoDataSeeder;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
class OrganizationAndIdentityApiIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PlantRepository plantRepository;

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
        org.springframework.mock.web.MockHttpSession session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie, xsrfCookie);
    }

    @Test
    @DisplayName("GET /api/v1/plants filters plants according to user scope")
    void listPlantsFiltersByScope() throws Exception {
        // Admin with company scope sees 3 plants
        SessionHolder adminSession = login("admin.demo");
        mockMvc.perform(get("/api/v1/plants")
                .session(adminSession.session())
                .cookie(adminSession.sessionCookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(3)));

        // Supervisor of Planta 2 only sees 1 plant (PL-02)
        SessionHolder supSession = login("supervisor.planta2");
        mockMvc.perform(get("/api/v1/plants")
                .session(supSession.session())
                .cookie(supSession.sessionCookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].code").value("PL-02"));
    }

    @Test
    @DisplayName("GET /api/v1/plants/{id} prevents IDOR: supervisor Planta 2 accessing Planta 4 returns 403")
    void getPlantPreventsIdor() throws Exception {
        Plant planta4 = plantRepository.findAll().stream()
            .filter(p -> "PL-04".equals(p.getCode()))
            .findFirst().orElseThrow();

        SessionHolder supSession = login("supervisor.planta2");
        mockMvc.perform(get("/api/v1/plants/" + planta4.getId())
                .session(supSession.session())
                .cookie(supSession.sessionCookie()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/v1/plants/{id} for non-existent plant returns 404 RESOURCE_NOT_FOUND")
    void getNonExistentPlantReturns404() throws Exception {
        SessionHolder adminSession = login("admin.demo");
        mockMvc.perform(get("/api/v1/plants/" + UUID.randomUUID())
                .session(adminSession.session())
                .cookie(adminSession.sessionCookie()))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/users returns users without passwordHash and lists scopes")
    void listUsersDoesNotExposePasswordHash() throws Exception {
        SessionHolder adminSession = login("admin.demo");
        mockMvc.perform(get("/api/v1/users")
                .session(adminSession.session())
                .cookie(adminSession.sessionCookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].username").isNotEmpty())
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
            .andExpect(jsonPath("$[0].scopes").isArray());
    }

    @Test
    @DisplayName("Create user and assign scope successfully")
    void createUserAndAssignScope() throws Exception {
        SessionHolder adminSession = login("admin.demo");

        Plant planta2 = plantRepository.findAll().stream()
            .filter(p -> "PL-02".equals(p.getCode()))
            .findFirst().orElseThrow();

        String createUserPayload = """
            {
                "companyId": "%s",
                "username": "nuevo.operario",
                "password": "Password123!",
                "roleCodes": ["OPERARIO"]
            }
            """.formatted(planta2.getCompany().getId());

        MvcResult createResult = mockMvc.perform(post("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createUserPayload)
                .session(adminSession.session())
                .cookie(adminSession.sessionCookie())
                .cookie(adminSession.xsrfCookie())
                .header("X-XSRF-TOKEN", adminSession.xsrfCookie().getValue()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("nuevo.operario"))
            .andExpect(jsonPath("$.roles[0]").value("OPERARIO"))
            .andReturn();

        String userId = com.jayway.jsonpath.JsonPath.read(createResult.getResponse().getContentAsString(), "$.id");

        String assignScopePayload = """
            {
                "scopes": [
                    {
                        "scopeType": "PLANT",
                        "plantId": "%s"
                    }
                ]
            }
            """.formatted(planta2.getId());

        mockMvc.perform(post("/api/v1/users/" + userId + "/scopes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(assignScopePayload)
                .session(adminSession.session())
                .cookie(adminSession.sessionCookie())
                .cookie(adminSession.xsrfCookie())
                .header("X-XSRF-TOKEN", adminSession.xsrfCookie().getValue()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scopes[0].scopeType").value("PLANT"))
            .andExpect(jsonPath("$.scopes[0].plantId").value(planta2.getId().toString()));
    }
}
