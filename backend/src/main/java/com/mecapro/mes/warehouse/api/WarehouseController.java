package com.mecapro.mes.warehouse.api;

import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.warehouse.api.dto.AdjustmentRequest;
import com.mecapro.mes.warehouse.api.dto.CreateItemRequest;
import com.mecapro.mes.warehouse.api.dto.CreateStorageLocationRequest;
import com.mecapro.mes.warehouse.api.dto.CreateWarehouseRequest;
import com.mecapro.mes.warehouse.api.dto.InventoryMovementResponse;
import com.mecapro.mes.warehouse.api.dto.IssueRequest;
import com.mecapro.mes.warehouse.api.dto.ItemResponse;
import com.mecapro.mes.warehouse.api.dto.LotResponse;
import com.mecapro.mes.warehouse.api.dto.PendingProductionReleaseResponse;
import com.mecapro.mes.warehouse.api.dto.ProductionConsumptionRequest;
import com.mecapro.mes.warehouse.api.dto.ProductionReceiptRequest;
import com.mecapro.mes.warehouse.api.dto.ReceiptRequest;
import com.mecapro.mes.warehouse.api.dto.StockBalanceResponse;
import com.mecapro.mes.warehouse.api.dto.StorageLocationResponse;
import com.mecapro.mes.warehouse.api.dto.TransferRequest;
import com.mecapro.mes.warehouse.api.dto.UpdateItemRequest;
import com.mecapro.mes.warehouse.api.dto.WarehouseResponse;
import com.mecapro.mes.warehouse.application.WarehouseAuthorizationService;
import com.mecapro.mes.warehouse.application.WarehouseMasterDataService;
import com.mecapro.mes.warehouse.application.WarehouseQueryService;
import com.mecapro.mes.warehouse.application.WarehouseService;
import com.mecapro.mes.warehouse.application.command.AdjustmentCommand;
import com.mecapro.mes.warehouse.application.command.CreateItemCommand;
import com.mecapro.mes.warehouse.application.command.CreateStorageLocationCommand;
import com.mecapro.mes.warehouse.application.command.CreateWarehouseCommand;
import com.mecapro.mes.warehouse.application.command.IssueCommand;
import com.mecapro.mes.warehouse.application.command.ProductionConsumptionCommand;
import com.mecapro.mes.warehouse.application.command.ProductionReceiptCommand;
import com.mecapro.mes.warehouse.application.command.ReceiptCommand;
import com.mecapro.mes.warehouse.application.command.TransferCommand;
import com.mecapro.mes.warehouse.application.command.UpdateItemCommand;
import com.mecapro.mes.warehouse.application.dto.InventoryLotDetail;
import com.mecapro.mes.warehouse.application.dto.InventoryMovementDetail;
import com.mecapro.mes.warehouse.application.dto.ItemDetail;
import com.mecapro.mes.warehouse.application.dto.StockBalanceDetail;
import com.mecapro.mes.warehouse.application.dto.StorageLocationDetail;
import com.mecapro.mes.warehouse.application.dto.WarehouseDetail;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.exception.InvalidWarehouseContextException;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/warehouse")
public class WarehouseController {

    private final WarehouseService warehouseService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseMasterDataService masterDataService;
    private final WarehouseAuthorizationService authorizationService;
    private final WarehouseRepository warehouseRepository;
    private final PlantRepository plantRepository;
    private final ItemRepository itemRepository;

