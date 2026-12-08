package com.mecapro.mes.production.api;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Task 5 - HpController and OperationController Integration Tests")
class HpAndOperationControllerIT extends ProductionApiBaseIT {

    @Nested
    @DisplayName("HP Controller Operations and Invariants")
    class HpOperationsAndInvariants {

        @Test
        @DisplayName("Create HP succeeds (201 Created) with PLANNED status")
        void createHpSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-01-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-HP", "Desc HP", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "code": "HP-01-%s",
                        "sequenceInOrder": 1,
                        "plannedQty": 60,
                        "unitOfMeasure": "UND",
                        "priority": "NORMAL",
                        "description": "Lote 1 de 60"
                    }
                    """.formatted(suffix);

            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/hps", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.code").value("HP-01-" + suffix))
                    .andExpect(jsonPath("$.sequenceInOrder").value(1))
                    .andExpect(jsonPath("$.plannedQty").value(60))
                    .andExpect(jsonPath("$.unitOfMeasure").value("UND"))
                    .andExpect(jsonPath("$.status").value("PLANNED"))
                    .andExpect(jsonPath("$.priority").value("NORMAL"));
        }

        @Test
        @DisplayName("Create HP exceeding WorkOrder requested quantity returns 409 CONFLICT (QuantityExceededException)")
        void createHpExceedingQuantityReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-EXC-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-EXC", "Desc EXC", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );

            hpService.createHp(wo.getId(), "HP-EXC-1-" + suffix, 1, BigDecimal.valueOf(70), "UND", HpPriority.NORMAL, "HP 1", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            // Remaining is 30, attempting to create 40
            String payload = """
                    {
                        "code": "HP-EXC-2-%s",
                        "sequenceInOrder": 2,
                        "plannedQty": 40,
                        "unitOfMeasure": "UND",
                        "priority": "NORMAL",
                        "description": "HP 2"
                    }
                    """.formatted(suffix);

            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/hps", payload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("Create HP with incompatible unit of measure returns 409 CONFLICT (UnitOfMeasureMismatchException)")
        void createHpIncompatibleUomReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-UOM-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-UOM", "Desc UOM", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "code": "HP-UOM-%s",
                        "sequenceInOrder": 1,
                        "plannedQty": 50,
                        "unitOfMeasure": "KG",
                        "priority": "NORMAL",
                        "description": "HP Incompatible UOM"
                    }
                    """.formatted(suffix);

