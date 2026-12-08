package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.warehouse.application.command.AdjustmentCommand;
import com.mecapro.mes.warehouse.application.command.IssueCommand;
import com.mecapro.mes.warehouse.application.command.ProductionConsumptionCommand;
import com.mecapro.mes.warehouse.application.command.ProductionReceiptCommand;
import com.mecapro.mes.warehouse.application.command.ReceiptCommand;
import com.mecapro.mes.warehouse.application.command.TransferCommand;
import com.mecapro.mes.warehouse.domain.InventoryLot;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.StockBalance;
import com.mecapro.mes.warehouse.domain.exception.DuplicateProductionReceiptException;
import com.mecapro.mes.warehouse.domain.exception.InsufficientStockException;
import com.mecapro.mes.warehouse.infrastructure.InventoryLotRepository;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import com.mecapro.mes.warehouse.infrastructure.StockBalanceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 8 — Warehouse Concurrency Control & Stock Integrity Integration Tests")
class WarehouseConcurrencyIT extends PostgresContainerBase {

    @Autowired
    private WarehouseService warehouseService;

    @Autowired
    private StockBalanceRepository stockBalanceRepository;

    @Autowired
    private InventoryLotRepository inventoryLotRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private record OrgContext(UUID companyId, UUID plantId, UUID warehouseId, UUID locationId, UUID userId) {}