    public WarehouseController(
            WarehouseService warehouseService,
            WarehouseQueryService warehouseQueryService,
            WarehouseMasterDataService masterDataService,
            WarehouseAuthorizationService authorizationService,
            WarehouseRepository warehouseRepository,
            PlantRepository plantRepository,
            ItemRepository itemRepository
    ) {
        this.warehouseService = Objects.requireNonNull(warehouseService, "warehouseService must not be null");
        this.warehouseQueryService = Objects.requireNonNull(warehouseQueryService, "warehouseQueryService must not be null");
        this.masterDataService = Objects.requireNonNull(masterDataService, "masterDataService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
    }

    // ==========================================
    // ITEM READ ENDPOINTS
    // ==========================================

    @GetMapping("/items")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<ItemResponse>> listItems(
            @RequestParam(name = "itemType", required = false) ItemType itemType,
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "search", required = false) String search,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");
        UUID companyId = authorizationService.getAuthorizedCompanyId(auth);
        List<ItemResponse> items = warehouseQueryService.listItems(companyId, itemType, active, search).stream()
                .map(ItemResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/items/{id}")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<ItemResponse> getItemById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeItem(auth, id, "ALMACEN_VER");
        return ResponseEntity.ok(ItemResponse.from(warehouseQueryService.getItemById(id)));
    }

    // ==========================================
    // WAREHOUSE READ ENDPOINTS
    // ==========================================

    @GetMapping("/warehouses")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<WarehouseResponse>> listWarehouses(
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "active", required = false) Boolean active,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");
        if (plantId != null) {
            authorizationService.authorizePlant(auth, plantId, "ALMACEN_VER");
            List<WarehouseResponse> list = warehouseQueryService.listWarehouses(plantId, active).stream()
                    .map(WarehouseResponse::from)
                    .toList();
            return ResponseEntity.ok(list);
        }
        Set<UUID> allowedPlants = authorizationService.getAllowedPlantIds(auth);
        List<WarehouseResponse> list = warehouseQueryService.listWarehousesForPlants(allowedPlants, active).stream()
                .map(WarehouseResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/warehouses/{id}")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<WarehouseResponse> getWarehouseById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeWarehouse(auth, id, "ALMACEN_VER");
        return ResponseEntity.ok(WarehouseResponse.from(warehouseQueryService.getWarehouseById(id)));
    }

    // ==========================================
    // STORAGE LOCATION READ ENDPOINTS
    // ==========================================

    @GetMapping("/locations")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<StorageLocationResponse>> listLocations(
            @RequestParam(name = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "active", required = false) Boolean active,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");
        if (warehouseId != null) {
            authorizationService.authorizeWarehouse(auth, warehouseId, "ALMACEN_VER");
            List<StorageLocationResponse> list = warehouseQueryService.listLocations(warehouseId, active).stream()
                    .map(StorageLocationResponse::from)
                    .toList();
            return ResponseEntity.ok(list);
        }

        Set<UUID> targetPlants;
        if (plantId != null) {
            authorizationService.authorizePlant(auth, plantId, "ALMACEN_VER");
            targetPlants = Set.of(plantId);
        } else {
            targetPlants = authorizationService.getAllowedPlantIds(auth);
        }

        List<WarehouseDetail> whs = warehouseQueryService.listWarehousesForPlants(targetPlants, active);
        List<StorageLocationResponse> results = new ArrayList<>();
        for (WarehouseDetail wh : whs) {
            results.addAll(warehouseQueryService.listLocations(wh.id(), active).stream()
                    .map(StorageLocationResponse::from)
                    .toList());
        }
        return ResponseEntity.ok(results);
    }

    @GetMapping("/locations/{id}")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<StorageLocationResponse> getLocationById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeLocation(auth, id, "ALMACEN_VER");
        return ResponseEntity.ok(StorageLocationResponse.from(warehouseQueryService.getLocationById(id)));
    }

    // ==========================================
    // STOCK READ ENDPOINTS
    // ==========================================

    @GetMapping("/stock")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<StockBalanceResponse>> listStock(
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(name = "locationId", required = false) UUID locationId,
            @RequestParam(name = "itemId", required = false) UUID itemId,
            @RequestParam(name = "lotId", required = false) UUID lotId,
            @RequestParam(name = "lowStock", required = false) Boolean lowStock,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");

        if (plantId != null) {
            authorizationService.authorizePlant(auth, plantId, "ALMACEN_VER");
        }
        if (warehouseId != null) {
            authorizationService.authorizeWarehouse(auth, warehouseId, "ALMACEN_VER");
        }
        if (locationId != null) {
            authorizationService.authorizeLocation(auth, locationId, "ALMACEN_VER");
        }
        if (itemId != null) {
            authorizationService.authorizeItem(auth, itemId, "ALMACEN_VER");
        }
        if (lotId != null) {
            authorizationService.authorizeLot(auth, lotId, "ALMACEN_VER");
        }

        Set<UUID> allowedPlants = authorizationService.getAllowedPlantIds(auth);
        List<StockBalanceDetail> rawBalances;
        if (plantId != null) {
            rawBalances = warehouseQueryService.listStockBalances(plantId, warehouseId, locationId, itemId, lotId, lowStock);
        } else {
            rawBalances = new ArrayList<>();
            for (UUID pid : allowedPlants) {
                rawBalances.addAll(warehouseQueryService.listStockBalances(pid, warehouseId, locationId, itemId, lotId, lowStock));
            }
        }

        List<StockBalanceResponse> responses = rawBalances.stream()
                .map(StockBalanceResponse::from)
                .toList();

        return ResponseEntity.ok(responses);
    }

