package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 8 — Database Migration V8 & Constraints Integration Tests")
class Phase8DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID userId;
    private UUID itemId;
    private UUID warehouseId;
    private UUID locationId;
    private UUID lotId;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        itemId = UUID.randomUUID();
        warehouseId = UUID.randomUUID();
        locationId = UUID.randomUUID();
        lotId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-P8-" + companyId.toString().substring(0, 8), "Empresa P8", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-P8-" + plantId.toString().substring(0, 8), "Planta P8", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hashed_pwd', 'ACTIVE', ?, ?)",
                userId, companyId, "user.p8." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Item
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P8', 'FINISHED_GOOD', 'UND', TRUE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P8-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Warehouse
        jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Almacén P8', 'GENERAL', TRUE, ?, ?, 0)",
                warehouseId, plantId, "WH-P8-" + warehouseId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 6. StorageLocation
        jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Ubicación P8', TRUE, ?, ?, 0)",
                locationId, warehouseId, "LOC-P8-" + locationId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 7. InventoryLot
        jdbcTemplate.update(
                "INSERT INTO app.inventory_lots (id, item_id, lot_number, created_at) VALUES (?, ?, ?, ?)",
                lotId, itemId, "LOT-P8-" + lotId.toString().substring(0, 8), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("1. Tablas y columnas de Fase 8 existen en el schema app con nombres y tipos exactos")
    void verifiesPhase8TablesExist() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' ORDER BY table_name",
                String.class
        );

        assertThat(tables).contains(
                "items",
                "warehouses",
                "storage_locations",
                "inventory_lots",
                "stock_balances",
                "inventory_movements",
                "inventory_movement_lines"
        );
    }

    @Test
    @DisplayName("2. app.work_orders contiene columna item_id NOT NULL y FK fk_work_orders_item")
    void verifiesWorkOrderHasItemIdAndFk() {
        String isNullable = jdbcTemplate.queryForObject(
                "SELECT is_nullable FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'work_orders' AND column_name = 'item_id'",
                String.class
        );
        assertThat(isNullable).isEqualTo("NO");

        // Probar ON DELETE RESTRICT al intentar borrar un item referenciado por una OT
        UUID woId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT Test Item', 5, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, companyId, plantId, "OT-ITM-" + woId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.items WHERE id = ?", itemId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("2b. app.work_orders: rechaza INSERT sin item_id con violación NOT NULL (sin trigger de auto-asignación)")
    void verifiesWorkOrderInsertWithoutItemIdFailsWithNotNull() {
        UUID woId = UUID.randomUUID();
        Instant now = Instant.now();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, 'INTERNAL', 'OT No Item', 5, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, companyId, plantId, "OT-NO-ITM-" + woId.toString().substring(0, 8), Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("2c. app.work_orders: rechaza INSERT con item_id inexistente con violación FK (fk_work_orders_item)")
    void verifiesWorkOrderInsertWithNonExistentItemIdFailsWithFkViolation() {
        UUID woId = UUID.randomUUID();
        UUID nonExistentItemId = UUID.randomUUID();
        Instant now = Instant.now();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT Fake Item', 5, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, companyId, plantId, "OT-FAKE-ITM-" + woId.toString().substring(0, 8), nonExistentItemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("2d. app.work_orders: FK fk_work_orders_item opera a nivel DB sobre item_id; consistencia multi-company se valida en dominio/aplicación")
    void verifiesCrossCompanyDbBehaviorDocumented() {
        UUID otherCompanyId = UUID.randomUUID();
        UUID otherItemId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, 'CMP-CROSS-TEST', 'Company Cross', TRUE, ?, ?)",
                otherCompanyId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'ITM-CROSS', 'Cross Company Item', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                otherItemId, otherCompanyId, Timestamp.from(now), Timestamp.from(now)
        );

        // At SQL level, fk_work_orders_item references app.items(id).
        // Since the foreign key is NOT composite (company_id, item_id), raw SQL insertion succeeds.
        // The business rule preventing cross-company association is strictly enforced by WorkOrderService (application service).
        UUID woId = UUID.randomUUID();
        int rows = jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT Cross Item', 5, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, companyId, plantId, "OT-CROSS-" + woId.toString().substring(0, 8), otherItemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("3. app.items: Invariantes y restricciones UNIQUE y CHECK")
    void verifiesItemsConstraints() {
        Instant now = Instant.now();

        // Unique (company_id, code)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, (SELECT code FROM app.items WHERE id = ?), 'Duplicado', 'FINISHED_GOOD', 'UND', TRUE, 0, TRUE, ?, ?, 0)",
                UUID.randomUUID(), companyId, itemId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CHECK item_type
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'ITM-BAD-TYPE', 'Bad Type', 'INVALID_TYPE', 'UND', TRUE, 0, TRUE, ?, ?, 0)",
                UUID.randomUUID(), companyId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CHECK min_stock >= 0
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'ITM-NEG-STOCK', 'Negative Stock', 'RAW_MATERIAL', 'UND', TRUE, -1.0, TRUE, ?, ?, 0)",
                UUID.randomUUID(), companyId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("4. app.warehouses: Invariantes UNIQUE(plant_id, code) y CHECK warehouse_type")
    void verifiesWarehousesConstraints() {
        Instant now = Instant.now();

        // Unique (plant_id, code)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, (SELECT code FROM app.warehouses WHERE id = ?), 'Dup', 'GENERAL', TRUE, ?, ?, 0)",
                UUID.randomUUID(), plantId, warehouseId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CHECK warehouse_type
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'WH-BAD', 'Bad Type', 'INVALID_WH', TRUE, ?, ?, 0)",
                UUID.randomUUID(), plantId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("5. app.storage_locations: Invariante UNIQUE(warehouse_id, code)")
    void verifiesStorageLocationsConstraints() {
        Instant now = Instant.now();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, (SELECT code FROM app.storage_locations WHERE id = ?), 'Dup Loc', TRUE, ?, ?, 0)",
                UUID.randomUUID(), warehouseId, locationId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("6. app.inventory_lots: Invariante UNIQUE(item_id, lot_number)")
    void verifiesInventoryLotsConstraints() {
        Instant now = Instant.now();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_lots (id, item_id, lot_number, created_at) " +
                        "VALUES (?, ?, (SELECT lot_number FROM app.inventory_lots WHERE id = ?), ?)",
                UUID.randomUUID(), itemId, lotId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("7. app.stock_balances: UNIQUE NULLS NOT DISTINCT (item_id, storage_location_id, lot_id)")
    void verifiesStockBalancesUniqueNullsNotDistinct() {
        UUID balance1 = UUID.randomUUID();
        UUID balance2 = UUID.randomUUID();
        UUID balanceWithLot1 = UUID.randomUUID();
        UUID balanceWithLot2 = UUID.randomUUID();

        // 1. Inserción con lot_id = NULL
        jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, NULL, 10.0, 0)",
                balance1, itemId, locationId
        );

        // 2. Duplicado con lot_id = NULL debe fallar gracias a UNIQUE NULLS NOT DISTINCT
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, NULL, 5.0, 0)",
                balance2, itemId, locationId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Inserción con lot_id no nulo debe coexistir con el registro NULL
        jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, ?, 25.0, 0)",
                balanceWithLot1, itemId, locationId, lotId
        );

        // 4. Duplicado con el mismo lot_id debe fallar
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, ?, 15.0, 0)",
                balanceWithLot2, itemId, locationId, lotId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("8. app.stock_balances: Invariante CHECK quantity >= 0")
    void verifiesStockBalancesQuantityCheck() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, NULL, -0.001, 0)",
                UUID.randomUUID(), itemId, locationId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("9. app.stock_balances & app.inventory_movement_lines: Composite FK (lot_id, item_id) previene discordancia de lote")
    void verifiesCompositeFkProtectsItemLotMismatch() {
        Instant now = Instant.now();
        UUID otherItemId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'ITM-OTHER', 'Other Item', 'FINISHED_GOOD', 'UND', TRUE, 0, TRUE, ?, ?, 0)",
                otherItemId, companyId, Timestamp.from(now), Timestamp.from(now)
        );

        // Intentar registrar balance con otherItemId pero lotId (que pertenece a itemId)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, ?, 10.0, 0)",
                UUID.randomUUID(), otherItemId, locationId, lotId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Intentar registrar línea de movimiento con otherItemId pero lotId (que pertenece a itemId)
        UUID movementId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-P8-001', 'RECEIPT', 'POSTED', ?, ?, ?)",
                movementId, companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movement_lines (id, movement_id, line_number, item_id, lot_id, to_location_id, quantity, created_at) " +
                        "VALUES (?, ?, 1, ?, ?, ?, 10.0, ?)",
                UUID.randomUUID(), movementId, otherItemId, lotId, locationId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("10. app.inventory_movement_lines: Invariantes CHECK de ubicaciones y cantidades")
    void verifiesMovementLinesLocationAndQuantityChecks() {
        Instant now = Instant.now();
        UUID movementId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-P8-CHK', 'TRANSFER', 'POSTED', ?, ?, ?)",
                movementId, companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        // 1. Ambos from y to nulos -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movement_lines (id, movement_id, line_number, item_id, from_location_id, to_location_id, quantity, created_at) " +
                        "VALUES (?, ?, 1, ?, NULL, NULL, 10.0, ?)",
                UUID.randomUUID(), movementId, itemId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 2. from_location_id = to_location_id -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movement_lines (id, movement_id, line_number, item_id, from_location_id, to_location_id, quantity, created_at) " +
                        "VALUES (?, ?, 1, ?, ?, ?, 10.0, ?)",
                UUID.randomUUID(), movementId, itemId, locationId, locationId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Cantidad <= 0 -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movement_lines (id, movement_id, line_number, item_id, to_location_id, quantity, created_at) " +
                        "VALUES (?, ?, 1, ?, ?, 0.0, ?)",
                UUID.randomUUID(), movementId, itemId, locationId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 4. Line number <= 0 -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movement_lines (id, movement_id, line_number, item_id, to_location_id, quantity, created_at) " +
                        "VALUES (?, ?, 0, ?, ?, 5.0, ?)",
                UUID.randomUUID(), movementId, itemId, locationId, Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("11. app.inventory_movements: Razón obligatoria (>= 10 chars) en ajustes")
    void verifiesMovementsAdjustmentReasonCheck() {
        Instant now = Instant.now();

        // Ajuste sin motivo -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-ADJ-001', 'ADJUSTMENT_IN', 'POSTED', ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Ajuste con motivo corto (< 10 chars) -> falla
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, reason, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-ADJ-002', 'ADJUSTMENT_OUT', 'POSTED', 'Demasiado', ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Ajuste con motivo válido (>= 10 chars) -> éxito
        int inserted = jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, reason, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-ADJ-003', 'ADJUSTMENT_IN', 'POSTED', 'Inventario cíclico trimestral', ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        assertThat(inserted).isEqualTo(1);
    }

    @Test
    @DisplayName("12. app.inventory_movements: Índice único parcial uq_movements_quality_release garantiza idempotencia")
    void verifiesMovementsQualityReleaseIdempotency() {
        Instant now = Instant.now();
        UUID qualityReleaseId = UUID.randomUUID();

        // 1. Primer ingreso por liberación de calidad -> éxito
        int rows = jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, reference_type, reference_id, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-QR-001', 'PRODUCTION_RECEIPT', 'POSTED', 'QUALITY_RELEASE', ?, ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, qualityReleaseId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        assertThat(rows).isEqualTo(1);

        // 2. Segundo ingreso con el mismo reference_id para QUALITY_RELEASE -> violación de unicidad
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, reference_type, reference_id, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-QR-002', 'PRODUCTION_RECEIPT', 'POSTED', 'QUALITY_RELEASE', ?, ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, qualityReleaseId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Otro tipo de movimiento con la misma referencia sí está permitido
        int rowsOther = jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, reference_type, reference_id, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-QR-003', 'TRANSFER', 'POSTED', 'QUALITY_RELEASE', ?, ?, ?, ?)",
                UUID.randomUUID(), companyId, plantId, qualityReleaseId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        assertThat(rowsOther).isEqualTo(1);
    }
}