            postWithAuth("/api/v1/work-orders/" + wo.getId() + "/hps", payload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("List HPs for WorkOrder returns ordered collection (200 OK)")
        void listHpsForWorkOrderSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-LST-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-LST", "Desc LST", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            hpService.createHp(wo.getId(), "HP-LST-1-" + suffix, 1, BigDecimal.valueOf(40), "UND", HpPriority.NORMAL, "HP 1", creator.getId());
            hpService.createHp(wo.getId(), "HP-LST-2-" + suffix, 2, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP 2", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            getWithAuth("/api/v1/work-orders/" + wo.getId() + "/hps", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].sequenceInOrder").value(1))
                    .andExpect(jsonPath("$[1].sequenceInOrder").value(2));
        }

        @Test
        @DisplayName("Patch HP in DRAFT updates plannedQty and description (200 OK)")
        void patchHpInDraftSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-PTCH-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P", "Desc P", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-PTCH-" + suffix, 1, BigDecimal.valueOf(40), "UND", HpPriority.NORMAL, "Original Desc", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "plannedQty": 55,
                        "description": "Updated Desc"
                    }
                    """;

            patchWithAuth("/api/v1/hps/" + hp.getId(), payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.plannedQty").value(55))
                    .andExpect(jsonPath("$.description").value("Updated Desc"));
        }

        @Test
        @DisplayName("Patch HP after WorkOrder is CONFIRMED returns 409 CONFLICT (OrderFrozenException)")
        void patchHpAfterConfirmationReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-FRZ-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-F", "Desc F", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-FRZ-" + suffix, 1, BigDecimal.valueOf(100), "UND", HpPriority.NORMAL, "HP", creator.getId());
            operationService.addOperation(hp.getId(), 10, "OP-10", "TORN", "Torno", 30, Set.of(capTorno.getId()), creator.getId());
            workOrderService.confirmWorkOrder(wo.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "plannedQty": 90,
                        "description": "Attempt patch frozen"
                    }
                    """;

            patchWithAuth("/api/v1/hps/" + hp.getId(), payload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }

        @Test
        @DisplayName("Reprioritize HP records user and reason (200 OK)")
        void reprioritizeHpRecordsUserAndReason() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-PRIO-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-PR", "Desc PR", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-PRIO-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "priority": "HIGH",
                        "reason": "Requerimiento urgente de parada de planta cliente"
                    }
                    """;

            postWithAuth("/api/v1/hps/" + hp.getId() + "/priority", payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.priority").value("HIGH"))
                    .andExpect(jsonPath("$.priorityReason").value("Requerimiento urgente de parada de planta cliente"))
                    .andExpect(jsonPath("$.priorityChangedBy").value(creator.getId().toString()))
                    .andExpect(jsonPath("$.priorityChangedAt").isNotEmpty());
        }

        @Test
        @DisplayName("Reprioritize HP with blank reason returns 400 VALIDATION_ERROR")
        void reprioritizeHpBlankReasonReturns400() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-PRIOB-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-PRB", "Desc PRB", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-PRIOB-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "priority": "HIGH",
                        "reason": "   "
                    }
                    """;

            postWithAuth("/api/v1/hps/" + hp.getId() + "/priority", payload, session)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("reason"));
        }

        @Test
        @DisplayName("Cancel HP transitions status to CANCELLED and cascades to child operations (200 OK)")
        void cancelHpCascadesToOperations() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-HP-CANC-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-C", "Desc C", BigDecimal.valueOf(100), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-CANC-" + suffix, 1, BigDecimal.valueOf(100), "UND", HpPriority.NORMAL, "HP", creator.getId());
            Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TORN", "Torno", 40, Set.of(capTorno.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "reason": "Defecto en materia prima previa"
                    }
                    """;

            postWithAuth("/api/v1/hps/" + hp.getId() + "/cancel", payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.cancellationReason").value("Defecto en materia prima previa"));

            Operation reloadedOp = operationRepository.findById(op.getId()).orElseThrow();
            assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        }
    }

    @Nested
    @DisplayName("Operation Controller Operations and Invariants")
    class OperationOperationsAndInvariants {

        @Test
        @DisplayName("Create Operation with multiple capabilities succeeds (201 Created)")
        void createOperationWithMultipleCapabilitiesSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-01-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-OP", "Desc OP", BigDecimal.valueOf(80), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-01-" + suffix, 1, BigDecimal.valueOf(80), "UND", HpPriority.NORMAL, "HP", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "sequenceNo": 10,
                        "code": "OP-MULTICAP",
                        "operationType": "MAQUINADO",
                        "description": "Operacion combinada Torno y Fresa",
                        "estimatedDurationMinutes": 90,
                        "requiredCapabilityIds": ["%s", "%s"]
                    }
                    """.formatted(capTorno.getId(), capFresa.getId());

            postWithAuth("/api/v1/hps/" + hp.getId() + "/operations", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.sequenceNo").value(10))
                    .andExpect(jsonPath("$.code").value("OP-MULTICAP"))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.estimatedDurationMinutes").value(90))
                    .andExpect(jsonPath("$.requiredCapabilities", hasSize(2)));
        }

        @Test
        @DisplayName("Create Operation with non-existent capability ID returns 404 RESOURCE_NOT_FOUND")
        void createOperationWithInvalidCapabilityReturns404() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-INV-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-INV", "Desc INV", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-INV-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            UUID fakeCapId = UUID.randomUUID();
            String payload = """
                    {
                        "sequenceNo": 10,
                        "code": "OP-FAKE",
                        "operationType": "MAQUINADO",
                        "description": "Desc",
                        "estimatedDurationMinutes": 45,
                        "requiredCapabilityIds": ["%s"]
                    }
                    """.formatted(fakeCapId);

            postWithAuth("/api/v1/hps/" + hp.getId() + "/operations", payload, session)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("List Operations for HP returns ordered list by sequenceNo (200 OK)")
        void listOperationsByHpSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-LST-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-LST", "Desc LST", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-LST-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());
            operationService.addOperation(hp.getId(), 20, "OP-20", "FRESADO", "Fresa", 30, Set.of(capFresa.getId()), creator.getId());
            operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torno", 45, Set.of(capTorno.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            getWithAuth("/api/v1/hps/" + hp.getId() + "/operations", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].sequenceNo").value(10))
                    .andExpect(jsonPath("$[1].sequenceNo").value(20));
        }

        @Test
        @DisplayName("Patch Operation in DRAFT updates description and duration (200 OK)")
        void patchOperationInDraftSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-PTCH-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-P", "Desc P", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-PTCH-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());
            Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Original", 30, Set.of(capTorno.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "description": "Updated Desc",
                        "estimatedDurationMinutes": 60,
                        "requiredCapabilityIds": ["%s"]
                    }
                    """.formatted(capFresa.getId());

            patchWithAuth("/api/v1/operations/" + op.getId(), payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.description").value("Updated Desc"))
                    .andExpect(jsonPath("$.estimatedDurationMinutes").value(60))
                    .andExpect(jsonPath("$.requiredCapabilities[0].id").value(capFresa.getId().toString()));
        }

        @Test
        @DisplayName("Cancel Operation in DRAFT succeeds (200 OK)")
        void cancelOperationInDraftSucceeds() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-CNC-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-C", "Desc C", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-CNC-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());
            Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torno", 30, Set.of(capTorno.getId()), creator.getId());

            SessionHolder session = login(supervisorPlant2Username);
            String payload = """
                    {
                        "reason": "Operacion innecesaria en la ruta"
                    }
                    """;

            postWithAuth("/api/v1/operations/" + op.getId() + "/cancel", payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.cancellationReason").value("Operacion innecesaria en la ruta"));
        }

        @Test
        @DisplayName("Create, Edit, or Cancel Operation in CONFIRMED WorkOrder returns 409 CONFLICT (OrderFrozenException)")
        void mutateOperationInConfirmedOrderReturns409() throws Exception {
            User creator = userRepository.findByUsername(supervisorPlant2Username).orElseThrow();
            WorkOrder wo = workOrderService.createWorkOrder(
                    company.getId(), plant2.getId(), customer.getId(), "WO-OP-FRZ-" + suffix,
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, "PO-F", "Desc F", BigDecimal.valueOf(50), "UND", null, null, creator.getId()
            );
            Hp hp = hpService.createHp(wo.getId(), "HP-OP-FRZ-" + suffix, 1, BigDecimal.valueOf(50), "UND", HpPriority.NORMAL, "HP", creator.getId());
            Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TORNEADO", "Torno", 30, Set.of(capTorno.getId()), creator.getId());
            workOrderService.confirmWorkOrder(wo.getId());

            SessionHolder session = login(supervisorPlant2Username);

            // Attempt create operation on frozen order
            String createPayload = """
                    {
                        "sequenceNo": 20,
                        "code": "OP-NEW",
                        "operationType": "FRES",
                        "description": "Fresa",
                        "estimatedDurationMinutes": 20,
                        "requiredCapabilityIds": []
                    }
                    """;
            postWithAuth("/api/v1/hps/" + hp.getId() + "/operations", createPayload, session)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));

            // Attempt edit operation on frozen order
            String updatePayload = """
                    {
                        "description": "Attempted frozen edit",
                        "estimatedDurationMinutes": 45
                    }
                    """;
            patchWithAuth("/api/v1/operations/" + op.getId(), updatePayload, session)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));

            // Attempt cancel operation on frozen order
            String cancelPayload = """
                    {
                        "reason": "Attempted frozen cancel"
                    }
                    """;
            postWithAuth("/api/v1/operations/" + op.getId() + "/cancel", cancelPayload, session)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
    }
}