    private OrgContext createOrgContext(String prefix) {
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID warehouseId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-" + prefix + "-" + companyId.toString().substring(0, 6), "Empresa " + prefix, true, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + prefix + "-" + plantId.toString().substring(0, 6), "Planta " + prefix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'pwd', 'ACTIVE', ?, ?)",
                userId, companyId, "user." + prefix + "." + userId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.warehouses (id, plant_id, code, name, warehouse_type, active, created_at, updated_at) VALUES (?, ?, ?, ?, 'GENERAL', true, ?, ?)",
                warehouseId, plantId, "WH-" + prefix + "-" + warehouseId.toString().substring(0, 6), "Almacen " + prefix, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, true, ?, ?)",
                locationId, warehouseId, "LOC-" + prefix + "-" + locationId.toString().substring(0, 6), "Ubicacion " + prefix, Timestamp.from(now), Timestamp.from(now)
        );

        return new OrgContext(companyId, plantId, warehouseId, locationId, userId);
    }

    private UUID createLocation(UUID warehouseId, String code) {
        UUID locId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.storage_locations (id, warehouse_id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, true, ?, ?)",
                locId, warehouseId, code, "Ubicacion " + code, Timestamp.from(now), Timestamp.from(now)
        );
        return locId;
    }

    private UUID createItem(UUID companyId, String code, boolean lotTracked) {
        UUID itemId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, 'RAW_MATERIAL', 'KG', ?, true, ?, ?)",
                itemId, companyId, code + "-" + itemId.toString().substring(0, 6), "Item " + code, lotTracked, Timestamp.from(now), Timestamp.from(now)
        );
        return itemId;
    }

    private record ProductionContext(UUID workOrderId, UUID hpId, UUID releaseId) {}

    private ProductionContext createProductionPipeline(OrgContext ctx, UUID itemId, String codeSuffix, BigDecimal releasedQty) {
        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID inspId = UUID.randomUUID();
        UUID releaseId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'WO Desc', 100.000, 'KG', ?, 'CONFIRMED', ?, ?, ?, 0)",
                woId, ctx.companyId(), ctx.plantId(), "WO-" + codeSuffix + "-" + woId.toString().substring(0, 6), itemId,
                Timestamp.from(now), ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 1, 10.000, 'KG', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, woId, "HP-" + codeSuffix, ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) " +
                        "VALUES (?, ?, ?, 'Turno', '06:00:00', '14:00:00', true, ?)",
                shiftId, ctx.companyId(), "SH-" + codeSuffix + "-" + shiftId.toString().substring(0, 6), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Area', 'PRODUCCION', 'ACTIVA', ?, ?)",
                areaId, ctx.plantId(), "AR-" + codeSuffix + "-" + areaId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'WS', 'MAQUINADO', 'ACTIVA', ?, ?)",
                wsId, areaId, "WS-" + codeSuffix + "-" + wsId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, ?, 'TORNEADO', 'Op Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, "OP-" + codeSuffix, ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, ctx.userId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Device', 'TABLET', 'ACTIVE', ?, ?)",
                devId, ctx.companyId(), "DEV-" + codeSuffix + "-" + devId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Worker', 'Name', true, ?, ?)",
                workerId, ctx.companyId(), "W-" + codeSuffix + "-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, ctx.userId(), shiftId,
                Timestamp.from(now.minusSeconds(3600)), Timestamp.from(now), releasedQty, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'CONFORMING', ?, ?, 0.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, releasedQty, releasedQty, Timestamp.from(now.minusSeconds(1800)), Timestamp.from(now), ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 0)",
                releaseId, inspId, hpId, releasedQty, ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );

        return new ProductionContext(woId, hpId, releaseId);
    }

    private UUID createSecondReleaseForHp(OrgContext ctx, UUID hpId, String codeSuffix, BigDecimal releasedQty) {
        UUID opId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID wsId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID schId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID inspId = UUID.randomUUID();
        UUID releaseId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) " +
                        "VALUES (?, ?, ?, 'Turno', '06:00:00', '14:00:00', true, ?)",
                shiftId, ctx.companyId(), "SH2-" + codeSuffix + "-" + shiftId.toString().substring(0, 6), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Area', 'PRODUCCION', 'ACTIVA', ?, ?)",
                areaId, ctx.plantId(), "AR2-" + codeSuffix + "-" + areaId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'WS', 'MAQUINADO', 'ACTIVA', ?, ?)",
                wsId, areaId, "WS2-" + codeSuffix + "-" + wsId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 20, ?, 'TORNEADO', 'Op2 Desc', 'COMPLETED', ?, ?, ?, 0)",
                opId, hpId, "OP2-" + codeSuffix, ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                schId, opId, wsId, shiftId, ctx.userId(), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Device', 'TABLET', 'ACTIVE', ?, ?)",
                devId, ctx.companyId(), "DEV2-" + codeSuffix + "-" + devId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Worker', 'Name', true, ?, ?)",
                workerId, ctx.companyId(), "W2-" + codeSuffix + "-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, null, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, ?, 0)",
                execId, opId, schId, wsId, devId, workerId, ctx.userId(), shiftId,
                Timestamp.from(now.minusSeconds(3600)), Timestamp.from(now), releasedQty, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'CONFORMING', ?, ?, 0.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, execId, releasedQty, releasedQty, Timestamp.from(now.minusSeconds(1800)), Timestamp.from(now), ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 0)",
                releaseId, inspId, hpId, releasedQty, ctx.userId(), Timestamp.from(now), Timestamp.from(now)
        );
        return releaseId;
    }

    // =========================================================================
    // A. Concurrent Debits: twoConcurrentIssuesCannotOversell
    // =========================================================================
    @Test
    @DisplayName("A. Two concurrent issues requesting 7 each from a balance of 10: exactly 1 succeeds, 1 throws InsufficientStockException, remaining balance is 3")
    void twoConcurrentIssuesCannotOversell() throws Exception {
        OrgContext ctx = createOrgContext("OVERS-ISS");
        UUID itemId = createItem(ctx.companyId(), "ITM-OVERS-ISS", false);

        // Pre-create initial balance = 10
        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                new BigDecimal("10.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup", "INITIAL", null, ctx.userId()
        ));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.issueMaterials(new IssueCommand(
                            ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                            new BigDecimal("7.000"), null, "REQ-" + index, null, "Concurrent issue " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successes).hasSize(1);
        assertThat(errors).hasSize(1);
        assertThat(errors.getFirst()).isInstanceOf(InsufficientStockException.class);

        StockBalance remaining = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(remaining.getQuantity()).isEqualByComparingTo(new BigDecimal("3.000"));
    }

    // =========================================================================
    // B. Concurrent Debits: twoConcurrentProductionConsumptionsCannotOversell
    // =========================================================================
    @Test
    @DisplayName("B. Two concurrent production consumptions requesting 8 each from balance of 10: exactly 1 succeeds, 1 throws InsufficientStockException, remaining balance is 2")
    void twoConcurrentProductionConsumptionsCannotOversell() throws Exception {
        OrgContext ctx = createOrgContext("OVERS-CSM");
        UUID itemId = createItem(ctx.companyId(), "ITM-OVERS-CSM", false);

        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                new BigDecimal("10.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup", "INITIAL", null, ctx.userId()
        ));

        ProductionContext prod = createProductionPipeline(ctx, itemId, "CSM", new BigDecimal("10.000"));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.consumeForProduction(new ProductionConsumptionCommand(
                            prod.hpId(), ctx.locationId(), itemId,
                            new BigDecimal("8.000"), null, "Consumption " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successes).hasSize(1);
        assertThat(errors).hasSize(1);
        assertThat(errors.getFirst()).isInstanceOf(InsufficientStockException.class);

        StockBalance remaining = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(remaining.getQuantity()).isEqualByComparingTo(new BigDecimal("2.000"));
    }

    // =========================================================================
    // C. Concurrent Debits: twoConcurrentAdjustmentOutCannotOversell
    // =========================================================================
    @Test
    @DisplayName("C. Two concurrent ADJUSTMENT_OUT requesting 10 each from balance of 15: exactly 1 succeeds, 1 throws InsufficientStockException, remaining balance is 5")
    void twoConcurrentAdjustmentOutCannotOversell() throws Exception {
        OrgContext ctx = createOrgContext("OVERS-ADJ");
        UUID itemId = createItem(ctx.companyId(), "ITM-OVERS-ADJ", false);

        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                new BigDecimal("15.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup", "INITIAL", null, ctx.userId()
        ));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.adjustStock(new AdjustmentCommand(
                            ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                            new BigDecimal("10.000"), InventoryMovementType.ADJUSTMENT_OUT, null,
                            "Cycle count adjustment out", "ADJ_CYCLE", null, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successes).hasSize(1);
        assertThat(errors).hasSize(1);
        assertThat(errors.getFirst()).isInstanceOf(InsufficientStockException.class);

        StockBalance remaining = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(remaining.getQuantity()).isEqualByComparingTo(new BigDecimal("5.000"));
    }

    // =========================================================================
    // D. Concurrent First Credits Without Lot: concurrentFirstCreditsWithoutLotProduceOneBalance
    // =========================================================================
    @Test
    @DisplayName("D. 4 concurrent receipts on an empty location (lot==null): exactly 1 StockBalance row created with exact summed quantity")
    void concurrentFirstCreditsWithoutLotProduceOneBalance() throws Exception {
        OrgContext ctx = createOrgContext("FIRST-NOLOT");
        UUID itemId = createItem(ctx.companyId(), "ITM-FIRST-NOLOT", false);

        int threadCount = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.receiveMaterials(new ReceiptCommand(
                            ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                            new BigDecimal("10.000"), null, "PO-" + index, null, "First credit " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(4);

        List<StockBalance> balances = stockBalanceRepository.findByItemId(itemId);
        assertThat(balances).hasSize(1);
        assertThat(balances.getFirst().getQuantity()).isEqualByComparingTo(new BigDecimal("40.000"));
        assertThat(balances.getFirst().getLotId()).isNull();
    }

    // =========================================================================
    // E. Concurrent First Credits With Lot: concurrentFirstCreditsWithLotProduceOneBalance
    // =========================================================================
    @Test
    @DisplayName("E. Concurrent credits with same lotId on empty location: exactly 1 StockBalance row with summed quantity")
    void concurrentFirstCreditsWithLotProduceOneBalance() throws Exception {
        OrgContext ctx = createOrgContext("FIRST-LOT");
        UUID itemId = createItem(ctx.companyId(), "ITM-FIRST-LOT", true);

        // Pre-create external lot
        InventoryLot lot = inventoryLotRepository.save(new InventoryLot(
                UUID.randomUUID(), itemId, "LOT-PRE-001", "SUPP-001", null, Instant.now()
        ));

        int threadCount = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.adjustStock(new AdjustmentCommand(
                            ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                            new BigDecimal("15.000"), InventoryMovementType.ADJUSTMENT_IN, lot.getId(),
                            "Lot credit adjustment in", "ADJ_IN", null, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(4);

        List<StockBalance> balances = stockBalanceRepository.findByItemId(itemId);
        assertThat(balances).hasSize(1);
        assertThat(balances.getFirst().getLotId()).isEqualTo(lot.getId());
        assertThat(balances.getFirst().getQuantity()).isEqualByComparingTo(new BigDecimal("60.000"));
    }

    // =========================================================================
    // F. Many Concurrent Credits: manyConcurrentCreditsAccumulateWithoutLostUpdates
    // =========================================================================
    @Test
    @DisplayName("F. 10 concurrent credits accumulate without lost updates, resulting in exact sum")
    void manyConcurrentCreditsAccumulateWithoutLostUpdates() throws Exception {
        OrgContext ctx = createOrgContext("ACCUM-CRED");
        UUID itemId = createItem(ctx.companyId(), "ITM-ACCUM-CRED", false);

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.adjustStock(new AdjustmentCommand(
                            ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                            new BigDecimal("5.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                            "Credit accumulation test", "CYCLE", null, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(10);

        StockBalance balance = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(balance.getQuantity()).isEqualByComparingTo(new BigDecimal("50.000"));
    }

    // =========================================================================
    // G. Opposite Direction Transfers: oppositeDirectionTransfersDoNotOrderInvertDeadlock
    // =========================================================================
    @Test
    @DisplayName("G. Opposite direction transfers (A->B and B->A) execute concurrently without order-inversion deadlock")
    void oppositeDirectionTransfersDoNotOrderInvertDeadlock() throws Exception {
        OrgContext ctx = createOrgContext("XFER-DEAD");
        UUID itemId = createItem(ctx.companyId(), "ITM-XFER-DEAD", false);

        UUID locA = ctx.locationId();
        UUID locB = createLocation(ctx.warehouseId(), "LOC-B-" + UUID.randomUUID().toString().substring(0, 6));

        // Initial stock: 100 in locA, 100 in locB
        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), locA, itemId,
                new BigDecimal("100.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup A", "INITIAL", null, ctx.userId()
        ));
        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), locB, itemId,
                new BigDecimal("100.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup B", "INITIAL", null, ctx.userId()
        ));

        int threadCount = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            final UUID fromLoc = (i % 2 == 0) ? locA : locB;
            final UUID toLoc = (i % 2 == 0) ? locB : locA;

            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.transferStock(new TransferCommand(
                            ctx.companyId(), ctx.plantId(), fromLoc, toLoc, itemId,
                            new BigDecimal("10.000"), null, "TRANSFER", null, "Opposite transfer " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(4);

        // 2 transfers from A->B (20 out of A, 20 in B), 2 transfers from B->A (20 out of B, 20 in A)
        StockBalance balanceA = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locA, null).orElseThrow();
        StockBalance balanceB = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locB, null).orElseThrow();

        assertThat(balanceA.getQuantity()).isEqualByComparingTo(new BigDecimal("100.000"));
        assertThat(balanceB.getQuantity()).isEqualByComparingTo(new BigDecimal("100.000"));
        assertThat(stockBalanceRepository.sumQuantityByItemId(itemId)).isEqualByComparingTo(new BigDecimal("200.000"));
    }

    // =========================================================================
    // H. Concurrent Transfers Into New Destination: concurrentTransfersIntoNewDestinationProduceOneBalance
    // =========================================================================
    @Test
    @DisplayName("H. Concurrent transfers from distinct sources into a new destination produce exactly 1 destination balance")
    void concurrentTransfersIntoNewDestinationProduceOneBalance() throws Exception {
        OrgContext ctx = createOrgContext("XFER-NEWDEST");
        UUID itemId = createItem(ctx.companyId(), "ITM-XFER-NEWDEST", false);

        UUID locSource1 = ctx.locationId();
        UUID locSource2 = createLocation(ctx.warehouseId(), "LOC-SRC2-" + UUID.randomUUID().toString().substring(0, 6));
        UUID locDest = createLocation(ctx.warehouseId(), "LOC-DEST-" + UUID.randomUUID().toString().substring(0, 6));

        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), locSource1, itemId,
                new BigDecimal("50.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup S1", "INITIAL", null, ctx.userId()
        ));
        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), locSource2, itemId,
                new BigDecimal("50.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup S2", "INITIAL", null, ctx.userId()
        ));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.transferStock(new TransferCommand(
                        ctx.companyId(), ctx.plantId(), locSource1, locDest, itemId,
                        new BigDecimal("20.000"), null, "TRANSFER", null, "Transfer S1->Dest", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.transferStock(new TransferCommand(
                        ctx.companyId(), ctx.plantId(), locSource2, locDest, itemId,
                        new BigDecimal("20.000"), null, "TRANSFER", null, "Transfer S2->Dest", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(2);

        List<StockBalance> destBalances = stockBalanceRepository.findByStorageLocationId(locDest);
        assertThat(destBalances).hasSize(1);
        assertThat(destBalances.getFirst().getQuantity()).isEqualByComparingTo(new BigDecimal("40.000"));

        BigDecimal totalStock = stockBalanceRepository.sumQuantityByItemId(itemId);
        assertThat(totalStock).isEqualByComparingTo(new BigDecimal("100.000"));
    }

    // =========================================================================
    // I. Concurrent Transfers Preserve Total Stock: concurrentTransfersPreserveTotalStock
    // =========================================================================
    @Test
    @DisplayName("I. 10 concurrent transfers of 10 units each from A to B completely deplete A and preserve total stock")
    void concurrentTransfersPreserveTotalStock() throws Exception {
        OrgContext ctx = createOrgContext("XFER-TOTAL");
        UUID itemId = createItem(ctx.companyId(), "ITM-XFER-TOTAL", false);

        UUID locA = ctx.locationId();
        UUID locB = createLocation(ctx.warehouseId(), "LOC-B-" + UUID.randomUUID().toString().substring(0, 6));

        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), locA, itemId,
                new BigDecimal("100.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup A", "INITIAL", null, ctx.userId()
        ));

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.transferStock(new TransferCommand(
                            ctx.companyId(), ctx.plantId(), locA, locB, itemId,
                            new BigDecimal("10.000"), null, "TRANSFER", null, "Transfer " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(10);

        StockBalance balA = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locA, null).orElseThrow();
        StockBalance balB = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, locB, null).orElseThrow();

        assertThat(balA.getQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(balB.getQuantity()).isEqualByComparingTo(new BigDecimal("100.000"));
        assertThat(stockBalanceRepository.sumQuantityByItemId(itemId)).isEqualByComparingTo(new BigDecimal("100.000"));
    }

    // =========================================================================
    // J. Same QualityRelease Concurrent Double Submit: sameQualityReleaseConcurrentDoubleSubmitCreditsOnce
    // =========================================================================
    @Test
    @DisplayName("J. Double submission of the same QualityRelease: exactly 1 succeeds, 1 throws DuplicateProductionReceiptException, balance credited once")
    void sameQualityReleaseConcurrentDoubleSubmitCreditsOnce() throws Exception {
        OrgContext ctx = createOrgContext("QR-DOUBLE");
        UUID itemId = createItem(ctx.companyId(), "ITM-QR-DOUBLE", false);
        ProductionContext prod = createProductionPipeline(ctx, itemId, "QR-DBL", new BigDecimal("50.000"));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    InventoryMovement mov = warehouseService.receiveProduction(new ProductionReceiptCommand(
                            prod.releaseId(), ctx.locationId(), "Production receipt " + index, ctx.userId()
                    ));
                    successes.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successes).hasSize(1);
        assertThat(errors).hasSize(1);
        assertThat(errors.getFirst()).isInstanceOf(DuplicateProductionReceiptException.class);

        StockBalance destBalance = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(destBalance.getQuantity()).isEqualByComparingTo(new BigDecimal("50.000"));

        List<InventoryMovement> movements = inventoryMovementRepository.findByReferenceTypeAndReferenceId("QUALITY_RELEASE", prod.releaseId());
        assertThat(movements).hasSize(1);
    }

    // =========================================================================
    // K. Different QualityReleases Same HP: differentQualityReleasesSameHpShareOneProductionLot
    // =========================================================================
    @Test
    @DisplayName("K. Two concurrent partial QualityReleases for the same HP share exactly 1 production InventoryLot")
    void differentQualityReleasesSameHpShareOneProductionLot() throws Exception {
        OrgContext ctx = createOrgContext("QR-SAME-HP");
        UUID itemId = createItem(ctx.companyId(), "ITM-QR-SAME-HP", true);

        ProductionContext prod1 = createProductionPipeline(ctx, itemId, "HP-SHARE", new BigDecimal("30.000"));
        UUID release2Id = createSecondReleaseForHp(ctx, prod1.hpId(), "HP-SHARE-2", new BigDecimal("20.000"));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.receiveProduction(new ProductionReceiptCommand(
                        prod1.releaseId(), ctx.locationId(), "Partial receipt 1", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.receiveProduction(new ProductionReceiptCommand(
                        release2Id, ctx.locationId(), "Partial receipt 2", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(2);

        // Verify only 1 lot created for this HP
        Optional<InventoryLot> lotOpt = inventoryLotRepository.findByItemIdAndHpId(itemId, prod1.hpId());
        assertThat(lotOpt).isPresent();
        UUID sharedLotId = lotOpt.get().getId();

        List<InventoryLot> allLotsForHp = inventoryLotRepository.findByItemId(itemId);
        assertThat(allLotsForHp).hasSize(1);
        assertThat(allLotsForHp.getFirst().getId()).isEqualTo(sharedLotId);
    }

    // =========================================================================
    // L. Different QualityReleases Same HP Accumulate Released Qty: differentQualityReleasesSameHpAccumulateReleasedQty
    // =========================================================================
    @Test
    @DisplayName("L. Two concurrent partial QualityReleases for the same HP accumulate into a single StockBalance with combined quantity")
    void differentQualityReleasesSameHpAccumulateReleasedQty() throws Exception {
        OrgContext ctx = createOrgContext("QR-ACCUM-HP");
        UUID itemId = createItem(ctx.companyId(), "ITM-QR-ACCUM-HP", true);

        ProductionContext prod1 = createProductionPipeline(ctx, itemId, "HP-ACCUM", new BigDecimal("35.000"));
        UUID release2Id = createSecondReleaseForHp(ctx, prod1.hpId(), "HP-ACCUM-2", new BigDecimal("25.000"));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.receiveProduction(new ProductionReceiptCommand(
                        prod1.releaseId(), ctx.locationId(), "Partial receipt 1", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                successes.add(warehouseService.receiveProduction(new ProductionReceiptCommand(
                        release2Id, ctx.locationId(), "Partial receipt 2", ctx.userId()
                )));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(successes).hasSize(2);

        InventoryLot sharedLot = inventoryLotRepository.findByItemIdAndHpId(itemId, prod1.hpId()).orElseThrow();
        StockBalance balance = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), sharedLot.getId()).orElseThrow();

        assertThat(balance.getQuantity()).isEqualByComparingTo(new BigDecimal("60.000"));
    }

    // =========================================================================
    // M. Atomic Rollbacks: failedOperationRollsBackBalanceAndMovement
    // =========================================================================
    @Test
    @DisplayName("M. A failed operation cleanly rolls back stock balance mutation, movements, and movement lines")
    void failedOperationRollsBackBalanceAndMovement() {
        OrgContext ctx = createOrgContext("ROLLBACK-OP");
        UUID itemId = createItem(ctx.companyId(), "ITM-ROLLBACK-OP", false);

        // Pre-create balance = 10
        warehouseService.adjustStock(new AdjustmentCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                new BigDecimal("10.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                "Initial stock setup", "INITIAL", null, ctx.userId()
        ));

        long initialMovements = inventoryMovementRepository.count();

        // 1. Service-level exception: issue requesting more than available
        assertThatThrownBy(() -> warehouseService.issueMaterials(new IssueCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                new BigDecimal("50.000"), null, "FAIL-REQ", null, "Should fail", ctx.userId()
        ))).isInstanceOf(InsufficientStockException.class);

        // Verify balance unchanged and no movement inserted
        StockBalance balanceAfter = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(balanceAfter.getQuantity()).isEqualByComparingTo(new BigDecimal("10.000"));
        assertThat(inventoryMovementRepository.count()).isEqualTo(initialMovements);

        // 2. Transactional exception rollback: simulated downstream exception
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> txTemplate.execute(status -> {
            warehouseService.adjustStock(new AdjustmentCommand(
                    ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                    new BigDecimal("100.000"), InventoryMovementType.ADJUSTMENT_IN, null,
                    "Rollback test adjustment", "CYCLE", null, ctx.userId()
            ));
            throw new RuntimeException("Simulated post-mutation rollback");
        })).hasMessageContaining("Simulated post-mutation rollback");

        // Verify balance remains exactly 10 and movements count is unchanged
        balanceAfter = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(itemId, ctx.locationId(), null).orElseThrow();
        assertThat(balanceAfter.getQuantity()).isEqualByComparingTo(new BigDecimal("10.000"));
        assertThat(inventoryMovementRepository.count()).isEqualTo(initialMovements);
    }

    // =========================================================================
    // N. Atomic Rollbacks: failedTrackedReceiptDoesNotLeaveOrphanLot
    // =========================================================================
    @Test
    @DisplayName("N. Failed receipt of a lot-tracked item rolls back completely and does not leave an orphan InventoryLot")
    void failedTrackedReceiptDoesNotLeaveOrphanLot() {
        OrgContext ctx = createOrgContext("ROLLBACK-LOT");
        UUID itemId = createItem(ctx.companyId(), "ITM-ROLLBACK-LOT", true);

        long initialLots = inventoryLotRepository.count();
        long initialMovements = inventoryMovementRepository.count();

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> txTemplate.execute(status -> {
            warehouseService.receiveMaterials(new ReceiptCommand(
                    ctx.companyId(), ctx.plantId(), ctx.locationId(), itemId,
                    new BigDecimal("25.000"), "SUPP-ROLLBACK", "PO-ROLLBACK", null, "Will rollback", ctx.userId()
            ));
            throw new RuntimeException("Simulated abort after lot generation");
        })).hasMessageContaining("Simulated abort after lot generation");

        // Verify no orphan lot was committed
        assertThat(inventoryLotRepository.count()).isEqualTo(initialLots);
        assertThat(inventoryLotRepository.findByItemId(itemId)).isEmpty();

        // Verify no stock balance and no movement committed
        assertThat(stockBalanceRepository.findByItemId(itemId)).isEmpty();
        assertThat(inventoryMovementRepository.count()).isEqualTo(initialMovements);
    }
}