    // ==========================================
    // LOT READ ENDPOINTS
    // ==========================================

    @GetMapping("/lots")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<LotResponse>> listLots(
            @RequestParam(name = "itemId", required = false) UUID itemId,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");
        UUID companyId = authorizationService.getAuthorizedCompanyId(auth);
        if (itemId != null) {
            authorizationService.authorizeItem(auth, itemId, "ALMACEN_VER");
        }

        List<InventoryLotDetail> lots = warehouseQueryService.listLots(companyId, itemId);
        Set<UUID> itemIds = lots.stream().map(InventoryLotDetail::itemId).collect(Collectors.toSet());
        Map<UUID, String> itemCodeMap = itemIds.isEmpty() ? Map.of() :
                itemRepository.findAllById(itemIds).stream().collect(Collectors.toMap(Item::getId, Item::getCode));

        List<LotResponse> responses = lots.stream()
                .map(l -> LotResponse.from(l, itemCodeMap.get(l.itemId())))
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/lots/{id}")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<LotResponse> getLotById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeLot(auth, id, "ALMACEN_VER");
        InventoryLotDetail lot = warehouseQueryService.getLotById(id);
        Item item = itemRepository.findById(lot.itemId()).orElse(null);
        return ResponseEntity.ok(LotResponse.from(lot, item != null ? item.getCode() : null));
    }

    // ==========================================
    // MOVEMENT READ ENDPOINTS
    // ==========================================

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<List<InventoryMovementResponse>> listMovements(
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "movementType", required = false) InventoryMovementType movementType,
            @RequestParam(name = "from", required = false) Instant from,
            @RequestParam(name = "to", required = false) Instant to,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_VER");
        UUID companyId = authorizationService.getAuthorizedCompanyId(auth);

        if (plantId != null) {
            authorizationService.authorizePlant(auth, plantId, "ALMACEN_VER");
            List<InventoryMovementResponse> list = warehouseQueryService.listMovements(companyId, plantId, movementType, from, to)
                    .stream().map(InventoryMovementResponse::from).toList();
            return ResponseEntity.ok(list);
        }

        Set<UUID> allowedPlants = authorizationService.getAllowedPlantIds(auth);
        List<InventoryMovementResponse> list = warehouseQueryService.listMovements(companyId, null, movementType, from, to)
                .stream()
                .filter(m -> allowedPlants.contains(m.plantId()))
                .map(InventoryMovementResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/movements/{id}")
    @PreAuthorize("hasAuthority('ALMACEN_VER')")
    public ResponseEntity<InventoryMovementResponse> getMovementById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeMovement(auth, id, "ALMACEN_VER");
        return ResponseEntity.ok(InventoryMovementResponse.from(warehouseQueryService.getMovementById(id)));
    }

    // ==========================================
    // PRODUCTION RELEASE READ ENDPOINTS
    // ==========================================

    @GetMapping("/production-releases/pending")
    @PreAuthorize("hasAuthority('ALMACEN_RECIBIR')")
    public ResponseEntity<List<PendingProductionReleaseResponse>> listPendingProductionReleases(
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ALMACEN_RECIBIR");
        Set<UUID> allowedPlants = authorizationService.getAllowedPlantIds(auth);
        List<PendingProductionReleaseResponse> list = warehouseQueryService.listPendingProductionReleases(allowedPlants);
        return ResponseEntity.ok(list);
    }

    // ==========================================
    // MASTER DATA MUTATIONS
    // ==========================================

    @PostMapping("/items")
    @PreAuthorize("hasAuthority('ITEM_GESTIONAR')")
    public ResponseEntity<ItemResponse> createItem(
            @Valid @RequestBody CreateItemRequest req,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "ITEM_GESTIONAR");
        UUID companyId = authorizationService.getAuthorizedCompanyId(auth);

        CreateItemCommand cmd = new CreateItemCommand(
                companyId,
                req.code(),
                req.name(),
                req.description(),
                req.itemType(),
                req.unitOfMeasure(),
                req.lotTracked(),
                req.minStock(),
                req.active()
        );

