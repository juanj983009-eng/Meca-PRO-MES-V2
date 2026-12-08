package com.mecapro.mes.sig.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.sig.application.command.CreatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.command.DeliverPpeCommand;
import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaRepository;
import com.mecapro.mes.warehouse.domain.StockBalance;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import com.mecapro.mes.warehouse.infrastructure.StockBalanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DisplayName("Fase 9 — SIG: PPE Delivery Atomic Transaction Rollback Integration Test")
class SigPpeDeliveryRollbackIT extends PostgresContainerBase {

    @Autowired
    private SigPpeApplicationService ppeService;

    @Autowired
    private StockBalanceRepository stockBalanceRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @MockitoSpyBean
    private SigPpeAssignmentJpaRepository ppeAssignmentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID warehouseId;
    private UUID locationId;
    private UUID itemId;
    private UUID workerId;
    private UUID userId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        warehouseId = UUID.randomUUID();
        locationId = UUID.randomUUID();
        itemId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)",
                companyId, "CMP-" + companyId.toString().substring(0, 8), "Rollback Test Co", Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + plantId.toString().substring(0, 8), "Rollback Plant", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Warehouse
        jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Rollback Warehouse', 'GENERAL', true, ?, ?, 0)",
                warehouseId, plantId, "WH-" + warehouseId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Storage Location
        jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Bin R1', true, ?, ?, 0)",
                locationId, warehouseId, "LOC-" + locationId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Item
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Botas Dielectricas', 'RAW_MATERIAL', 'PAR', false, 5, true, ?, ?, 0)",
                itemId, companyId, "PPE-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 6. Initial Stock Balance = 10.000
        jdbcTemplate.update(
                "INSERT INTO app.stock_balances (id, item_id, storage_location_id, lot_id, quantity, version) " +
                        "VALUES (?, ?, ?, NULL, 10.000, 0)",
                UUID.randomUUID(), itemId, locationId
        );

        // 7. Worker
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Mario', 'Bross', '11223344', true, ?, ?)",
                workerId, companyId, "WRK-" + workerId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 8. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'pwd_dummy', 'ACTIVE', ?, ?)",
                userId, companyId, "usr." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Failure during SIG assignment persistence causes atomic rollback of stock deduction and movement")
    void deliverPpe_atomicRollbackOnAssignmentFailure() {
        // 1. Create PPE Definition
        SigPpeDefinitionDto defDto = ppeService.createPpeDefinition(
                new CreatePpeDefinitionCommand(companyId, itemId, 180, true, true)
        );

        // 2. Configure Spy to simulate a constraint/persistence failure when saving assignment
        doThrow(new DataIntegrityViolationException("Simulated constraint failure on assignment persist"))
                .when(ppeAssignmentRepository).save(any(SigPpeAssignmentJpaEntity.class));

        // Count movements before
        Integer initialMovementCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.inventory_movements WHERE reference_type = 'SIG_PPE_ASSIGNMENT' AND company_id = ?",
                Integer.class,
                companyId
        );

        DeliverPpeCommand deliverCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 3, userId, null, "Will rollback"
        );

        // 3. Execution must throw the exception
        assertThatThrownBy(() -> ppeService.deliverPpe(deliverCmd))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Simulated constraint failure");

        // 4. Verify Stock is STILL 10.000 (NOT debited!)
        Optional<StockBalance> balanceOpt = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locationId, null);
        assertThat(balanceOpt).isPresent();
        assertThat(balanceOpt.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(10.000));

        // 5. Verify NO InventoryMovement was committed
        Integer currentMovementCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.inventory_movements WHERE reference_type = 'SIG_PPE_ASSIGNMENT' AND company_id = ?",
                Integer.class,
                companyId
        );
        assertThat(currentMovementCount).isEqualTo(initialMovementCount);

        // 6. Verify NO SigPpeAssignment was committed
        Integer assignmentCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.sig_ppe_assignments WHERE worker_id = ?", Integer.class, workerId
        );
        assertThat(assignmentCount).isEqualTo(0);
    }
}
