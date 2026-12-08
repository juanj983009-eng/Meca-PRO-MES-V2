package com.mecapro.mes.security;

import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CsrfProtectionIT extends PostgresContainerBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    private MockMvc mockMvc;
    private final String rawPassword = "ValidPassword123!";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();

        Instant now = Instant.now();
        Company company = companyRepository.findByCode("CMP-CSRF-01")
            .orElseGet(() -> companyRepository.save(new Company(UUID.randomUUID(), "CMP-CSRF-01", "Meca-PRO CSRF Testing S.A.", null, true, now, now)));

        Role adminRole = roleRepository.findByCode("ADMINISTRADOR")
            .orElseGet(() -> roleRepository.save(new Role(UUID.randomUUID(), "ADMINISTRADOR", "Administrador", null, now)));

        userRepository.findByUsername("csrf.user").ifPresent(userRepository::delete);

        User user = new User(
            UUID.randomUUID(),
            company,
            null,
            "csrf.user",
            passwordEncoder.encode(rawPassword),
            UserStatus.ACTIVE,
            now,
            now
        );
        user.addRole(adminRole);
        userRepository.save(user);
    }

    private Cookie fetchCsrfCookie() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andReturn();

        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        return xsrfCookie;
    }

    record SessionHolder(org.springframework.mock.web.MockHttpSession session, Cookie cookie) {}

    private SessionHolder loginAndGetSession(Cookie xsrfCookie) throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"csrf.user\",\"password\":\"" + rawPassword + "\"}")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andReturn();

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        org.springframework.mock.web.MockHttpSession session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession();
        return new SessionHolder(session, sessionCookie);
    }

    @Test
    @DisplayName("7. Mutación con sesión y X-XSRF-TOKEN válido responde 200 OK")
    void mutationWithValidSessionAndCsrfSucceeds() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();
        SessionHolder holder = loginAndGetSession(xsrfCookie);

        mockMvc.perform(post("/api/v1/test/scope/mutation")
                .session(holder.session())
                .cookie(holder.cookie())
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result").value("mutated"));
    }

    @Test
    @DisplayName("8. Mutación con sesión pero SIN X-XSRF-TOKEN responde 403 ACCESS_DENIED")
    void mutationWithSessionWithoutCsrfHeaderReturns403AccessDenied() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();
        SessionHolder holder = loginAndGetSession(xsrfCookie);

        mockMvc.perform(post("/api/v1/test/scope/mutation")
                .session(holder.session())
                .cookie(holder.cookie())
                .cookie(xsrfCookie))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("9. Mutación con sesión y X-XSRF-TOKEN alterado responde 403 ACCESS_DENIED")
    void mutationWithSessionAndAlteredCsrfHeaderReturns403AccessDenied() throws Exception {
        Cookie xsrfCookie = fetchCsrfCookie();
        SessionHolder holder = loginAndGetSession(xsrfCookie);

        mockMvc.perform(post("/api/v1/test/scope/mutation")
                .session(holder.session())
                .cookie(holder.cookie())
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", "tampered-token-value-12345"))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Login mutable sin cabecera X-XSRF-TOKEN responde 403 ACCESS_DENIED")
    void loginWithoutCsrfTokenReturns403AccessDenied() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"csrf.user\",\"password\":\"" + rawPassword + "\"}"))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.status").value(403));
    }
}