        ItemDetail created = masterDataService.createItem(cmd);
        return ResponseEntity.created(URI.create("/api/v1/warehouse/items/" + created.id()))
                .body(ItemResponse.from(created));
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("hasAuthority('ITEM_GESTIONAR')")
    public ResponseEntity<ItemResponse> updateItem(
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateItemRequest req,
            Authentication auth
    ) {
        Item item = authorizationService.authorizeItem(auth, id, "ITEM_GESTIONAR");

        UpdateItemCommand cmd = new UpdateItemCommand(
                id,
                item.getCompanyId(),
                req.code(),
                req.name(),
                req.description(),
                req.itemType(),
                req.unitOfMeasure(),
                req.lotTracked(),
                req.minStock(),
                req.active()
        );

        ItemDetail updated = masterDataService.updateItem(cmd);
        return ResponseEntity.ok(ItemResponse.from(updated));
    }

    @PostMapping("/warehouses")
    @PreAuthorize("hasAuthority('ALMACEN_GESTIONAR')")
    public ResponseEntity<WarehouseResponse> createWarehouse(
            @Valid @RequestBody CreateWarehouseRequest req,
            Authentication auth
    ) {
        authorizationService.authorizePlant(auth, req.plantId(), "ALMACEN_GESTIONAR");

        CreateWarehouseCommand cmd = new CreateWarehouseCommand(
                req.plantId(),
                req.code(),
                req.name(),
                req.warehouseType(),
                req.active()
        );

        WarehouseDetail created = masterDataService.createWarehouse(cmd);
        return ResponseEntity.created(URI.create("/api/v1/warehouse/warehouses/" + created.id()))
                .body(WarehouseResponse.from(created));
    }

    @PostMapping("/locations")
    @PreAuthorize("hasAuthority('ALMACEN_GESTIONAR')")
    public ResponseEntity<StorageLocationResponse> createLocation(
            @Valid @RequestBody CreateStorageLocationRequest req,
            Authentication auth
    ) {
        authorizationService.authorizeWarehouse(auth, req.warehouseId(), "ALMACEN_GESTIONAR");

        CreateStorageLocationCommand cmd = new CreateStorageLocationCommand(
                req.warehouseId(),
                req.code(),
                req.name(),
                req.active()
        );

        StorageLocationDetail created = masterDataService.createLocation(cmd);
        return ResponseEntity.created(URI.create("/api/v1/warehouse/locations/" + created.id()))
                .body(StorageLocationResponse.from(created));
    }

    // ==========================================
    // MOVEMENT MUTATIONS
    // ==========================================

