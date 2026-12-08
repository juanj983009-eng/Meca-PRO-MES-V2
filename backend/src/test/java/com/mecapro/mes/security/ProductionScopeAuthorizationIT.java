package com.mecapro.mes.security;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.api.ProductionApiBaseIT;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Task 5 - Production Scope and IDOR Authorization Security IT")
class ProductionScopeAuthorizationIT extends ProductionApiBaseIT {

    @Nested
    @DisplayName("Cross-Plant IDOR Enforcement (Plant 2 vs Plant 4)")
    class CrossPlantIdor {

        @Test
        @DisplayName("Supervisor Plant 2 cannot view WorkOrder of Plant 4 (403 ACCESS_DENIED)")
        void supervisorCannotViewCrossPlantWorkOrder() throws Exception {
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woP4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-IDOR1-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P4", "Desc P4", BigDecimal.valueOf(100), "UND", null, null, admin.getId()
            );

            SessionHolder sup2Session = login(supervisorPlant2Username);

            getWithAuth("/api/v1/work-orders/" + woP4.getId(), sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor Plant 2 cannot mutate WorkOrder of Plant 4 (403 ACCESS_DENIED)")
        void supervisorCannotMutateCrossPlantWorkOrder() throws Exception {
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woP4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-IDOR2-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P4", "Desc P4", BigDecimal.valueOf(100), "UND", null, null, admin.getId()
            );

            SessionHolder sup2Session = login(supervisorPlant2Username);

            // PATCH
            String patchPayload = """
                    {
                        "customerReference": "HACK-REF",
                        "description": "Hacked"
                    }
                    """;
            patchWithAuth("/api/v1/work-orders/" + woP4.getId(), patchPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // CONFIRM
            postWithAuth("/api/v1/work-orders/" + woP4.getId() + "/confirm", "{}", sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // CANCEL
            String cancelPayload = """
                    {
                        "reason": "Cross plant cancel"
                    }
                    """;
            postWithAuth("/api/v1/work-orders/" + woP4.getId() + "/cancel", cancelPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor Plant 2 cannot create HP in WorkOrder of Plant 4 (403 ACCESS_DENIED)")
        void supervisorCannotCreateHpInCrossPlantWorkOrder() throws Exception {
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woP4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-IDOR3-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P4", "Desc P4", BigDecimal.valueOf(100), "UND", null, null, admin.getId()
            );

            SessionHolder sup2Session = login(supervisorPlant2Username);
            String hpPayload = """
                    {
                        "code": "HP-CROSS-%s",
                        "sequenceInOrder": 1,
                        "plannedQty": 50,
                        "unitOfMeasure": "UND",
                        "priority": "NORMAL",
                        "description": "Cross HP"
                    }
                    """.formatted(suffix);

            postWithAuth("/api/v1/work-orders/" + woP4.getId() + "/hps", hpPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("Supervisor Plant 2 cannot create Operation in HP of Plant 4 (403 ACCESS_DENIED)")
        void supervisorCannotCreateOperationInCrossPlantHp() throws Exception {
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder woP4 = workOrderService.createWorkOrder(
                    company.getId(), plant4.getId(), customer.getId(), "WO-P4-IDOR4-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P4", "Desc P4", BigDecimal.valueOf(100), "UND", null, null, admin.getId()
            );
            Hp hpP4 = hpService.createHp(woP4.getId(), "HP-P4-" + suffix, 1, BigDecimal.valueOf(100), "UND", HpPriority.NORMAL, "HP", admin.getId());

            SessionHolder sup2Session = login(supervisorPlant2Username);
            String opPayload = """
                    {
                        "sequenceNo": 10,
                        "code": "OP-CROSS",
                        "operationType": "TORNEADO",
                        "description": "Cross Op",
                        "estimatedDurationMinutes": 30,
                        "requiredCapabilityIds": []
                    }
                    """;

            postWithAuth("/api/v1/hps/" + hpP4.getId() + "/operations", opPayload, sup2Session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("AREA-Only Scope Restrictions")
    class AreaOnlyScopeRestrictions {

        @Test
        @DisplayName("User with only AREA scope receives 403 ACCESS_DENIED on WorkOrder endpoints")
        void areaUserCannotAccessWorkOrderEndpoints() throws Exception {
            SessionHolder areaSession = login(operarioArea2Username);

            // List WorkOrders
            getWithAuth("/api/v1/work-orders", areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Create WorkOrder
            String createPayload = """
                    {
                        "plantId": "%s",
                        "customerId": "%s",
                        "code": "WO-AREA-%s",
                        "itemId": "%s",
                        "origin": "EXTERNAL",
                        "customerReference": "REF",
                        "description": "Area order",
                        "requestedQty": 10,
                        "unitOfMeasure": "UND"
                    }
                    """.formatted(plant2.getId(), customer.getId(), suffix, item.getId());
            postWithAuth("/api/v1/work-orders", createPayload, areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Get WorkOrder
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-AREA-GET-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "REF", "Area order", BigDecimal.TEN, "UND", null, null, admin.getId()
            );
            getWithAuth("/api/v1/work-orders/" + wo.getId(), areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("User with only AREA scope receives 403 ACCESS_DENIED on HP and Operation endpoints")
        void areaUserCannotAccessHpAndOperationEndpoints() throws Exception {
            User admin = userRepository.findByUsername(adminUsername).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-AREA-HP-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "REF", "Area order", BigDecimal.TEN, "UND", null, null, admin.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-AREA-" + suffix, 1, BigDecimal.TEN, "UND", HpPriority.NORMAL, "HP", admin.getId());

            SessionHolder areaSession = login(operarioArea2Username);

            // Create HP
            String hpPayload = """
                    {
                        "code": "HP-AREA-2-%s",
                        "sequenceInOrder": 2,
                        "plannedQty": 5,
                        "unitOfMeasure": "UND",
                        "priority": "NORMAL",
                        "description": "HP"
                    }
                    """.formatted(suffix);
            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/hps", hpPayload, areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

            // Create Operation
            String opPayload = """
                    {
                        "sequenceNo": 10,
                        "code": "OP-AREA",
                        "operationType": "TORN",
                        "description": "Torno",
                        "estimatedDurationMinutes": 20,
                        "requiredCapabilityIds": []
                    }
                    """;
            postWithAuth("/api/v1/hps/" + hp.getId() + "/operations", opPayload, areaSession)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Nested
    @DisplayName("Data Integrity Protection without SQL Leakage")
    class DataIntegrityProtection {

        @Test
        @DisplayName("DataIntegrityViolationException returns 409 CONFLICT without SQL or constraint leak")
        void dataIntegrityExceptionReturns409WithoutSqlLeak() throws Exception {
            SessionHolder session = login(supervisorPlant2Username);

            getWithAuth("/test-fixtures/data-integrity", session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"))
                    .andExpect(jsonPath("$.detail").value("A data integrity conflict occurred"))
                    .andExpect(content().string(not(containsString("fk_operations_hp"))))
                    .andExpect(content().string(not(containsString("PSQLException"))))
                    .andExpect(content().string(not(containsString("app.operations"))));
        }
    }
}
