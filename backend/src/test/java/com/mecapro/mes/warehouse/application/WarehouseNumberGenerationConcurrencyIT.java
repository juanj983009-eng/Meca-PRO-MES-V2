package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.warehouse.application.command.ReceiptCommand;
import com.mecapro.mes.warehouse.domain.InventoryLot;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.infrastructure.InventoryLotRepository;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 8 — Warehouse Number Generation Concurrency & Authoritative Contract Integration Tests")
class WarehouseNumberGenerationConcurrencyIT extends PostgresContainerBase {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Autowired
    private WarehouseService warehouseService;

    @Autowired
    private InventoryLotRepository inventoryLotRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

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

    @Test
    @DisplayName("1. N concurrent threads generating movements for the same company: zero collisions, perfectly sequential 000001..00000N")
    void concurrentMovements_sameCompany_perfectSequencingNoCollisions() throws Exception {
        OrgContext ctx = createOrgContext("CONC-MOV");
        UUID itemId = createItem(ctx.companyId(), "ITM-MOV", false);

        int threadCount = 10;
        List<UUID> locations = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            locations.add(createLocation(ctx.warehouseId(), "LOC-MOV-" + i));
        }

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> movements = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    ReceiptCommand cmd = new ReceiptCommand(
                            ctx.companyId(),
                            ctx.plantId(),
                            locations.get(index),
                            itemId,
                            new BigDecimal("10.000"),
                            null,
                            "REF-MOV-" + index,
                            null,
                            "Concurrent movement " + index,
                            ctx.userId()
                    );
                    InventoryMovement mov = warehouseService.receiveMaterials(cmd);
                    movements.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).as("All threads must finish within timeout").isTrue();
        assertThat(errors).as("No threads should encounter errors").isEmpty();
        assertThat(movements).hasSize(threadCount);

        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        Set<String> uniqueNumbers = movements.stream().map(InventoryMovement::getMovementNumber).collect(Collectors.toSet());
        assertThat(uniqueNumbers).hasSize(threadCount);

        List<String> sortedNumbers = movements.stream().map(InventoryMovement::getMovementNumber).sorted().toList();
        for (int j = 0; j < threadCount; j++) {
            String expected = String.format("MOV-%s-%06d", datePart, j + 1);
            assertThat(sortedNumbers.get(j)).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("2. N concurrent threads receiving the same lot-tracked item: zero collisions, perfectly sequential 000001..00000N")
    void concurrentLots_sameItem_perfectSequencingNoCollisions() throws Exception {
        OrgContext ctx = createOrgContext("CONC-LOT");
        UUID itemId = createItem(ctx.companyId(), "ITM-LOT", true);

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        List<InventoryMovement> movements = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    ReceiptCommand cmd = new ReceiptCommand(
                            ctx.companyId(),
                            ctx.plantId(),
                            ctx.locationId(),
                            itemId,
                            new BigDecimal("5.000"),
                            "SUPP-LOT-" + index,
                            "REF-LOT-" + index,
                            null,
                            "Concurrent lot " + index,
                            ctx.userId()
                    );
                    InventoryMovement mov = warehouseService.receiveMaterials(cmd);
                    movements.add(mov);
                } catch (Throwable t) {
                    errors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).as("All threads must finish within timeout").isTrue();
        assertThat(errors).as("No threads should encounter errors").isEmpty();
        assertThat(movements).hasSize(threadCount);

        List<InventoryLot> lots = inventoryLotRepository.findByItemId(itemId);
        assertThat(lots).hasSize(threadCount);

        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        Set<String> uniqueLotNumbers = lots.stream().map(InventoryLot::getLotNumber).collect(Collectors.toSet());
        assertThat(uniqueLotNumbers).hasSize(threadCount);

        List<String> sortedLots = lots.stream().map(InventoryLot::getLotNumber).sorted().toList();
        for (int j = 0; j < threadCount; j++) {
            String expected = String.format("LOT-%s-%06d", datePart, j + 1);
            assertThat(sortedLots.get(j)).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("3. Multi-company numbering isolation: two independent companies each start at 000001")
    void multiCompanyIsolation_eachStartsAtOne() throws Exception {
        OrgContext ctxA = createOrgContext("CMP-A");
        OrgContext ctxB = createOrgContext("CMP-B");
        UUID itemA = createItem(ctxA.companyId(), "ITM-A", false);
        UUID itemB = createItem(ctxB.companyId(), "ITM-B", false);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        List<InventoryMovement> movements = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                ReceiptCommand cmdA = new ReceiptCommand(
                        ctxA.companyId(), ctxA.plantId(), ctxA.locationId(), itemA,
                        new BigDecimal("10.000"), null, null, null, "Company A receipt", ctxA.userId()
                );
                movements.add(warehouseService.receiveMaterials(cmdA));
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
                ReceiptCommand cmdB = new ReceiptCommand(
                        ctxB.companyId(), ctxB.plantId(), ctxB.locationId(), itemB,
                        new BigDecimal("20.000"), null, null, null, "Company B receipt", ctxB.userId()
                );
                movements.add(warehouseService.receiveMaterials(cmdB));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(movements).hasSize(2);

        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        String expected = String.format("MOV-%s-000001", datePart);

        InventoryMovement movA = movements.stream().filter(m -> m.getCompanyId().equals(ctxA.companyId())).findFirst().orElseThrow();
        InventoryMovement movB = movements.stream().filter(m -> m.getCompanyId().equals(ctxB.companyId())).findFirst().orElseThrow();

        assertThat(movA.getMovementNumber()).isEqualTo(expected);
        assertThat(movB.getMovementNumber()).isEqualTo(expected);
    }

    @Test
    @DisplayName("4. Multi-item lot isolation: two independent items each start at 000001")
    void multiItemLotIsolation_eachStartsAtOne() throws Exception {
        OrgContext ctx = createOrgContext("MULTI-ITM");
        UUID itemA = createItem(ctx.companyId(), "ITM-LA", true);
        UUID itemB = createItem(ctx.companyId(), "ITM-LB", true);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        List<InventoryMovement> movements = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                ReceiptCommand cmdA = new ReceiptCommand(
                        ctx.companyId(), ctx.plantId(), ctx.locationId(), itemA,
                        new BigDecimal("10.000"), "SUPP-A", null, null, "Item A receipt", ctx.userId()
                );
                movements.add(warehouseService.receiveMaterials(cmdA));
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
                ReceiptCommand cmdB = new ReceiptCommand(
                        ctx.companyId(), ctx.plantId(), ctx.locationId(), itemB,
                        new BigDecimal("20.000"), "SUPP-B", null, null, "Item B receipt", ctx.userId()
                );
                movements.add(warehouseService.receiveMaterials(cmdB));
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                doneLatch.countDown();
            }
        });

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(movements).hasSize(2);

        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        String expectedLot = String.format("LOT-%s-000001", datePart);

        List<InventoryLot> lotsA = inventoryLotRepository.findByItemId(itemA);
        List<InventoryLot> lotsB = inventoryLotRepository.findByItemId(itemB);

        assertThat(lotsA).hasSize(1);
        assertThat(lotsB).hasSize(1);

        assertThat(lotsA.get(0).getLotNumber()).isEqualTo(expectedLot);
        assertThat(lotsB.get(0).getLotNumber()).isEqualTo(expectedLot);
    }

    @Test
    @DisplayName("5. Contract: receipts with identical supplierLot create separate authoritative internal lots")
    void receiptsWithIdenticalSupplierLot_createSeparateAuthoritativeLots() {
        OrgContext ctx = createOrgContext("SAME-SUPP");
        UUID item = createItem(ctx.companyId(), "ITM-SAME", true);

        ReceiptCommand cmd1 = new ReceiptCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), item,
                new BigDecimal("15.000"), "SUPP-COMMON-BATCH", null, null, "Receipt 1", ctx.userId()
        );
        warehouseService.receiveMaterials(cmd1);

        ReceiptCommand cmd2 = new ReceiptCommand(
                ctx.companyId(), ctx.plantId(), ctx.locationId(), item,
                new BigDecimal("25.000"), "SUPP-COMMON-BATCH", null, null, "Receipt 2", ctx.userId()
        );
        warehouseService.receiveMaterials(cmd2);

        List<InventoryLot> lots = inventoryLotRepository.findByItemId(item);
        assertThat(lots).hasSize(2);

        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        assertThat(lots.get(0).getLotNumber()).isEqualTo(String.format("LOT-%s-000001", datePart));
        assertThat(lots.get(1).getLotNumber()).isEqualTo(String.format("LOT-%s-000002", datePart));
        assertThat(lots.get(0).getSupplierLot()).isEqualTo("SUPP-COMMON-BATCH");
        assertThat(lots.get(1).getSupplierLot()).isEqualTo("SUPP-COMMON-BATCH");
        assertThat(lots.get(0).getId()).isNotEqualTo(lots.get(1).getId());
    }
}