    @PostMapping("/movements/receipts")
    @PreAuthorize("hasAuthority('ALMACEN_RECIBIR')")
    public ResponseEntity<InventoryMovementResponse> receiveMaterials(
            @Valid @RequestBody ReceiptRequest req,
            Authentication auth
    ) {
        StorageLocation loc = authorizationService.authorizeLocation(auth, req.destinationLocationId(), "ALMACEN_RECIBIR");
        Item item = authorizationService.authorizeItem(auth, req.itemId(), "ALMACEN_RECIBIR");

        Warehouse wh = warehouseRepository.findById(loc.getWarehouseId()).orElseThrow();
        Plant plant = plantRepository.findById(wh.getPlantId()).orElseThrow();
        if (!plant.getCompany().getId().equals(item.getCompanyId())) {
            throw new InvalidWarehouseContextException("Item and location belong to different companies");
        }

        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        ReceiptCommand cmd = new ReceiptCommand(
                item.getCompanyId(),
                plant.getId(),
                req.destinationLocationId(),
                req.itemId(),
                req.quantity(),
                req.supplierLot(),
                null,
                null,
                req.notes(),
                actorId
        );

        var movement = warehouseService.receiveMaterials(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }

    @PostMapping("/movements/issues")
    @PreAuthorize("hasAuthority('ALMACEN_DESPACHAR')")
    public ResponseEntity<InventoryMovementResponse> issueStock(
            @Valid @RequestBody IssueRequest req,
            Authentication auth
    ) {
        StorageLocation loc = authorizationService.authorizeLocation(auth, req.sourceLocationId(), "ALMACEN_DESPACHAR");
        Item item = authorizationService.authorizeItem(auth, req.itemId(), "ALMACEN_DESPACHAR");

        Warehouse wh = warehouseRepository.findById(loc.getWarehouseId()).orElseThrow();
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        IssueCommand cmd = new IssueCommand(
                item.getCompanyId(),
                wh.getPlantId(),
                req.sourceLocationId(),
                req.itemId(),
                req.quantity(),
                req.lotId(),
                null,
                null,
                req.notes(),
                actorId
        );

        var movement = warehouseService.issueMaterials(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }

    @PostMapping("/movements/transfers")
    @PreAuthorize("hasAuthority('ALMACEN_TRANSFERIR')")
    public ResponseEntity<InventoryMovementResponse> transferStock(
            @Valid @RequestBody TransferRequest req,
            Authentication auth
    ) {
        StorageLocation fromLoc = authorizationService.authorizeLocation(auth, req.fromLocationId(), "ALMACEN_TRANSFERIR");
        StorageLocation toLoc = authorizationService.authorizeLocation(auth, req.toLocationId(), "ALMACEN_TRANSFERIR");
        Item item = authorizationService.authorizeItem(auth, req.itemId(), "ALMACEN_TRANSFERIR");

        Warehouse whFrom = warehouseRepository.findById(fromLoc.getWarehouseId()).orElseThrow();
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        TransferCommand cmd = new TransferCommand(
                item.getCompanyId(),
                whFrom.getPlantId(),
                req.fromLocationId(),
                req.toLocationId(),
                req.itemId(),
                req.quantity(),
                req.lotId(),
                null,
                null,
                req.notes(),
                actorId
        );

        var movement = warehouseService.transferStock(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }

    @PostMapping("/movements/adjustments")
    @PreAuthorize("hasAuthority('ALMACEN_AJUSTAR')")
    public ResponseEntity<InventoryMovementResponse> adjustStock(
            @Valid @RequestBody AdjustmentRequest req,
            Authentication auth
    ) {
        StorageLocation loc = authorizationService.authorizeLocation(auth, req.locationId(), "ALMACEN_AJUSTAR");
        Item item = authorizationService.authorizeItem(auth, req.itemId(), "ALMACEN_AJUSTAR");

        Warehouse wh = warehouseRepository.findById(loc.getWarehouseId()).orElseThrow();
        InventoryMovementType type = InventoryMovementType.valueOf(req.adjustmentType());
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        AdjustmentCommand cmd = new AdjustmentCommand(
                item.getCompanyId(),
                wh.getPlantId(),
                req.locationId(),
                req.itemId(),
                req.quantity(),
                type,
                req.lotId(),
                req.reason(),
                null,
                null,
                actorId
        );

        var movement = warehouseService.adjustStock(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }

    @PostMapping("/movements/production-receipts")
    @PreAuthorize("hasAuthority('ALMACEN_RECIBIR')")
    public ResponseEntity<InventoryMovementResponse> receiveProduction(
            @Valid @RequestBody ProductionReceiptRequest req,
            Authentication auth
    ) {
        authorizationService.authorizeLocation(auth, req.destinationLocationId(), "ALMACEN_RECIBIR");
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        ProductionReceiptCommand cmd = new ProductionReceiptCommand(
                req.qualityReleaseId(),
                req.destinationLocationId(),
                req.notes(),
                actorId
        );

        var movement = warehouseService.receiveProduction(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }

    @PostMapping("/movements/production-consumptions")
    @PreAuthorize("hasAuthority('ALMACEN_DESPACHAR')")
    public ResponseEntity<InventoryMovementResponse> consumeForProduction(
            @Valid @RequestBody ProductionConsumptionRequest req,
            Authentication auth
    ) {
        authorizationService.authorizeLocation(auth, req.sourceLocationId(), "ALMACEN_DESPACHAR");
        Item item = authorizationService.authorizeItem(auth, req.itemId(), "ALMACEN_DESPACHAR");
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        ProductionConsumptionCommand cmd = new ProductionConsumptionCommand(
                req.hpId(),
                req.sourceLocationId(),
                req.itemId(),
                req.quantity(),
                req.lotId(),
                req.notes(),
                actorId
        );

        var movement = warehouseService.consumeForProduction(cmd);
        var detail = warehouseQueryService.getMovementById(movement.getId());
        return ResponseEntity.created(URI.create("/api/v1/warehouse/movements/" + movement.getId()))
                .body(InventoryMovementResponse.from(detail));
    }
}
