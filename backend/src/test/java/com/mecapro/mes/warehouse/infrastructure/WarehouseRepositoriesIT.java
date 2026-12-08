package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.warehouse.domain.InventoryLot;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.InventoryMovementLine;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.domain.MovementStatus;
import com.mecapro.mes.warehouse.domain.StockBalance;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.hibernate.proxy.HibernateProxy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 8 — Warehouse Repositories & Real Hibernate Proxy Integration Tests")
class WarehouseRepositoriesIT extends PostgresContainerBase {

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private StorageLocationRepository storageLocationRepository;

    @Autowired
    private InventoryLotRepository inventoryLotRepository;

    @Autowired
    private StockBalanceRepository stockBalanceRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private InventoryMovementLineRepository inventoryMovementLineRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID userId;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-REPO-" + companyId.toString().substring(0, 8), "Empresa Repo", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-REPO-" + plantId.toString().substring(0, 8), "Planta Repo", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hashed_pwd', 'ACTIVE', ?, ?)",
                userId, companyId, "user.repo." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @Transactional
    @DisplayName("1. ItemRepository: CRUD, búsquedas por código y filtros por compañía")
    void testItemRepositoryQueries() {
        Instant now = Instant.now();
        Item item1 = new Item(
                UUID.randomUUID(), companyId, "ITM-001", "Item Uno", "Desc 1",
                ItemType.RAW_MATERIAL, "KG", false, BigDecimal.valueOf(10.0), true, now, now
        );
        Item item2 = new Item(
                UUID.randomUUID(), companyId, "ITM-002", "Item Dos", "Desc 2",
                ItemType.FINISHED_GOOD, "UND", true, BigDecimal.valueOf(5.0), false, now, now
        );

        itemRepository.save(item1);
        itemRepository.save(item2);

        Optional<Item> found = itemRepository.findByCompanyIdAndCode(companyId, "ITM-001");
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Item Uno");

        assertThat(itemRepository.existsByCompanyIdAndCode(companyId, "ITM-001")).isTrue();
        assertThat(itemRepository.existsByCompanyIdAndCode(companyId, "ITM-999")).isFalse();

        List<Item> allCompanyItems = itemRepository.findByCompanyId(companyId);
        assertThat(allCompanyItems).hasSize(2);

        List<Item> activeItems = itemRepository.findByCompanyIdAndActiveTrue(companyId);
        assertThat(activeItems).hasSize(1);
        assertThat(activeItems.get(0).getCode()).isEqualTo("ITM-001");
    }

    @Test
    @Transactional
    @DisplayName("2. WarehouseRepository & StorageLocationRepository: Jerarquía de almacenamiento y consultas por planta/almacén")
    void testWarehouseAndStorageLocationRepositories() {
        Instant now = Instant.now();
        Warehouse wh = new Warehouse(
                UUID.randomUUID(), plantId, "WH-MAIN", "Almacén Central",
                WarehouseType.GENERAL, true, now, now
        );
        warehouseRepository.save(wh);

        Optional<Warehouse> foundWh = warehouseRepository.findByPlantIdAndCode(plantId, "WH-MAIN");
        assertThat(foundWh).isPresent();
        assertThat(warehouseRepository.existsByPlantIdAndCode(plantId, "WH-MAIN")).isTrue();
        assertThat(warehouseRepository.findByPlantId(plantId)).hasSize(1);
        assertThat(warehouseRepository.findByPlantIdAndActiveTrue(plantId)).hasSize(1);

        StorageLocation loc1 = new StorageLocation(
                UUID.randomUUID(), wh.getId(), "LOC-A1", "Estantería A1", true, now, now
        );
        StorageLocation loc2 = new StorageLocation(
                UUID.randomUUID(), wh.getId(), "LOC-B1", "Estantería B1", false, now, now
        );
        storageLocationRepository.save(loc1);
        storageLocationRepository.save(loc2);

        Optional<StorageLocation> foundLoc = storageLocationRepository.findByWarehouseIdAndCode(wh.getId(), "LOC-A1");
        assertThat(foundLoc).isPresent();
        assertThat(storageLocationRepository.existsByWarehouseIdAndCode(wh.getId(), "LOC-A1")).isTrue();
        assertThat(storageLocationRepository.findByWarehouseId(wh.getId())).hasSize(2);
        assertThat(storageLocationRepository.findByWarehouseIdAndActiveTrue(wh.getId())).hasSize(1);
    }

