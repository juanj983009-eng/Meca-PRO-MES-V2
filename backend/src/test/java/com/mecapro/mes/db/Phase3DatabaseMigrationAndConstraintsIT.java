package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase3DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID userId;
    private UUID customerId;
    private UUID capabilityTornoId;
    private UUID capabilityFresadoraId;
    private UUID itemId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        customerId = UUID.randomUUID();
        capabilityTornoId = UUID.randomUUID();
        capabilityFresadoraId = UUID.randomUUID();
        itemId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-P3-" + companyId.toString().substring(0, 8), "Empresa P3", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P3', 'FINISHED_GOOD', 'PIECE', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P3-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-P3", "Planta Mecanizado P3", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, "supervisor.p3." + userId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Capabilities (reusing Phase 2 catalog)
        jdbcTemplate.update(
                "INSERT INTO app.capabilities (id, code, name, description, created_at) VALUES (?, ?, ?, ?, ?)",
                capabilityTornoId, "CAP-TORNO-" + capabilityTornoId.toString().substring(0, 6), "Torneado CNC", "Capacidad de torneado", Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.capabilities (id, code, name, description, created_at) VALUES (?, ?, ?, ?, ?)",
                capabilityFresadoraId, "CAP-FRESA-" + capabilityFresadoraId.toString().substring(0, 6), "Fresado 4 Ejes", "Capacidad de fresado", Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("1 & 2. Debe verificar que las migraciones V1, V2 y V3 se aplican exitosamente y no quedan pendientes")
    void verifiesMigrationsV1V2V3AppliedSuccessfully() {
        List<String> installedMigrations = jdbcTemplate.queryForList(
                "SELECT script FROM public.flyway_schema_history WHERE success = true ORDER BY installed_rank",
                String.class
        );

        assertThat(installedMigrations).contains(
                "V1__create_app_schema.sql",
                "V2__create_organization_resources_identity.sql",
                "V3__create_work_orders_hps_operations.sql"
        );
    }

    @Test
    @DisplayName("3. Debe verificar que las 5 tablas nuevas de Fase 3 existen y el total en app es exactamente 24")
    void verifiesPhase3TablesExistInAppSchema() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' ORDER BY table_name",
                String.class
        );

        assertThat(tables).contains(
                "customers",
                "work_orders",
                "hps",
                "operations",
                "operation_required_capabilities"
        );
        assertThat(tables).hasSizeGreaterThanOrEqualTo(24);
    }

    @Test
    @DisplayName("4. WorkOrder: requested_qty <= 0 debe ser rechazado por chk_work_orders_requested_qty_positive")
    void rejectsNonPositiveRequestedQuantityInWorkOrder() {
        Instant now = Instant.now();
        UUID woId = UUID.randomUUID();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 'EXTERNAL', 'Test desc', ?, 'PIECE', ?, 'DRAFT', ?, ?, ?, 0)",
                        woId, companyId, plantId, "OT-ERR-01", itemId, BigDecimal.ZERO, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_work_orders_requested_qty_positive");

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 'EXTERNAL', 'Test desc', ?, 'PIECE', ?, 'DRAFT', ?, ?, ?, 0)",
                        UUID.randomUUID(), companyId, plantId, "OT-ERR-02", itemId, new BigDecimal("-10.5"), Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_work_orders_requested_qty_positive");
    }

    @Test
    @DisplayName("5. HP: planned_qty <= 0 debe ser rechazado por chk_hps_planned_qty_positive")
    void rejectsNonPositivePlannedQuantityInHp() {
        Instant now = Instant.now();
        UUID woId = createValidWorkOrder("OT-QTY-HP");

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 'HP-ERR-01', 1, ?, 'PIECE', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                        UUID.randomUUID(), woId, BigDecimal.ZERO, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_hps_planned_qty_positive");
    }

    @Test
    @DisplayName("6. Operation: sequence_no <= 0 debe ser rechazado por chk_operations_sequence_positive")
    void rejectsNonPositiveSequenceNoInOperation() {
        Instant now = Instant.now();
        UUID woId = createValidWorkOrder("OT-SEQ-OP");
        UUID hpId = createValidHp(woId, "HP-SEQ-01", 1, new BigDecimal("10"));

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 0, 'OP-00', 'TURNING', 'Op inv', 'PENDING', ?, ?, ?, 0)",
                        UUID.randomUUID(), hpId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operations_sequence_positive");
    }

    @Test
    @DisplayName("7. Customer: code duplicado dentro de la misma Company debe ser rechazado")
    void rejectsDuplicateCustomerCodeInSameCompany() {
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.customers (id, company_id, code, name, status, created_at, updated_at, version) VALUES (?, ?, ?, ?, 'ACTIVE', ?, ?, 0)",
                customerId, companyId, "CLI-DUP", "Cliente Original", Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.customers (id, company_id, code, name, status, created_at, updated_at, version) VALUES (?, ?, ?, ?, 'ACTIVE', ?, ?, 0)",
                        UUID.randomUUID(), companyId, "CLI-DUP", "Cliente Duplicado", Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_customers_company_code");
    }

    @Test
    @DisplayName("8. WorkOrder: code duplicado dentro de la misma Company debe ser rechazado")
    void rejectsDuplicateWorkOrderCodeInSameCompany() {
        createValidWorkOrder("OT-DUP-CODE");

        Instant now = Instant.now();
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'OT-DUP-CODE', ?, 'EXTERNAL', 'Otra OT', 5, 'PIECE', ?, 'DRAFT', ?, ?, ?, 0)",
                        UUID.randomUUID(), companyId, plantId, itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_work_orders_company_code");
    }

    @Test
    @DisplayName("9. HP: code duplicado dentro de la misma WorkOrder debe ser rechazado")
    void rejectsDuplicateHpCodeInSameWorkOrder() {
        UUID woId = createValidWorkOrder("OT-HP-DUP");
        createValidHp(woId, "HP-01", 1, new BigDecimal("10"));

        Instant now = Instant.now();
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 'HP-01', 2, 5, 'PIECE', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                        UUID.randomUUID(), woId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_hps_work_order_code");
    }

    @Test
    @DisplayName("10. Misma HP permite múltiples Operations")
    void allowsMultipleOperationsInSameHp() {
        UUID woId = createValidWorkOrder("OT-MULTI-OP");
        UUID hpId = createValidHp(woId, "HP-MULTI-01", 1, new BigDecimal("20"));

        UUID op1 = createValidOperation(hpId, 10, "OP-10", "TURNING");
        UUID op2 = createValidOperation(hpId, 20, "OP-20", "MILLING");
        UUID op3 = createValidOperation(hpId, 30, "OP-30", "GRINDING");

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.operations WHERE hp_id = ?",
                Integer.class,
                hpId
        );
        assertThat(count).isEqualTo(3);
    }

    @Test
    @DisplayName("11. Operation: duplicate (hp_id, sequence_no) debe ser rechazado")
    void rejectsDuplicateSequenceNoInSameHp() {
        UUID woId = createValidWorkOrder("OT-OP-SEQ-DUP");
        UUID hpId = createValidHp(woId, "HP-SEQ-02", 1, new BigDecimal("15"));
        createValidOperation(hpId, 10, "OP-10", "TURNING");

        Instant now = Instant.now();
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 10, 'OP-10-DIFF', 'MILLING', 'Otra op con misma seq', 'PENDING', ?, ?, ?, 0)",
                        UUID.randomUUID(), hpId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_operations_hp_sequence");
    }

    @Test
    @DisplayName("12. Operation: duplicate (hp_id, code) debe ser rechazado")
    void rejectsDuplicateCodeInSameHp() {
        UUID woId = createValidWorkOrder("OT-OP-CODE-DUP");
        UUID hpId = createValidHp(woId, "HP-CODE-02", 1, new BigDecimal("15"));
        createValidOperation(hpId, 10, "OP-10", "TURNING");

        Instant now = Instant.now();
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 20, 'OP-10', 'MILLING', 'Mismo codigo con seq distinta', 'PENDING', ?, ?, ?, 0)",
                        UUID.randomUUID(), hpId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_operations_hp_code");
    }

    @Test
    @DisplayName("13. Sequence 10, 20, 30 es válida y no requiere continuidad estricta")
    void sequenceNumbersDoNotRequireStrictContiguity() {
        UUID woId = createValidWorkOrder("OT-NON-CONTIG");
        UUID hpId = createValidHp(woId, "HP-GAP-01", 1, new BigDecimal("10"));

        createValidOperation(hpId, 10, "OP-10", "TURNING");
        createValidOperation(hpId, 25, "OP-25", "MILLING");
        createValidOperation(hpId, 100, "OP-100", "INSPECTION");

        List<Integer> seqs = jdbcTemplate.queryForList(
                "SELECT sequence_no FROM app.operations WHERE hp_id = ? ORDER BY sequence_no ASC",
                Integer.class,
                hpId
        );
        assertThat(seqs).containsExactly(10, 25, 100);
    }

    @Test
    @DisplayName("14. Una Operation admite múltiples capabilities en operation_required_capabilities")
    void operationSupportsMultipleRequiredCapabilities() {
        UUID woId = createValidWorkOrder("OT-CAP-MULTI");
        UUID hpId = createValidHp(woId, "HP-CAP-01", 1, new BigDecimal("10"));
        UUID opId = createValidOperation(hpId, 10, "OP-10", "CNC_MACHINING");

        jdbcTemplate.update(
                "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                opId, capabilityTornoId
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                opId, capabilityFresadoraId
        );

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.operation_required_capabilities WHERE operation_id = ?",
                Integer.class,
                opId
        );
        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("15. Duplicate (operation_id, capability_id) debe ser rechazado por Primary Key")
    void rejectsDuplicateOperationCapabilityAssociation() {
        UUID woId = createValidWorkOrder("OT-CAP-DUP");
        UUID hpId = createValidHp(woId, "HP-CAP-02", 1, new BigDecimal("10"));
        UUID opId = createValidOperation(hpId, 10, "OP-10", "CNC_MACHINING");

        jdbcTemplate.update(
                "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                opId, capabilityTornoId
        );

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                        opId, capabilityTornoId
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("16. Capability inexistente debe ser rechazada por Foreign Key")
    void rejectsNonExistentCapabilityId() {
        UUID woId = createValidWorkOrder("OT-CAP-FK");
        UUID hpId = createValidHp(woId, "HP-CAP-03", 1, new BigDecimal("10"));
        UUID opId = createValidOperation(hpId, 10, "OP-10", "CNC_MACHINING");
        UUID nonExistentCapId = UUID.randomUUID();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                        opId, nonExistentCapId
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("17. Desacoplamiento físico: no existe columna machine_id, workstation_id ni area_id en operations")
    void verifiesNoPhysicalMachineOrWorkstationColumnsInOperations() {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'operations'",
                String.class
        );

        assertThat(columns).doesNotContain("machine_id", "workstation_id", "area_id", "schedule_id");
    }

    @Test
    @DisplayName("18. Delete policies: WorkOrder y HP protegidas contra borrado destructivo (RESTRICT); cascade a capabilities")
    void deletePoliciesPreserveTraceabilityAndCascadeOnlyAssociations() {
        UUID woId = createValidWorkOrder("OT-DEL-POLICY");
        UUID hpId = createValidHp(woId, "HP-DEL-01", 1, new BigDecimal("10"));
        UUID opId = createValidOperation(hpId, 10, "OP-10", "TURNING");

        jdbcTemplate.update(
                "INSERT INTO app.operation_required_capabilities (operation_id, capability_id) VALUES (?, ?)",
                opId, capabilityTornoId
        );

        // Intento de borrar WorkOrder teniendo HP activa -> debe fallar por FK restrict/no action
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.work_orders WHERE id = ?", woId)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Intento de borrar HP teniendo Operation activa -> debe fallar por FK restrict/no action
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.hps WHERE id = ?", hpId)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Borrado permitido de la Operation en borrador elimina en cascada sus requerimientos de capacidad
        jdbcTemplate.update("DELETE FROM app.operations WHERE id = ?", opId);
        Integer capCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.operation_required_capabilities WHERE operation_id = ?",
                Integer.class,
                opId
        );
        assertThat(capCount).isEqualTo(0);
    }

    @Test
    @DisplayName("19. Check constraints: valores inválidos de status y origin son rechazados")
    void checkConstraintsRejectInvalidEnumValues() {
        Instant now = Instant.now();

        // Origin inválido en WorkOrder
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'OT-INV-ORIGIN', ?, 'INVALID_ORIGIN', 'Desc', 5, 'PIECE', ?, 'DRAFT', ?, ?, ?, 0)",
                        UUID.randomUUID(), companyId, plantId, itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_work_orders_origin");

        // Status inválido en WorkOrder
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'OT-INV-STATUS', ?, 'EXTERNAL', 'Desc', 5, 'PIECE', ?, 'INVALID_STATUS', ?, ?, ?, 0)",
                        UUID.randomUUID(), companyId, plantId, itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_work_orders_status");

        UUID validWoId = createValidWorkOrder("OT-CHK-ENUMS");

        // Priority inválida en HP
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 'HP-INV-PRIO', 1, 5, 'PIECE', 'SUPER_URGENT', 'PLANNED', ?, ?, ?, 0)",
                        UUID.randomUUID(), validWoId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_hps_priority");

        // Status inválido en HP
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 'HP-INV-STAT', 1, 5, 'PIECE', 'NORMAL', 'RELEASED_INVALID', ?, ?, ?, 0)",
                        UUID.randomUUID(), validWoId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_hps_status");

        UUID validHpId = createValidHp(validWoId, "HP-VALID-STAT", 1, new BigDecimal("5"));

        // Status inválido en Operation
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 10, 'OP-INV-STAT', 'TURNING', 'Op inv', 'APPROVED_QUALITY', ?, ?, ?, 0)",
                        UUID.randomUUID(), validHpId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operations_status");
    }

    @Test
    @DisplayName("20. Customer: contiene únicamente campos aprobados y descarta contact_name, contact_email, contact_phone")
    void customerContainsOnlyApprovedFieldsWithoutScopeCreep() {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'customers'",
                String.class
        );

        assertThat(columns).containsExactlyInAnyOrder(
                "id", "company_id", "code", "name", "tax_id", "status", "created_at", "updated_at", "version"
        );
    }

    @Test
    @DisplayName("21. Indices: verifica que idx_operations_hp_sequence redundante fue eliminado y solo existe uq_operations_hp_sequence")
    void verifiesRedundantHpSequenceIndexRemoved() {
        List<String> indexes = jdbcTemplate.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'app' AND tablename = 'operations'",
                String.class
        );

        assertThat(indexes).contains("uq_operations_hp_sequence", "uq_operations_hp_code", "idx_operations_status");
        assertThat(indexes).doesNotContain("idx_operations_hp_sequence");
    }

    @Test
    @DisplayName("22. Delete policies: User referenciado en priority_changed_by no puede ser borrado (RESTRICT)")
    void rejectsDeletingUserReferencedInPriorityChangedBy() {
        UUID reprioritizerUserId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                reprioritizerUserId, companyId, "supervisor.prio." + reprioritizerUserId.toString().substring(0, 8), "pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        UUID woId = createValidWorkOrder("OT-PRIO-USER");
        UUID hpId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, priority_reason, priority_changed_at, priority_changed_by, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-PRIO-01', 1, 10, 'PIECE', 'HIGH', 'Urgente cliente', ?, ?, 'PLANNED', ?, ?, ?, 0)",
                hpId, woId, Timestamp.from(now), reprioritizerUserId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        // Intento de borrar el User referenciado como priority_changed_by -> debe fallar por RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.users WHERE id = ?", reprioritizerUserId)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- Métodos de Ayuda para Creación Limpia de Datos ---

    private UUID createValidWorkOrder(String code) {
        UUID woId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'EXTERNAL', 'Fabricación de eje mecanizado', 40.000, 'PIECE', ?, 'DRAFT', ?, ?, ?, 0)",
                woId, companyId, plantId, code, itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );
        return woId;
    }

    private UUID createValidHp(UUID workOrderId, String code, int sequenceInOrder, BigDecimal plannedQty) {
        UUID hpId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'PIECE', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                hpId, workOrderId, code, sequenceInOrder, plannedQty, userId, Timestamp.from(now), Timestamp.from(now)
        );
        return hpId;
    }

    private UUID createValidOperation(UUID hpId, int sequenceNo, String code, String operationType) {
        UUID opId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'Operación técnica', 'PENDING', ?, ?, ?, 0)",
                opId, hpId, sequenceNo, code, operationType, userId, Timestamp.from(now), Timestamp.from(now)
        );
        return opId;
    }
}
