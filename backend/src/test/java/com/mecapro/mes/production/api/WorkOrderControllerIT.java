package com.mecapro.mes.production.api;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Task 5 - WorkOrderController Integration Tests")
class WorkOrderControllerIT extends ProductionApiBaseIT {

    @Nested
    @DisplayName("Authentication and CSRF verification")
    class AuthenticationAndCsrf {

        @Test
        @DisplayName("Unauthenticated request to list work orders returns 401 UNAUTHENTICATED")
        void listWorkOrdersUnauthenticatedReturns401() throws Exception {
            getUnauthenticated("/api/v1/work-orders")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("Unauthenticated request to create work order returns 401 UNAUTHENTICATED")
        void createWorkOrderUnauthenticatedReturns401() throws Exception {
            String payload = """
                    {
                        "plantId": "%s",
                        "customerId": "%s",
                        "code": "WO-UNAUTH-%s",
                        "itemId": "%s",
                        "origin": "EXTERNAL",
                        "customerReference": "REF-01",
                        "description": "Unauth order",
                        "requestedQty": 10,
                        "unitOfMeasure": "UND",
                        "requiredDate": "%s"
                    }
                    """.formatted(plant2.getId(), customer.getId(), suffix, item.getId(), LocalDate.now().plusDays(5));

            postUnauthenticatedWithCsrf("/api/v1/work-orders", payload)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("POST /api/v1/work-orders without CSRF token returns 403 ACCESS_DENIED")
        void createWorkOrderWithoutCsrfReturns403() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "plantId": "%s",
                        "customerId": "%s",
                        "code": "WO-NOCSRF-%s",
                        "itemId": "%s",
                        "origin": "EXTERNAL",
                        "customerReference": "REF-01",
                        "description": "No csrf order",
                        "requestedQty": 10,
                        "unitOfMeasure": "UND",
                        "requiredDate": "%s"
                    }
                    """.formatted(plant2.getId(), customer.getId(), suffix, item.getId(), LocalDate.now().plusDays(5));

            postWithoutCsrf("/api/v1/work-orders", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("PATCH /api/v1/work-orders/{id} without CSRF token returns 403 ACCESS_DENIED")
        void patchWorkOrderWithoutCsrfReturns403() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-CSRFPATCH-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "REF", "Test", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );

            String payload = """
                    {
                        "customerReference": "REF-UPD",
                        "description": "Updated notes",
                        "requiredDate": "%s"
                    }
                    """.formatted(LocalDate.now().plusDays(10));

            patchWithoutCsrf("/api/v1/work-orders/" + wo.getId(), payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("Authorization and Permission verification")
    class AuthorizationAndPermissions {

        @Test
        @DisplayName("User without ORDEN_TRABAJO_VER receives 403 ACCESS_DENIED on list")
        void userWithoutPermissionCannotListWorkOrders() throws Exception {
            SessionHolder session = login(noPermUsername);
            getWithAuth("/api/v1/work-orders", session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("User without ORDEN_TRABAJO_CREAR receives 403 ACCESS_DENIED on create")
        void userWithoutPermissionCannotCreateWorkOrder() throws Exception {
            SessionHolder session = login(noPermUsername);
            String payload = """
                    {
                        "plantId": "%s",
                        "customerId": "%s",
                        "code": "WO-NOPERM-%s",
                        "itemId": "%s",
                        "origin": "EXTERNAL",
                        "customerReference": "REF-01",
                        "description": "Desc",
                        "requestedQty": 10,
                        "unitOfMeasure": "UND"
                    }
                    """.formatted(plant2.getId(), customer.getId(), suffix, item.getId());

            postWithAuth("/api/v1/work-orders", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor of Plant 2 cannot access Plant 4 work order (Anti-IDOR on GET)")
        void supervisorCannotGetWorkOrderOfOtherPlant() throws Exception {
            User creator = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woPlant4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "REF-P4", "Plant 4 Order", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );

            SessionHolder sup2Session = login(supervisorPlant2Username);
            getWithAuth("/api/v1/work-orders/" + woPlant4.getId(), sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor of Plant 2 cannot mutate Plant 4 work order (Anti-IDOR on PATCH, Confirm, Cancel)")
        void supervisorCannotMutateWorkOrderOfOtherPlant() throws Exception {
            User creator = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woPlant4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-MUT-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "REF-P4", "Plant 4 Order", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );

            SessionHolder sup2Session = login(supervisorPlant2Username);

            // PATCH out of scope
            String patchPayload = """
                    {
                        "customerReference": "REF-HACK",
                        "description": "Hacked notes"
                    }
                    """;
            patchWithAuth("/api/v1/work-orders/" + woPlant4.getId(), patchPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Confirm out of scope
            postWithAuth("/api/v1/work-orders/" + woPlant4.getId() + "/confirm", "{}", sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Cancel out of scope
            String cancelPayload = """
                    {
                        "reason": "Attempted cancel"
                    }
                    """;
            postWithAuth("/api/v1/work-orders/" + woPlant4.getId() + "/cancel", cancelPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("CRUD and Domain Invariant verification")
    class CrudAndDomainOperations {

        @Test
        @DisplayName("Create WorkOrder succeeds (201 Created) with EXTERNAL origin and DRAFT status")
        void createCustomerWorkOrderSucceeds() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            String woCode = "WO-NEW-CUST-" + suffix;
            String payload = """
                    {
                        "plantId": "%s",
                        "customerId": "%s",
                        "code": "%s",
                        "itemId": "%s",
                        "origin": "EXTERNAL",
                        "customerReference": "PO-999",
                        "description": "Fabricacion Engranajes",
                        "requestedQty": 250,
                        "unitOfMeasure": "UND",
                        "requiredDate": "%s"
                    }
                    """.formatted(plant2.getId(), customer.getId(), woCode, item.getId(), LocalDate.now().plusDays(10));

            postWithAuth("/api/v1/work-orders", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.code").value(woCode))
                    .andExpect(jsonPath("$.status").value("DRAFT"))
                    .andExpect(jsonPath("$.origin").value("EXTERNAL"))
                    .andExpect(jsonPath("$.customerReference").value("PO-999"))
                    .andExpect(jsonPath("$.requestedQty").value(250))
                    .andExpect(jsonPath("$.unitOfMeasure").value("UND"))
                    .andExpect(jsonPath("$.plant.id").value(plant2.getId().toString()))
                    .andExpect(jsonPath("$.customer.id").value(customer.getId().toString()));
        }

        @Test
        @DisplayName("Create WorkOrder succeeds (201 Created) with INTERNAL origin and null customer")
        void createInternalWorkOrderSucceeds() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            String woCode = "WO-NEW-INT-" + suffix;
            String payload = """
                    {
                        "plantId": "%s",
                        "code": "%s",
                        "itemId": "%s",
                        "origin": "INTERNAL",
                        "description": "Stock Repuesto Interno",
                        "requestedQty": 50,
                        "unitOfMeasure": "UND"
                    }
                    """.formatted(plant2.getId(), woCode, item.getId());

            postWithAuth("/api/v1/work-orders", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value(woCode))
                    .andExpect(jsonPath("$.status").value("DRAFT"))
                    .andExpect(jsonPath("$.origin").value("INTERNAL"))
                    .andExpect(jsonPath("$.customer").doesNotExist());
        }

        @Test
        @DisplayName("List WorkOrders respects plant scopes and status filters")
        void listWorkOrdersFiltersByScopeAndStatus() throws Exception {
            User creator = userRepository.findByUsername(adminUsername).orElseThrow();
            // Create 1 in Plant 2, 1 in Plant 4
            WorkOrder woP2 = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-P2-LIST-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "R1", "Order P2", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            WorkOrder woP4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-LIST-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "R2", "Order P4", BigDecimal.valueOf(200), "UND", null, null, creator.getId()
            );

            // Supervisor Plant 2 only sees woP2
            SessionHolder sup2Session = login(supervisorPlant2Username);
            getWithAuth("/api/v1/work-orders", sup2Session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == '" + woP2.getId() + "')]").exists())
                    .andExpect(jsonPath("$[?(@.id == '" + woP4.getId() + "')]").doesNotExist());

            // Supervisor Plant 4 only sees woP4
            SessionHolder sup4Session = login(supervisorPlant4Username);
            getWithAuth("/api/v1/work-orders", sup4Session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == '" + woP4.getId() + "')]").exists())
                    .andExpect(jsonPath("$[?(@.id == '" + woP2.getId() + "')]").doesNotExist());

            // Admin sees both
            SessionHolder adminSession = login(adminUsername);
            getWithAuth("/api/v1/work-orders", adminSession)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == '" + woP2.getId() + "')]").exists())
                    .andExpect(jsonPath("$[?(@.id == '" + woP4.getId() + "')]").exists());

            // Filter by plantId for Supervisor Plant 2 querying their own plant succeeds
            getWithAuth("/api/v1/work-orders?plantId=" + plant2.getId(), sup2Session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == '" + woP2.getId() + "')]").exists());

            // Filter by plantId for Supervisor Plant 2 querying Plant 4 fails with 403
            getWithAuth("/api/v1/work-orders?plantId=" + plant4.getId(), sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Get WorkOrder by ID returns full representation (200 OK)")
        void getWorkOrderByIdSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-GET-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-GET", "Desc Get", BigDecimal.valueOf(150), "UND",
                    null, LocalDate.now().plusDays(7), creator.getId()
            );

            SessionHolder session = login(supervisorPlant2Username);
            getWithAuth("/api/v1/work-orders/" + wo.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(wo.getId().toString()))
                    .andExpect(jsonPath("$.code").value(wo.getCode()))
                    .andExpect(jsonPath("$.plant.code").value(plant2.getCode()))
                    .andExpect(jsonPath("$.customer.code").value(customer.getCode()))
                    .andExpect(jsonPath("$.requestedQty").value(150));
        }

        @Test
        @DisplayName("Patch WorkOrder in DRAFT updates fields (200 OK)")
        void patchWorkOrderInDraftSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-PATCH-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P", "Desc P", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );

            SessionHolder session = login(supervisorPlant2Username);
            String updatePayload = """
                    {
                        "customerReference": "PO-NEW-REF",
                        "description": "Updated description",
                        "requiredDate": "%s"
                    }
                    """.formatted(LocalDate.now().plusDays(15));

            patchWithAuth("/api/v1/work-orders/" + wo.getId(), updatePayload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerReference").value("PO-NEW-REF"))
                    .andExpect(jsonPath("$.description").value("Updated description"))
                    .andExpect(jsonPath("$.requiredDate").value(LocalDate.now().plusDays(15).toString()));

            WorkOrder reloaded = workOrderRepository.findById(wo.getId()).orElseThrow();
            assertThat(reloaded.getCustomerReference()).isEqualTo("PO-NEW-REF");
            assertThat(reloaded.getDescription()).isEqualTo("Updated description");
            assertThat(reloaded.getRequiredDate()).isEqualTo(LocalDate.now().plusDays(15));
        }

        @Test
        @DisplayName("Patch WorkOrder when CONFIRMED returns 409 CONFLICT (OrderFrozenException)")
        void patchWorkOrderConfirmedReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-FRZ-PATCH-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-F", "Desc F", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-FRZ-" + suffix, 1, BigDecimal.valueOf(100), "UND", HpPriority.NORMAL, "HP", creator.getId());
            operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torneado preliminar", 60, Set.of(capTorno.getId()), creator.getId());
            workOrderService.confirmWorkOrder(wo.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String updatePayload = """
                    {
                        "customerReference": "FROZEN-REF",
                        "description": "Frozen attempt"
                    }
                    """;

            patchWithAuth("/api/v1/work-orders/" + wo.getId(), updatePayload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("Confirm WorkOrder transitions status to CONFIRMED and first Op to READY (200 OK)")
        void confirmWorkOrderSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-CONFIRM-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-C", "Desc C", BigDecimal.valueOf(80), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-CONFIRM-" + suffix, 1, BigDecimal.valueOf(80), "UND", HpPriority.NORMAL, "HP", creator.getId());
            operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torneado", 45, Set.of(capTorno.getId()), creator.getId());
            operationService.addOperation(hp.getId(), 20, "OP-20", "FRESADO", "Fresado", 30, Set.of(capFresa.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/confirm", "{}", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(wo.getId().toString()))
                    .andExpect(jsonPath("$.status").value("CONFIRMED"));

            Hp reloadedHp = hpRepository.findById(hp.getId()).orElseThrow();
            assertThat(reloadedHp.getStatus()).isEqualTo(HpStatus.PLANNED);

            List<Operation> ops = operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId());
            assertThat(ops.get(0).getStatus()).isEqualTo(OperationStatus.READY);
            assertThat(ops.get(1).getStatus()).isEqualTo(OperationStatus.PENDING);
        }

        @Test
        @DisplayName("Confirm WorkOrder without active HPs returns 409 CONFLICT")
        void confirmWorkOrderWithoutHpsReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-NOHP-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-N", "Desc N", BigDecimal.valueOf(80), "UND", null, null, creator.getId()
            );

            SessionHolder session = login(supervisorPlant2Username);
            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/confirm", "{}", session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("Cancel WorkOrder transitions to CANCELLED and cascades to HPs and Operations (200 OK)")
        void cancelWorkOrderCascadesCancellation() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-CANCEL-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-C", "Desc C", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-CANC-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());
            Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torneado", 45, Set.of(capTorno.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String cancelPayload = """
                    {
                        "reason": "Cliente canceló pedido comercial"
                    }
                    """;

            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/cancel", cancelPayload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.cancellationReason").value("Cliente canceló pedido comercial"));

            Hp reloadedHp = hpRepository.findById(hp.getId()).orElseThrow();
            assertThat(reloadedHp.getStatus()).isEqualTo(HpStatus.CANCELLED);

            Operation reloadedOp = operationRepository.findById(op.getId()).orElseThrow();
            assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        }

        @Test
        @DisplayName("Validation error on create WorkOrder returns 400 VALIDATION_ERROR")
        void createWorkOrderValidationErrorReturns400() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            String invalidPayload = """
                    {
                        "plantId": "%s",
                        "code": "",
                        "origin": null,
                        "description": "",
                        "requestedQty": -5,
                        "unitOfMeasure": ""
                    }
                    """.formatted(plant2.getId());

            postWithAuth("/api/v1/work-orders", invalidPayload, session)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors").isArray());
        }

        @Test
        @DisplayName("Request non-existent work order returns 404 RESOURCE_NOT_FOUND")
        void nonExistentWorkOrderReturns404() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);
            UUID nonExistentId = UUID.randomUUID();

            getWithAuth("/api/v1/work-orders/" + nonExistentId, session)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }
    }
}