    @Test
    @Transactional
    @DisplayName("3. InventoryLotRepository: Registro y búsqueda de lotes")
    void testInventoryLotRepository() {
        Instant now = Instant.now();
        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), companyId, "ITM-LOT", "Item Lote", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true, now, now
        ));

        InventoryLot lot = new InventoryLot(
                UUID.randomUUID(), item.getId(), "LOT-2026-001", "SUPP-LOT-99", null, now
        );
        inventoryLotRepository.save(lot);

        Optional<InventoryLot> foundLot = inventoryLotRepository.findByItemIdAndLotNumber(item.getId(), "LOT-2026-001");
        assertThat(foundLot).isPresent();
        assertThat(foundLot.get().getSupplierLot()).isEqualTo("SUPP-LOT-99");
        assertThat(foundLot.get().isExternalLot()).isTrue();

        assertThat(inventoryLotRepository.existsByItemIdAndLotNumber(item.getId(), "LOT-2026-001")).isTrue();
        assertThat(inventoryLotRepository.findByItemId(item.getId())).hasSize(1);
    }

    @Test
    @Transactional
    @DisplayName("4. StockBalanceRepository: findForUpdate con bloqueo pesimista y agregaciones de cantidad")
    void testStockBalanceRepositoryAndPessimisticLock() {
        Instant now = Instant.now();
        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), companyId, "ITM-BAL", "Item Balance", null,
                ItemType.FINISHED_GOOD, "UND", true, null, true, now, now
        ));

        Warehouse wh = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plantId, "WH-BAL", "Almacén Bal",
                WarehouseType.FINISHED_GOODS, true, now, now
        ));

        StorageLocation loc1 = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), wh.getId(), "LOC-1", "Ubicación 1", true, now, now
        ));
        StorageLocation loc2 = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), wh.getId(), "LOC-2", "Ubicación 2", true, now, now
        ));

        InventoryLot lot = inventoryLotRepository.save(new InventoryLot(
                UUID.randomUUID(), item.getId(), "LOT-BAL-1", null, null, now
        ));

        // Balance con lote en loc1
        StockBalance sb1 = new StockBalance(UUID.randomUUID(), item.getId(), loc1.getId(), lot.getId(), BigDecimal.valueOf(50.0));
        // Balance sin lote en loc2
        StockBalance sb2 = new StockBalance(UUID.randomUUID(), item.getId(), loc2.getId(), null, BigDecimal.valueOf(25.5));
        stockBalanceRepository.save(sb1);
        stockBalanceRepository.save(sb2);

        // Búsqueda con y sin lote
        Optional<StockBalance> foundWithLot = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(
                item.getId(), loc1.getId(), lot.getId()
        );
        assertThat(foundWithLot).isPresent();
        assertThat(foundWithLot.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(50.0));

        Optional<StockBalance> foundWithoutLot = stockBalanceRepository.findByItemIdAndStorageLocationIdAndLotId(
                item.getId(), loc2.getId(), null
        );
        assertThat(foundWithoutLot).isPresent();
        assertThat(foundWithoutLot.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(25.5));

        // Bloqueo pesimista findForUpdate
        Optional<StockBalance> locked = stockBalanceRepository.findForUpdate(item.getId(), loc1.getId(), lot.getId());
        assertThat(locked).isPresent();
        locked.get().increase(BigDecimal.valueOf(10.0));
        stockBalanceRepository.save(locked.get());

        // Agregaciones
        BigDecimal totalItemStock = stockBalanceRepository.sumQuantityByItemId(item.getId());
        assertThat(totalItemStock).isEqualByComparingTo(BigDecimal.valueOf(85.5));

        BigDecimal loc1Stock = stockBalanceRepository.sumQuantityByItemIdAndStorageLocationId(item.getId(), loc1.getId());
        assertThat(loc1Stock).isEqualByComparingTo(BigDecimal.valueOf(60.0));
    }

    @Test
    @Transactional
    @DisplayName("5. InventoryMovementRepository & LineRepository: Registro de movimientos y líneas con validación de idempotencia")
    void testInventoryMovementAndLineRepositories() {
        Instant now = Instant.now();
        Item item = itemRepository.save(new Item(
                UUID.randomUUID(), companyId, "ITM-MOV", "Item Mov", null,
                ItemType.FINISHED_GOOD, "UND", false, null, true, now, now
        ));

        Warehouse wh = warehouseRepository.save(new Warehouse(
                UUID.randomUUID(), plantId, "WH-MOV", "Almacén Mov",
                WarehouseType.GENERAL, true, now, now
        ));

        StorageLocation loc = storageLocationRepository.save(new StorageLocation(
                UUID.randomUUID(), wh.getId(), "LOC-IN", "Ubicación Entrada", true, now, now
        ));

        UUID qualityReleaseId = UUID.randomUUID();

        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(), companyId, plantId, "MOV-2026-0001",
                InventoryMovementType.PRODUCTION_RECEIPT, MovementStatus.POSTED,
                "QUALITY_RELEASE", qualityReleaseId, null,
                userId, now, now
        );
        inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(), 1, item.getId(), null, null, loc.getId(), BigDecimal.valueOf(100.0), now
        );
        inventoryMovementLineRepository.save(line);

        // Verificaciones
        assertThat(inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", qualityReleaseId
        )).isTrue();

        assertThat(inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", UUID.randomUUID()
        )).isFalse();

        List<InventoryMovementLine> lines = inventoryMovementLineRepository.findByMovementIdOrderByLineNumberAsc(movement.getId());
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(100.0));
        assertThat(lines.get(0).getToLocationId()).isEqualTo(loc.getId());
    }

    @Test
    @Transactional
    @DisplayName("6. Hibernate Proxy Real: getReference produce HibernateProxy, equals simétrico, hash idéntico y coherencia en HashSet")
    void testRealHibernateProxyContract() {
        Instant now = Instant.now();
        Item directItem = new Item(
                UUID.randomUUID(), companyId, "ITM-PROXY", "Proxy Target Item", "Desc",
                ItemType.FINISHED_GOOD, "UND", true, BigDecimal.ZERO, true, now, now
        );

        // Guardar y persistir en la base de datos
        itemRepository.saveAndFlush(directItem);

        // Limpiar el contexto de persistencia para que la entidad no esté en caché L1
        entityManager.clear();

        // Obtener la referencia diferida (proxy Hibernate)
        Item proxyItem = entityManager.getReference(Item.class, directItem.getId());

        // 1. Demostrar que es una instancia de HibernateProxy
        assertThat(proxyItem).isInstanceOf(HibernateProxy.class);
        assertThat(Hibernate.isInitialized(proxyItem)).isFalse();

        // 2. Demostrar que Hibernate.getClass resuelve Item.class
        assertThat(Hibernate.getClass(proxyItem)).isEqualTo(Item.class);
        assertThat(Hibernate.getClass(directItem)).isEqualTo(Item.class);

        // 3. Demostrar equivalencia equals simétrica
        assertThat(directItem.equals(proxyItem)).as("direct.equals(proxy) debe ser true").isTrue();
        assertThat(proxyItem.equals(directItem)).as("proxy.equals(direct) debe ser true").isTrue();

        // 4. Demostrar estabilidad de hash code
        assertThat(directItem.hashCode())
                .as("hashCode de direct y proxy deben ser idénticos")
                .isEqualTo(proxyItem.hashCode());

        // 5. Demostrar comportamiento en colecciones basadas en hash (HashSet)
        Set<Item> setWithDirect = new HashSet<>();
        setWithDirect.add(directItem);
        assertThat(setWithDirect.contains(proxyItem))
                .as("HashSet con entidad directa debe contener el proxy")
                .isTrue();

        Set<Item> setWithProxy = new HashSet<>();
        setWithProxy.add(proxyItem);
        assertThat(setWithProxy.contains(directItem))
                .as("HashSet con proxy debe contener la entidad directa")
                .isTrue();
    }
}
