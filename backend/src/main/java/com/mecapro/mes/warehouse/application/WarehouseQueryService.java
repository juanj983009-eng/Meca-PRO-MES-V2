package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.quality.domain.QualityRelease;
import com.mecapro.mes.quality.infrastructure.QualityReleaseRepository;
import com.mecapro.mes.warehouse.api.dto.PendingProductionReleaseResponse;
import com.mecapro.mes.warehouse.application.dto.InventoryLotDetail;
import com.mecapro.mes.warehouse.application.dto.InventoryMovementDetail;
import com.mecapro.mes.warehouse.application.dto.InventoryMovementLineDetail;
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
import com.mecapro.mes.warehouse.domain.StockBalance;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class WarehouseQueryService {

    private final ItemRepository itemRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryMovementLineRepository inventoryMovementLineRepository;
    private final QualityReleaseRepository qualityReleaseRepository;

    public WarehouseQueryService(
            ItemRepository itemRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository storageLocationRepository,
            StockBalanceRepository stockBalanceRepository,
            InventoryLotRepository inventoryLotRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryMovementLineRepository inventoryMovementLineRepository,
            QualityReleaseRepository qualityReleaseRepository
    ) {
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.storageLocationRepository = Objects.requireNonNull(storageLocationRepository, "storageLocationRepository must not be null");
        this.stockBalanceRepository = Objects.requireNonNull(stockBalanceRepository, "stockBalanceRepository must not be null");
        this.inventoryLotRepository = Objects.requireNonNull(inventoryLotRepository, "inventoryLotRepository must not be null");
        this.inventoryMovementRepository = Objects.requireNonNull(inventoryMovementRepository, "inventoryMovementRepository must not be null");
        this.inventoryMovementLineRepository = Objects.requireNonNull(inventoryMovementLineRepository, "inventoryMovementLineRepository must not be null");
        this.qualityReleaseRepository = Objects.requireNonNull(qualityReleaseRepository, "qualityReleaseRepository must not be null");
    }

    public List<ItemDetail> listItems(UUID companyId, ItemType itemType, Boolean active, String search) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        List<Item> items = itemRepository.findByCompanyId(companyId);

        return items.stream()
                .filter(i -> itemType == null || i.getItemType() == itemType)
                .filter(i -> active == null || i.isActive() == active)
                .filter(i -> search == null || search.isBlank() ||
                        i.getCode().toLowerCase().contains(search.trim().toLowerCase()) ||
                        i.getName().toLowerCase().contains(search.trim().toLowerCase()))
                .map(ItemDetail::fromEntity)
                .toList();
    }

    public ItemDetail getItemById(UUID itemId) {
        Objects.requireNonNull(itemId, "itemId must not be null");
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + itemId));
        return ItemDetail.fromEntity(item);
    }

    public List<WarehouseDetail> listWarehouses(UUID plantId, Boolean active) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        List<Warehouse> warehouses = warehouseRepository.findByPlantId(plantId);

        return warehouses.stream()
                .filter(w -> active == null || w.isActive() == active)
                .map(WarehouseDetail::fromEntity)
                .toList();
    }

    public List<WarehouseDetail> listWarehousesForPlants(Set<UUID> plantIds, Boolean active) {
        if (plantIds == null || plantIds.isEmpty()) {
            return List.of();
        }
        List<WarehouseDetail> results = new ArrayList<>();
        for (UUID pid : plantIds) {
            results.addAll(listWarehouses(pid, active));
        }
        return results;
    }

    public WarehouseDetail getWarehouseById(UUID warehouseId) {
        Objects.requireNonNull(warehouseId, "warehouseId must not be null");
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new WarehouseNotFoundException("Warehouse not found: " + warehouseId));
        return WarehouseDetail.fromEntity(warehouse);
    }

    public List<StorageLocationDetail> listLocations(UUID warehouseId, Boolean active) {
        Objects.requireNonNull(warehouseId, "warehouseId must not be null");
        List<StorageLocation> locations = storageLocationRepository.findByWarehouseId(warehouseId);

        return locations.stream()
                .filter(loc -> active == null || loc.isActive() == active)
                .map(StorageLocationDetail::fromEntity)
                .toList();
    }

    public StorageLocationDetail getLocationById(UUID locationId) {
        Objects.requireNonNull(locationId, "locationId must not be null");
        StorageLocation location = storageLocationRepository.findById(locationId)
                .orElseThrow(() -> new StorageLocationNotFoundException("Storage location not found: " + locationId));
        return StorageLocationDetail.fromEntity(location);
    }

    public List<StockBalanceDetail> listStockBalances(UUID plantId, UUID warehouseId, UUID itemId, Boolean lowStockOnly) {
        return listStockBalances(plantId, warehouseId, null, itemId, null, lowStockOnly);
    }

    public List<StockBalanceDetail> listStockBalances(
            UUID plantId,
            UUID warehouseId,
            UUID locationId,
            UUID itemId,
            UUID lotId,
            Boolean lowStockOnly
    ) {
        List<StockBalance> allBalances;
        if (itemId != null) {
            allBalances = stockBalanceRepository.findByItemId(itemId);
        } else {
            allBalances = stockBalanceRepository.findAll();
        }

        if (allBalances.isEmpty()) {
            return List.of();
        }

        // Cache lookups
        Map<UUID, StorageLocation> locationMap = storageLocationRepository.findAllById(
                allBalances.stream().map(StockBalance::getStorageLocationId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(StorageLocation::getId, l -> l));

        Map<UUID, Warehouse> warehouseMap = warehouseRepository.findAllById(
                locationMap.values().stream().map(StorageLocation::getWarehouseId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Warehouse::getId, w -> w));

        Map<UUID, Item> itemMap = itemRepository.findAllById(
                allBalances.stream().map(StockBalance::getItemId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Item::getId, i -> i));

        Set<UUID> lotIds = allBalances.stream()
                .map(StockBalance::getLotId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, InventoryLot> lotMap = lotIds.isEmpty() ? Map.of() :
                inventoryLotRepository.findAllById(lotIds).stream()
                        .collect(Collectors.toMap(InventoryLot::getId, l -> l));

        // Group total item quantities for lowStock filtering
        Map<UUID, BigDecimal> itemTotalQuantities = new HashMap<>();
        for (StockBalance b : allBalances) {
            itemTotalQuantities.merge(b.getItemId(), b.getQuantity(), BigDecimal::add);
        }

        List<StockBalanceDetail> results = new ArrayList<>();
        for (StockBalance b : allBalances) {
            if (locationId != null && !b.getStorageLocationId().equals(locationId)) {
                continue;
            }
            if (lotId != null && !Objects.equals(b.getLotId(), lotId)) {
                continue;
            }

            StorageLocation loc = locationMap.get(b.getStorageLocationId());
            if (loc == null) continue;

            Warehouse wh = warehouseMap.get(loc.getWarehouseId());
            if (wh == null) continue;

            if (plantId != null && !wh.getPlantId().equals(plantId)) {
                continue;
            }
            if (warehouseId != null && !wh.getId().equals(warehouseId)) {
                continue;
            }

            Item item = itemMap.get(b.getItemId());
            if (item == null) continue;

            BigDecimal totalQty = itemTotalQuantities.getOrDefault(item.getId(), BigDecimal.ZERO);
            boolean isLowStock = item.getMinStock() != null && totalQty.compareTo(item.getMinStock()) < 0;

            if (Boolean.TRUE.equals(lowStockOnly) && !isLowStock) {
                continue;
            }

            InventoryLot lot = b.getLotId() != null ? lotMap.get(b.getLotId()) : null;

            results.add(new StockBalanceDetail(
                    b.getId(),
                    item.getId(),
                    item.getCode(),
                    item.getName(),
                    loc.getId(),
                    loc.getCode(),
                    wh.getId(),
                    wh.getCode(),
                    lot != null ? lot.getId() : null,
                    lot != null ? lot.getLotNumber() : null,
                    b.getQuantity(),
                    b.getQuantity(), // availableQty == quantity in Phase 8
                    isLowStock
            ));
        }

        return results;
    }

    public ItemStockSummary getItemStockSummary(UUID companyId, UUID itemId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");

        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + itemId));
        if (!item.getCompanyId().equals(companyId)) {
            throw new ItemNotFoundException("Item " + itemId + " not found in company " + companyId);
        }

        List<StockBalance> balances = stockBalanceRepository.findByItemId(itemId);
        BigDecimal totalQty = balances.stream()
                .map(StockBalance::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean isLowStock = item.getMinStock() != null && totalQty.compareTo(item.getMinStock()) < 0;

        return new ItemStockSummary(
                item.getId(),
                item.getCode(),
                item.getName(),
                item.getUnitOfMeasure(),
                totalQty,
                item.getMinStock(),
                isLowStock,
                balances.size()
        );
    }

    public List<ItemStockSummary> listLowStockItems(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        List<Item> items = itemRepository.findByCompanyId(companyId);

        List<ItemStockSummary> lowStockSummaries = new ArrayList<>();
        for (Item item : items) {
            if (item.getMinStock() == null) {
                continue;
            }
            List<StockBalance> balances = stockBalanceRepository.findByItemId(item.getId());
            BigDecimal totalQty = balances.stream()
                    .map(StockBalance::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (totalQty.compareTo(item.getMinStock()) < 0) {
                lowStockSummaries.add(new ItemStockSummary(
                        item.getId(),
                        item.getCode(),
                        item.getName(),
                        item.getUnitOfMeasure(),
                        totalQty,
                        item.getMinStock(),
                        true,
                        balances.size()
                ));
            }
        }
        return lowStockSummaries;
    }

    public List<InventoryLotDetail> listLots(UUID companyId, UUID itemId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        if (itemId != null) {
            Item item = itemRepository.findById(itemId)
                    .orElseThrow(() -> new ItemNotFoundException("Item not found: " + itemId));
            if (!item.getCompanyId().equals(companyId)) {
                throw new ItemNotFoundException("Item " + itemId + " not found in company " + companyId);
            }
            return listLotsByItem(itemId);
        }
        List<Item> companyItems = itemRepository.findByCompanyId(companyId);
        List<InventoryLotDetail> results = new ArrayList<>();
        for (Item item : companyItems) {
            results.addAll(listLotsByItem(item.getId()));
        }
        return results;
    }

    public List<InventoryLotDetail> listLotsByItem(UUID itemId) {
        Objects.requireNonNull(itemId, "itemId must not be null");
        return inventoryLotRepository.findByItemId(itemId).stream()
                .map(InventoryLotDetail::fromEntity)
                .toList();
    }

    public InventoryLotDetail getLotById(UUID lotId) {
        Objects.requireNonNull(lotId, "lotId must not be null");
        InventoryLot lot = inventoryLotRepository.findById(lotId)
                .orElseThrow(() -> new InventoryLotNotFoundException("Inventory lot not found: " + lotId));
        return InventoryLotDetail.fromEntity(lot);
    }

    public List<InventoryMovementDetail> listMovements(
            UUID companyId,
            UUID plantId,
            InventoryMovementType movementType,
            Instant fromDate,
            Instant toDate
    ) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        List<InventoryMovement> movements = inventoryMovementRepository.findByCompanyId(companyId);

        return movements.stream()
                .filter(m -> plantId == null || m.getPlantId().equals(plantId))
                .filter(m -> movementType == null || m.getMovementType() == movementType)
                .filter(m -> fromDate == null || !m.getOccurredAt().isBefore(fromDate))
                .filter(m -> toDate == null || !m.getOccurredAt().isAfter(toDate))
                .map(this::enrichMovementDetail)
                .toList();
    }

    public InventoryMovementDetail getMovementById(UUID movementId) {
        Objects.requireNonNull(movementId, "movementId must not be null");
        InventoryMovement movement = inventoryMovementRepository.findById(movementId)
                .orElseThrow(() -> new NoSuchElementException("Inventory movement not found: " + movementId));
        return enrichMovementDetail(movement);
    }

    private InventoryMovementDetail enrichMovementDetail(InventoryMovement m) {
        List<InventoryMovementLine> lines = inventoryMovementLineRepository.findByMovementIdOrderByLineNumberAsc(m.getId());

        Set<UUID> itemIds = lines.stream().map(InventoryMovementLine::getItemId).collect(Collectors.toSet());
        Map<UUID, Item> itemMap = itemIds.isEmpty() ? Map.of() :
                itemRepository.findAllById(itemIds).stream().collect(Collectors.toMap(Item::getId, i -> i));

        Set<UUID> lotIds = lines.stream().map(InventoryMovementLine::getLotId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, InventoryLot> lotMap = lotIds.isEmpty() ? Map.of() :
                inventoryLotRepository.findAllById(lotIds).stream().collect(Collectors.toMap(InventoryLot::getId, l -> l));

        Set<UUID> locationIds = lines.stream()
                .flatMap(l -> List.of(l.getFromLocationId() != null ? l.getFromLocationId() : l.getId(),
                        l.getToLocationId() != null ? l.getToLocationId() : l.getId()).stream())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, StorageLocation> locationMap = locationIds.isEmpty() ? Map.of() :
                storageLocationRepository.findAllById(locationIds).stream().collect(Collectors.toMap(StorageLocation::getId, l -> l));

        List<InventoryMovementLineDetail> lineDetails = lines.stream().map(l -> {
            Item item = itemMap.get(l.getItemId());
            InventoryLot lot = l.getLotId() != null ? lotMap.get(l.getLotId()) : null;
            StorageLocation fromLoc = l.getFromLocationId() != null ? locationMap.get(l.getFromLocationId()) : null;
            StorageLocation toLoc = l.getToLocationId() != null ? locationMap.get(l.getToLocationId()) : null;

            return new InventoryMovementLineDetail(
                    l.getId(),
                    l.getMovementId(),
                    l.getLineNumber(),
                    l.getItemId(),
                    item != null ? item.getCode() : null,
                    item != null ? item.getName() : null,
                    l.getLotId(),
                    lot != null ? lot.getLotNumber() : null,
                    l.getFromLocationId(),
                    fromLoc != null ? fromLoc.getCode() : null,
                    l.getToLocationId(),
                    toLoc != null ? toLoc.getCode() : null,
                    l.getQuantity(),
                    l.getCreatedAt()
            );
        }).toList();

        return new InventoryMovementDetail(
                m.getId(),
                m.getCompanyId(),
                m.getPlantId(),
                m.getMovementNumber(),
                m.getMovementType(),
                m.getStatus(),
                m.getReferenceType(),
                m.getReferenceId(),
                m.getReason(),
                m.getPerformedByUserId(),
                m.getOccurredAt(),
                m.getCreatedAt(),
                lineDetails
        );
    }

    public List<PendingProductionReleaseResponse> listPendingProductionReleases(Set<UUID> plantIds) {
        if (plantIds == null || plantIds.isEmpty()) {
            return List.of();
        }

        List<QualityRelease> candidates = qualityReleaseRepository.findAllWithWorkOrderAndPlantByPlantIds(plantIds);
        if (candidates.isEmpty()) {
            return List.of();
        }

        Set<UUID> candidateIds = candidates.stream().map(QualityRelease::getId).collect(Collectors.toSet());
        Set<UUID> receivedIds = inventoryMovementRepository.findReceivedReferenceIds(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", candidateIds
        );

        List<QualityRelease> pendingReleases = candidates.stream()
                .filter(r -> !receivedIds.contains(r.getId()))
                .filter(r -> r.getHp().getWorkOrder().getItemId() != null)
                .toList();

        if (pendingReleases.isEmpty()) {
            return List.of();
        }

        Set<UUID> itemIds = pendingReleases.stream()
                .map(r -> r.getHp().getWorkOrder().getItemId())
                .collect(Collectors.toSet());

        Map<UUID, Item> itemMap = itemRepository.findAllById(itemIds).stream()
                .collect(Collectors.toMap(Item::getId, Function.identity()));

        List<PendingProductionReleaseResponse> result = new ArrayList<>();
        for (QualityRelease release : pendingReleases) {
            Hp hp = release.getHp();
            WorkOrder wo = hp.getWorkOrder();
            Plant plant = wo.getPlant();
            Item item = itemMap.get(wo.getItemId());
            if (item == null) {
                continue;
            }

            result.add(new PendingProductionReleaseResponse(
                    release.getId(),
                    release.getReleasedQty(),
                    release.getReleasedAt(),
                    hp.getId(),
                    hp.getCode(),
                    wo.getId(),
                    wo.getCode(),
                    item.getId(),
                    item.getCode(),
                    item.getName(),
                    item.getUnitOfMeasure(),
                    plant.getId(),
                    plant.getCode(),
                    plant.getName()
            ));
        }
        return result;
    }
}
