package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.warehouse.application.dto.InventoryLotDetail;
import com.mecapro.mes.warehouse.application.dto.InventoryMovementDetail;
import com.mecapro.mes.warehouse.application.dto.ItemDetail;
import com.mecapro.mes.warehouse.application.dto.ItemStockSummary;
import com.mecapro.mes.warehouse.application.dto.StockBalanceDetail;
import com.mecapro.mes.warehouse.application.dto.StorageLocationDetail;
import com.mecapro.mes.warehouse.application.dto.WarehouseDetail;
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
import com.mecapro.mes.warehouse.domain.exception.InventoryLotNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.ItemNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.StorageLocationNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.WarehouseNotFoundException;
import com.mecapro.mes.warehouse.infrastructure.InventoryLotRepository;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementLineRepository;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import com.mecapro.mes.warehouse.infrastructure.StockBalanceRepository;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WarehouseQueryServiceTest {

    @Mock
    private ItemRepository itemRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private StorageLocationRepository storageLocationRepository;
    @Mock
    private StockBalanceRepository stockBalanceRepository;
    @Mock
    private InventoryLotRepository inventoryLotRepository;
    @Mock
    private InventoryMovementRepository inventoryMovementRepository;
    @Mock
    private InventoryMovementLineRepository inventoryMovementLineRepository;
    @Mock
    private com.mecapro.mes.quality.infrastructure.QualityReleaseRepository qualityReleaseRepository;

    private WarehouseQueryService queryService;

    private UUID companyId;
    private UUID plantId;
    private Instant now;

    @BeforeEach
    void setUp() {
        queryService = new WarehouseQueryService(
                itemRepository,
                warehouseRepository,
                storageLocationRepository,
                stockBalanceRepository,
                inventoryLotRepository,
                inventoryMovementRepository,
                inventoryMovementLineRepository,
                qualityReleaseRepository
        );

        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        now = Instant.parse("2026-09-21T10:00:00Z");
    }

    // =========================================================================
    // ITEM QUERIES
    // =========================================================================

    @Test
    @DisplayName("listItems filters by type, active, and search string")
    void listItemsFiltersCorrectly() {
        Item item1 = new Item(UUID.randomUUID(), companyId, "ACERO-1045", "Barra Acero 1045", "Desc", ItemType.RAW_MATERIAL, "KG", false, BigDecimal.TEN, true, now, now);
        Item item2 = new Item(UUID.randomUUID(), companyId, "ACERO-1020", "Barra Acero 1020", "Desc", ItemType.RAW_MATERIAL, "KG", false, BigDecimal.TEN, false, now, now);
        Item item3 = new Item(UUID.randomUUID(), companyId, "EJE-MEC-01", "Eje Mecanizado", "Desc", ItemType.FINISHED_GOOD, "UND", true, BigDecimal.ONE, true, now, now);

        when(itemRepository.findByCompanyId(companyId)).thenReturn(List.of(item1, item2, item3));

        // Filter RAW_MATERIAL, active=true, search="1045"
        List<ItemDetail> results = queryService.listItems(companyId, ItemType.RAW_MATERIAL, true, "1045");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).code()).isEqualTo("ACERO-1045");

        // Filter active=true without type
        List<ItemDetail> activeOnly = queryService.listItems(companyId, null, true, null);
        assertThat(activeOnly).hasSize(2);
    }

    @Test
    @DisplayName("getItemById returns detail or throws ItemNotFoundException")
    void getItemByIdWorks() {
        UUID itemId = UUID.randomUUID();
        Item item = new Item(itemId, companyId, "CODE-01", "Name", "Desc", ItemType.COMPONENT, "UND", false, null, true, now, now);

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        ItemDetail detail = queryService.getItemById(itemId);
        assertThat(detail.id()).isEqualTo(itemId);
        assertThat(detail.code()).isEqualTo("CODE-01");

        UUID nonExistent = UUID.randomUUID();
        when(itemRepository.findById(nonExistent)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queryService.getItemById(nonExistent))
                .isInstanceOf(ItemNotFoundException.class);
    }

    // =========================================================================
    // WAREHOUSE & LOCATION QUERIES
    // =========================================================================

    @Test
    @DisplayName("listWarehouses and getWarehouseById work as expected")
    void warehouseQueriesWork() {
        UUID whId = UUID.randomUUID();
        Warehouse wh = new Warehouse(whId, plantId, "WH-MAIN", "Main WH", WarehouseType.GENERAL, true, now, now);

        when(warehouseRepository.findByPlantId(plantId)).thenReturn(List.of(wh));
        when(warehouseRepository.findById(whId)).thenReturn(Optional.of(wh));

        List<WarehouseDetail> list = queryService.listWarehouses(plantId, true);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).code()).isEqualTo("WH-MAIN");

        WarehouseDetail detail = queryService.getWarehouseById(whId);
        assertThat(detail.code()).isEqualTo("WH-MAIN");

        UUID nonExistent = UUID.randomUUID();
        when(warehouseRepository.findById(nonExistent)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queryService.getWarehouseById(nonExistent))
                .isInstanceOf(WarehouseNotFoundException.class);
    }

    @Test
    @DisplayName("listLocations and getLocationById work as expected")
    void locationQueriesWork() {
        UUID whId = UUID.randomUUID();
        UUID locId = UUID.randomUUID();
        StorageLocation loc = new StorageLocation(locId, whId, "LOC-01", "Rack 1", true, now, now);

        when(storageLocationRepository.findByWarehouseId(whId)).thenReturn(List.of(loc));
        when(storageLocationRepository.findById(locId)).thenReturn(Optional.of(loc));

        List<StorageLocationDetail> list = queryService.listLocations(whId, true);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).code()).isEqualTo("LOC-01");

        StorageLocationDetail detail = queryService.getLocationById(locId);
        assertThat(detail.code()).isEqualTo("LOC-01");

        UUID nonExistent = UUID.randomUUID();
        when(storageLocationRepository.findById(nonExistent)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queryService.getLocationById(nonExistent))
                .isInstanceOf(StorageLocationNotFoundException.class);
    }

    // =========================================================================
    // STOCK BALANCE & SUMMARY QUERIES
    // =========================================================================

    @Test
    @DisplayName("listStockBalances maps and enriches details with item, location, warehouse, and lot")
    void listStockBalancesEnrichesDetails() {
        UUID itemId = UUID.randomUUID();
        UUID whId = UUID.randomUUID();
        UUID locId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();

        Item item = new Item(itemId, companyId, "ITEM-01", "Test Item", "Desc", ItemType.RAW_MATERIAL, "KG", true, new BigDecimal("20.000"), true, now, now);
        Warehouse wh = new Warehouse(whId, plantId, "WH-01", "Warehouse 1", WarehouseType.GENERAL, true, now, now);
        StorageLocation loc = new StorageLocation(locId, whId, "LOC-01", "Loc 1", true, now, now);
        InventoryLot lot = new InventoryLot(lotId, itemId, "LOT-001", null, null, now);
        StockBalance balance = new StockBalance(UUID.randomUUID(), itemId, locId, lotId, new BigDecimal("15.000"));

        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(balance));
        when(storageLocationRepository.findAllById(any())).thenReturn(List.of(loc));
        when(warehouseRepository.findAllById(any())).thenReturn(List.of(wh));
        when(itemRepository.findAllById(any())).thenReturn(List.of(item));
        when(inventoryLotRepository.findAllById(any())).thenReturn(List.of(lot));

        List<StockBalanceDetail> details = queryService.listStockBalances(plantId, whId, itemId, false);

        assertThat(details).hasSize(1);
        StockBalanceDetail d = details.get(0);
        assertThat(d.itemCode()).isEqualTo("ITEM-01");
        assertThat(d.warehouseCode()).isEqualTo("WH-01");
        assertThat(d.storageLocationCode()).isEqualTo("LOC-01");
        assertThat(d.lotNumber()).isEqualTo("LOT-001");
        assertThat(d.quantity()).isEqualByComparingTo("15.000");
        assertThat(d.availableQty()).isEqualByComparingTo("15.000");
    }

    @Test
    @DisplayName("getItemStockSummary calculates totalQuantity and lowStock flag")
    void getItemStockSummaryWorks() {
        UUID itemId = UUID.randomUUID();
        Item item = new Item(itemId, companyId, "ITEM-MIN", "Min Item", "Desc", ItemType.RAW_MATERIAL, "KG", false, new BigDecimal("20.000"), true, now, now);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance b1 = new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("5.000"));
        StockBalance b2 = new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("7.000"));
        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(b1, b2));

        ItemStockSummary summary = queryService.getItemStockSummary(companyId, itemId);

        assertThat(summary.totalQuantity()).isEqualByComparingTo("12.000");
        assertThat(summary.isLowStock()).isTrue();
        assertThat(summary.balancesCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("listLowStockItems returns only items below minStock")
    void listLowStockItemsWorks() {
        UUID item1Id = UUID.randomUUID();
        UUID item2Id = UUID.randomUUID();
        Item item1 = new Item(item1Id, companyId, "ITEM-LOW", "Low Item", "Desc", ItemType.RAW_MATERIAL, "KG", false, new BigDecimal("50.000"), true, now, now);
        Item item2 = new Item(item2Id, companyId, "ITEM-OK", "Ok Item", "Desc", ItemType.RAW_MATERIAL, "KG", false, new BigDecimal("10.000"), true, now, now);

        when(itemRepository.findByCompanyId(companyId)).thenReturn(List.of(item1, item2));

        when(stockBalanceRepository.findByItemId(item1Id)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), item1Id, UUID.randomUUID(), null, new BigDecimal("20.000"))
        ));
        when(stockBalanceRepository.findByItemId(item2Id)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), item2Id, UUID.randomUUID(), null, new BigDecimal("30.000"))
        ));

        List<ItemStockSummary> lowStockItems = queryService.listLowStockItems(companyId);

        assertThat(lowStockItems).hasSize(1);
        assertThat(lowStockItems.get(0).itemId()).isEqualTo(item1Id);
        assertThat(lowStockItems.get(0).isLowStock()).isTrue();
    }

    @Test
    @DisplayName("exact low stock rule: strictly less than minStock (not <=)")
    void lowStockBoundaryRules() {
        UUID itemId = UUID.randomUUID();

        // 1. qty 9 / min 10 -> true
        Item item1 = new Item(itemId, companyId, "ITEM-1", "Item 1", "Desc", ItemType.RAW_MATERIAL, "KG", false, new BigDecimal("10.000"), true, now, now);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item1));
        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("9.000"))
        ));
        ItemStockSummary s1 = queryService.getItemStockSummary(companyId, itemId);
        assertThat(s1.isLowStock()).isTrue();

        // 2. qty 10 / min 10 -> false (equality does not trigger low stock)
        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("10.000"))
        ));
        ItemStockSummary s2 = queryService.getItemStockSummary(companyId, itemId);
        assertThat(s2.isLowStock()).isFalse();

        // 3. qty 11 / min 10 -> false
        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("11.000"))
        ));
        ItemStockSummary s3 = queryService.getItemStockSummary(companyId, itemId);
        assertThat(s3.isLowStock()).isFalse();

        // 4. min null -> false
        Item itemNullMin = new Item(itemId, companyId, "ITEM-NULL", "Item Null Min", "Desc", ItemType.RAW_MATERIAL, "KG", false, null, true, now, now);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(itemNullMin));
        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(
                new StockBalance(UUID.randomUUID(), itemId, UUID.randomUUID(), null, new BigDecimal("0.000"))
        ));
        ItemStockSummary s4 = queryService.getItemStockSummary(companyId, itemId);
        assertThat(s4.isLowStock()).isFalse();
    }

    @Test
    @DisplayName("listStockBalances filters by locationId and lotId")
    void listStockBalancesFiltersByLocationAndLot() {
        UUID itemId = UUID.randomUUID();
        UUID whId = UUID.randomUUID();
        UUID loc1 = UUID.randomUUID();
        UUID loc2 = UUID.randomUUID();
        UUID lot1 = UUID.randomUUID();
        UUID lot2 = UUID.randomUUID();

        Item item = new Item(itemId, companyId, "ITEM-01", "Test Item", "Desc", ItemType.RAW_MATERIAL, "KG", true, new BigDecimal("20.000"), true, now, now);
        Warehouse wh = new Warehouse(whId, plantId, "WH-01", "Warehouse 1", WarehouseType.GENERAL, true, now, now);
        StorageLocation sl1 = new StorageLocation(loc1, whId, "LOC-01", "Loc 1", true, now, now);
        StorageLocation sl2 = new StorageLocation(loc2, whId, "LOC-02", "Loc 2", true, now, now);
        InventoryLot il1 = new InventoryLot(lot1, itemId, "LOT-001", null, null, now);
        InventoryLot il2 = new InventoryLot(lot2, itemId, "LOT-002", null, null, now);

        StockBalance b1 = new StockBalance(UUID.randomUUID(), itemId, loc1, lot1, new BigDecimal("5.000"));
        StockBalance b2 = new StockBalance(UUID.randomUUID(), itemId, loc2, lot2, new BigDecimal("10.000"));

        when(stockBalanceRepository.findByItemId(itemId)).thenReturn(List.of(b1, b2));
        when(storageLocationRepository.findAllById(any())).thenReturn(List.of(sl1, sl2));
        when(warehouseRepository.findAllById(any())).thenReturn(List.of(wh));
        when(itemRepository.findAllById(any())).thenReturn(List.of(item));
        when(inventoryLotRepository.findAllById(any())).thenReturn(List.of(il1, il2));

        // Filter by loc1
        List<StockBalanceDetail> byLoc = queryService.listStockBalances(plantId, whId, loc1, itemId, null, null);
        assertThat(byLoc).hasSize(1);
        assertThat(byLoc.get(0).storageLocationId()).isEqualTo(loc1);

        // Filter by lot2
        List<StockBalanceDetail> byLot = queryService.listStockBalances(plantId, whId, null, itemId, lot2, null);
        assertThat(byLot).hasSize(1);
        assertThat(byLot.get(0).lotId()).isEqualTo(lot2);
    }

    // =========================================================================
    // LOT QUERIES
    // =========================================================================

    @Test
    @DisplayName("listLotsByItem and getLotById return lot details with authoritative hpId origin")
    void lotQueriesWork() {
        UUID itemId = UUID.randomUUID();
        UUID externalLotId = UUID.randomUUID();
        UUID prodLotId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();

        InventoryLot externalLot = new InventoryLot(externalLotId, itemId, "LOT-EXT-100", "SUPP-100", null, now);
        InventoryLot prodLot = new InventoryLot(prodLotId, itemId, "LOT-PRD-200", null, hpId, now);

        when(inventoryLotRepository.findByItemId(itemId)).thenReturn(List.of(externalLot, prodLot));
        when(inventoryLotRepository.findById(externalLotId)).thenReturn(Optional.of(externalLot));
        when(inventoryLotRepository.findById(prodLotId)).thenReturn(Optional.of(prodLot));

        List<InventoryLotDetail> lots = queryService.listLotsByItem(itemId);
        assertThat(lots).hasSize(2);
        assertThat(lots.get(0).lotNumber()).isEqualTo("LOT-EXT-100");
        assertThat(lots.get(0).hpId()).isNull();
        assertThat(lots.get(1).lotNumber()).isEqualTo("LOT-PRD-200");
        assertThat(lots.get(1).hpId()).isEqualTo(hpId);

        InventoryLotDetail extDetail = queryService.getLotById(externalLotId);
        assertThat(extDetail.lotNumber()).isEqualTo("LOT-EXT-100");
        assertThat(extDetail.hpId()).isNull();

        InventoryLotDetail prodDetail = queryService.getLotById(prodLotId);
        assertThat(prodDetail.lotNumber()).isEqualTo("LOT-PRD-200");
        assertThat(prodDetail.hpId()).isEqualTo(hpId);

        UUID nonExistent = UUID.randomUUID();
        when(inventoryLotRepository.findById(nonExistent)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queryService.getLotById(nonExistent))
                .isInstanceOf(InventoryLotNotFoundException.class);
    }

    // =========================================================================
    // MOVEMENT QUERIES
    // =========================================================================

    @Test
    @DisplayName("listMovements and getMovementById return enriched movement details")
    void movementQueriesWork() {
        UUID movId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID locId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        InventoryMovement movement = new InventoryMovement(
                movId,
                companyId,
                plantId,
                "MOV-20260921-001",
                InventoryMovementType.RECEIPT,
                MovementStatus.POSTED,
                "PO",
                UUID.randomUUID(),
                "Note",
                userId,
                now,
                now
        );
        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                itemId,
                null,
                null,
                locId,
                new BigDecimal("25.000"),
                now
        );

        when(inventoryMovementRepository.findByCompanyId(companyId)).thenReturn(List.of(movement));
        when(inventoryMovementRepository.findById(movId)).thenReturn(Optional.of(movement));
        when(inventoryMovementLineRepository.findByMovementIdOrderByLineNumberAsc(movId)).thenReturn(List.of(line));

        Item item = new Item(itemId, companyId, "ITEM-01", "Item", "Desc", ItemType.RAW_MATERIAL, "KG", false, null, true, now, now);
        StorageLocation loc = new StorageLocation(locId, UUID.randomUUID(), "LOC-01", "Loc", true, now, now);
        when(itemRepository.findAllById(any())).thenReturn(List.of(item));
        when(storageLocationRepository.findAllById(any())).thenReturn(List.of(loc));

        List<InventoryMovementDetail> list = queryService.listMovements(companyId, plantId, InventoryMovementType.RECEIPT, null, null);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).movementNumber()).isEqualTo("MOV-20260921-001");
        assertThat(list.get(0).lines()).hasSize(1);
        assertThat(list.get(0).lines().get(0).toLocationCode()).isEqualTo("LOC-01");

        InventoryMovementDetail single = queryService.getMovementById(movId);
        assertThat(single.movementNumber()).isEqualTo("MOV-20260921-001");

        UUID nonExistent = UUID.randomUUID();
        when(inventoryMovementRepository.findById(nonExistent)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queryService.getMovementById(nonExistent))
                .isInstanceOf(NoSuchElementException.class);
    }
}
