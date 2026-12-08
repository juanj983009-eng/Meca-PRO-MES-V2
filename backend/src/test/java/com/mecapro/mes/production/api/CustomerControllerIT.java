package com.mecapro.mes.production.api;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Task 5 - CustomerController Integration Tests")
class CustomerControllerIT extends ProductionApiBaseIT {

    @Test
    @DisplayName("List customers by company returns customer collection (200 OK)")
    void listCustomersByCompanySucceeds() throws Exception {
        SessionHolder session = login(supervisorPlant2Username);

        getWithAuth("/api/v1/companies/" + company.getId() + "/customers", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[?(@.id == '" + customer.getId() + "')].code").value(customer.getCode()));
    }

    @Test
    @DisplayName("Create customer with CLIENTE_GESTIONAR and COMPANY scope succeeds (201 Created)")
    void createCustomerWithCompanyScopeSucceeds() throws Exception {
        SessionHolder adminSession = login(adminUsername);
        String custCode = "CLI-NEW-" + suffix;
        String payload = """
                {
                    "code": "%s",
                    "name": "Industrias Metalurgicas S.A.C.",
                    "taxId": "20456789012"
                }
                """.formatted(custCode);

        postWithAuth("/api/v1/companies/" + company.getId() + "/customers", payload, adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.code").value(custCode))
                .andExpect(jsonPath("$.name").value("Industrias Metalurgicas S.A.C."))
                .andExpect(jsonPath("$.taxId").value("20456789012"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Create customer by user with only PLANT scope returns 403 ACCESS_DENIED (Strict Company Scope)")
    void createCustomerWithPlantScopeForbidden() throws Exception {
        // Even if a user in Plant 2 had CLIENTE_GESTIONAR, strict company scope prevents managing company-wide master data
        Instant now = Instant.now();
        Permission permClienteGest = permissionRepository.findByCode("CLIENTE_GESTIONAR").orElseThrow();
        Role roleWithGest = roleRepository.save(new Role(UUID.randomUUID(), "ROLE_PLANT_GEST_" + suffix, "Role with gest", null, now));
        roleWithGest.addPermission(permClienteGest);
        roleWithGest = roleRepository.save(roleWithGest);

        String plantGestUser = "plant.gest." + suffix;
        User user = new User(UUID.randomUUID(), company, null, plantGestUser, passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now);
        user.addRole(roleWithGest);
        user = userRepository.save(user);
        userScopeRepository.save(UserScope.ofPlant(user, plant2, now));

        SessionHolder session = login(plantGestUser);
        String payload = """
                {
                    "code": "CLI-REJECT-%s",
                    "name": "Rechazado",
                    "taxId": "12345678"
                }
                """.formatted(suffix);

        postWithAuth("/api/v1/companies/" + company.getId() + "/customers", payload, session)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Patch customer with CLIENTE_GESTIONAR and COMPANY scope succeeds (200 OK)")
    void patchCustomerSucceeds() throws Exception {
        SessionHolder adminSession = login(adminUsername);
        String payload = """
                {
                    "name": "Nombre Actualizado S.A.",
                    "taxId": "20999999999",
                    "status": "ACTIVE"
                }
                """;

        patchWithAuth("/api/v1/customers/" + customer.getId(), payload, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(customer.getId().toString()))
                .andExpect(jsonPath("$.name").value("Nombre Actualizado S.A."))
                .andExpect(jsonPath("$.taxId").value("20999999999"));
    }

    @Test
    @DisplayName("Patch customer by user with only PLANT scope returns 403 ACCESS_DENIED (Strict Company Scope)")
    void patchCustomerWithPlantScopeForbidden() throws Exception {
        Instant now = Instant.now();
        Permission permClienteGest = permissionRepository.findByCode("CLIENTE_GESTIONAR").orElseThrow();
        Role roleWithGest = roleRepository.save(new Role(UUID.randomUUID(), "ROLE_PLANT_GEST_PATCH_" + suffix, "Role with gest patch", null, now));
        roleWithGest.addPermission(permClienteGest);
        roleWithGest = roleRepository.save(roleWithGest);

        String plantGestUser = "plant.gest.patch." + suffix;
        User user = new User(UUID.randomUUID(), company, null, plantGestUser, passwordEncoder.encode(TEST_PASSWORD), UserStatus.ACTIVE, now, now);
        user.addRole(roleWithGest);
        user = userRepository.save(user);
        userScopeRepository.save(UserScope.ofPlant(user, plant2, now));

        SessionHolder session = login(plantGestUser);
        String payload = """
                {
                    "name": "Intento de mutacion con scope planta",
                    "taxId": "20999999999"
                }
                """;

        patchWithAuth("/api/v1/customers/" + customer.getId(), payload, session)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Validation error on create customer returns 400 VALIDATION_ERROR")
    void createCustomerValidationErrorReturns400() throws Exception {
        SessionHolder adminSession = login(adminUsername);
        String invalidPayload = """
                {
                    "code": "",
                    "name": ""
                }
                """;

        postWithAuth("/api/v1/companies/" + company.getId() + "/customers", invalidPayload, adminSession)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    @DisplayName("Get non-existent customer returns 404 RESOURCE_NOT_FOUND")
    void nonExistentCustomerReturns404() throws Exception {
        SessionHolder adminSession = login(adminUsername);
        UUID nonExistentId = UUID.randomUUID();

        getWithAuth("/api/v1/customers/" + nonExistentId, adminSession)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }
}
