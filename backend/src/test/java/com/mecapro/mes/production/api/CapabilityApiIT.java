package com.mecapro.mes.production.api;

import com.jayway.jsonpath.JsonPath;
import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CapabilityApiIT extends ProductionApiBaseIT {

    @Test
    @DisplayName("GET /api/v1/capabilities - unauthenticated request returns 401")
    void unauthenticatedReturns401() throws Exception {
        getUnauthenticated("/api/v1/capabilities")
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/capabilities - user without OPERACION_CREAR or OPERACION_EDITAR returns 403")
    void authenticatedWithoutPermissionsReturns403() throws Exception {
        SessionHolder session = login(noPermUsername);

        getWithAuth("/api/v1/capabilities", session)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/capabilities - user with only OPERACION_CREAR returns 200")
    void userWithOnlyOperacionCrearReturns200() throws Exception {
        String username = createUserWithSinglePermission("OPERACION_CREAR");
        SessionHolder session = login(username);

        getWithAuth("/api/v1/capabilities", session)
                .andExpect(status().isOk())
                .andExpect(content().string(not(emptyString())));
    }

    @Test
    @DisplayName("GET /api/v1/capabilities - user with only OPERACION_EDITAR returns 200")
    void userWithOnlyOperacionEditarReturns200() throws Exception {
        String username = createUserWithSinglePermission("OPERACION_EDITAR");
        SessionHolder session = login(username);

        getWithAuth("/api/v1/capabilities", session)
                .andExpect(status().isOk())
                .andExpect(content().string(not(emptyString())));
    }

    @Test
    @DisplayName("GET /api/v1/capabilities - returns existing demo capabilities with id, code, name ordered deterministically by code ASC")
    void returnsCapabilitiesOrderedByCodeAscWithExactContract() throws Exception {
        SessionHolder session = login(supervisorPlant2Username);

        MvcResult result = getWithAuth("/api/v1/capabilities", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andReturn();

        String json = result.getResponse().getContentAsString();
        List<Map<String, Object>> capabilities = JsonPath.read(json, "$");

        assertThat(capabilities).isNotEmpty();

        // Check that demo capabilities (from baseSetUp: capTorno, capFresa) are present
        List<String> codes = JsonPath.read(json, "$[*].code");
        assertThat(codes).contains(capTorno.getCode(), capFresa.getCode());

        // Check deterministic ordering by code ASC
        for (int i = 0; i < codes.size() - 1; i++) {
            assertThat(codes.get(i)).isLessThanOrEqualTo(codes.get(i + 1));
        }

        // Check that each item contains exactly id, code, name and no extra fields
        for (Map<String, Object> cap : capabilities) {
            assertThat(cap).containsOnlyKeys("id", "code", "name");
            assertThat(cap.get("id")).isNotNull();
            assertThat(cap.get("code")).isNotNull();
            assertThat(cap.get("name")).isNotNull();
        }
    }

    @Test
    @DisplayName("GET /api/v1/capabilities - succeeds without mutative CSRF token (GET does not require X-XSRF-TOKEN)")
    void getDoesNotRequireCsrfToken() throws Exception {
        SessionHolder session = login(supervisorPlant2Username);

        // getWithAuth performs GET without X-XSRF-TOKEN header
        getWithAuth("/api/v1/capabilities", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    private String createUserWithSinglePermission(String permissionCode) {
        String username = "user." + permissionCode.toLowerCase().replace('_', '.') + "." + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        Permission perm = permissionRepository.findByCode(permissionCode).orElseThrow();
        Role role = new Role(UUID.randomUUID(), "ROLE_" + UUID.randomUUID().toString().substring(0, 8), "Role " + permissionCode, null, now);
        role.addPermission(perm);
        role = roleRepository.save(role);

        User user = new User(UUID.randomUUID(), company, null, username, passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now);
        user.addRole(role);
        user = userRepository.save(user);
        userScopeRepository.save(UserScope.ofPlant(user, plant2, now));

        return username;
    }
}
