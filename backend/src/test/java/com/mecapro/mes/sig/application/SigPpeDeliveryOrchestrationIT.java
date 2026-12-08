package com.mecapro.mes.sig.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.sig.application.command.CreatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.command.DeliverPpeCommand;
import com.mecapro.mes.sig.application.dto.SigPpeAssignmentDto;
import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeEffectiveStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaRepository;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.StockBalance;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import com.mecapro.mes.warehouse.infrastructure.StockBalanceRepository;
import com.mecapro.mes.warehouse.domain.exception.InsufficientStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 9 — SIG: PPE Delivery & Warehouse Orchestration Integration Test")
class SigPpeDeliveryOrchestrationIT extends PostgresContainerBase {

    @Autowired
    private SigPpeApplicationService ppeService;

    @Autowired
    private StockBalanceRepository stockBalanceRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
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
                companyId, "CMP-" + companyId.toString().substring(0, 8), "ACME Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + plantId.toString().substring(0, 8), "Plant 1", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Warehouse
        jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Main Warehouse', 'GENERAL', true, ?, ?, 0)",
                warehouseId, plantId, "WH-" + warehouseId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Storage Location
        jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Bin A1', true, ?, ?, 0)",
                locationId, warehouseId, "LOC-" + locationId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Item
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Casco de Seguridad', 'RAW_MATERIAL', 'UN', false, 5, true, ?, ?, 0)",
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
                        "VALUES (?, ?, ?, 'Pedro', 'Gomez', '87654321', true, ?, ?)",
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
    @DisplayName("deliverPpe orchestrates Warehouse ISSUE, debits exact stock, creates linked movement and persists assignment")
    void deliverPpe_orchestrationSuccess() {
        // 1. Create PPE Definition
        SigPpeDefinitionDto defDto = ppeService.createPpeDefinition(
                new CreatePpeDefinitionCommand(companyId, itemId, 180, true, true)
        );

        // 2. Deliver PPE (quantity = 2)
        DeliverPpeCommand deliverCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 2, userId, null, "First delivery"
        );

        SigPpeAssignmentDto assignmentDto = ppeService.deliverPpe(deliverCmd);

        // 3. Verify Assignment
        assertThat(assignmentDto).isNotNull();
        assertThat(assignmentDto.status()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
        assertThat(assignmentDto.effectiveStatus()).isEqualTo(SigPpeEffectiveStatus.ACTIVE);
        assertThat(assignmentDto.quantity()).isEqualTo(2);
        assertThat(assignmentDto.itemId()).isEqualTo(itemId);
        assertThat(assignmentDto.warehouseMovementId()).isNotNull();

        // 4. Verify Stock was debited from 10 to 8
        Optional<StockBalance> balanceOpt = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locationId, null);
        assertThat(balanceOpt).isPresent();
        assertThat(balanceOpt.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(8.000));

        // 5. Verify InventoryMovement linkage
        Optional<InventoryMovement> movementOpt = inventoryMovementRepository.findById(assignmentDto.warehouseMovementId());
        assertThat(movementOpt).isPresent();
        InventoryMovement movement = movementOpt.get();
        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.ISSUE);
        assertThat(movement.getReferenceType()).isEqualTo("SIG_PPE_ASSIGNMENT");
        assertThat(movement.getReferenceId()).isEqualTo(assignmentDto.id());

        // 6. Verify Persisted SigPpeAssignment
        Optional<SigPpeAssignmentJpaEntity> persistedAssignOpt = ppeAssignmentRepository.findById(assignmentDto.id());
        assertThat(persistedAssignOpt).isPresent();
        SigPpeAssignmentJpaEntity persistedAssign = persistedAssignOpt.get();
        assertThat(persistedAssign.getStatus()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
        assertThat(persistedAssign.getWarehouseMovementId()).isEqualTo(movement.getId());
    }

    @Test
    @DisplayName("replacePpe marks old assignment REPLACED, executes new Warehouse ISSUE, and creates new ACTIVE assignment")
    void replacePpe_success() {
        SigPpeDefinitionDto defDto = ppeService.createPpeDefinition(
                new CreatePpeDefinitionCommand(companyId, itemId, 180, true, true)
        );

        DeliverPpeCommand initialCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 2, userId, null, "Initial delivery"
        );
        SigPpeAssignmentDto initialDto = ppeService.deliverPpe(initialCmd);

        DeliverPpeCommand replacementCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 2, userId, null, "Replacement delivery"
        );
        SigPpeAssignmentDto replacementDto = ppeService.replacePpe(initialDto.id(), replacementCmd);

        assertThat(replacementDto).isNotNull();
        assertThat(replacementDto.id()).isNotEqualTo(initialDto.id());
        assertThat(replacementDto.status()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);

        SigPpeAssignmentJpaEntity oldPersisted = ppeAssignmentRepository.findById(initialDto.id()).orElseThrow();
        assertThat(oldPersisted.getStatus()).isEqualTo(SigPpeAssignmentStatus.REPLACED);

        // Stock debited from 10 -> 8 -> 6
        Optional<StockBalance> balanceOpt = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locationId, null);
        assertThat(balanceOpt).isPresent();
        assertThat(balanceOpt.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(6.000));
    }

    @Test
    @DisplayName("replacePpe rolls back atomically if new delivery fails: old assignment remains ACTIVE and stock untouched")
    void replacePpe_atomicRollbackOnDeliveryFailure() {
        SigPpeDefinitionDto defDto = ppeService.createPpeDefinition(
                new CreatePpeDefinitionCommand(companyId, itemId, 180, true, true)
        );

        DeliverPpeCommand initialCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 2, userId, null, "Initial delivery"
        );
        SigPpeAssignmentDto initialDto = ppeService.deliverPpe(initialCmd);

        // Stock is now 8.000. Try to replace with quantity = 20 (exceeds stock)
        DeliverPpeCommand excessiveCmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defDto.id(), locationId, null, 20, userId, null, "Excessive replacement"
        );

        assertThatThrownBy(() -> ppeService.replacePpe(initialDto.id(), excessiveCmd))
                .isInstanceOf(InsufficientStockException.class);

        // Verify old assignment is STILL ACTIVE!
        SigPpeAssignmentJpaEntity oldPersisted = ppeAssignmentRepository.findById(initialDto.id()).orElseThrow();
        assertThat(oldPersisted.getStatus()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);

        // Verify Stock is STILL 8.000
        Optional<StockBalance> balanceOpt = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locationId, null);
        assertThat(balanceOpt).isPresent();
        assertThat(balanceOpt.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(8.000));

        // Verify only 1 movement exists for this company
        Integer movementCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.inventory_movements WHERE reference_type = 'SIG_PPE_ASSIGNMENT' AND company_id = ?",
                Integer.class,
                companyId
        );
        assertThat(movementCount).isEqualTo(1);
    }
}
