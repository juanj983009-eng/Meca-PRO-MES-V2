package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.warehouse.domain.InventoryLot;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.exception.InventoryLotNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.ItemNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.StorageLocationNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.WarehouseNotFoundException;
import com.mecapro.mes.warehouse.infrastructure.InventoryLotRepository;
import com.mecapro.mes.warehouse.infrastructure.InventoryMovementRepository;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class WarehouseAuthorizationService {

    private final PolicyService policyService;
    private final PlantRepository plantRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final ItemRepository itemRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final InventoryMovementRepository inventoryMovementRepository;

    public WarehouseAuthorizationService(
            PolicyService policyService,
            PlantRepository plantRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository storageLocationRepository,
            ItemRepository itemRepository,
            InventoryLotRepository inventoryLotRepository,
            InventoryMovementRepository inventoryMovementRepository
    ) {
        this.policyService = Objects.requireNonNull(policyService, "policyService must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.storageLocationRepository = Objects.requireNonNull(storageLocationRepository, "storageLocationRepository must not be null");
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.inventoryLotRepository = Objects.requireNonNull(inventoryLotRepository, "inventoryLotRepository must not be null");
        this.inventoryMovementRepository = Objects.requireNonNull(inventoryMovementRepository, "inventoryMovementRepository must not be null");
    }

    public UUID getAuthenticatedUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails.getId();
        }
        throw new AccessDeniedException("User is not authenticated");
    }

    public void ensureWarehouseScope(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("User is not authenticated");
        }
        if (auth.getPrincipal() instanceof AppUserDetails userDetails) {
            boolean hasValidScope = userDetails.getScopes().stream()
                    .anyMatch(s -> s.scopeType() == ScopeType.COMPANY || s.scopeType() == ScopeType.PLANT);
            if (!hasValidScope) {
                throw new AccessDeniedException("Access denied: AREA scope is insufficient for warehouse operations; Warehouse is Plant-owned");
            }
        } else {
            throw new AccessDeniedException("Invalid authentication principal");
        }
    }

    public void checkPermission(Authentication auth, String permissionCode) {
        ensureWarehouseScope(auth);
        if (!policyService.hasPermission(auth, permissionCode)) {
            throw new AccessDeniedException("Access denied: missing permission " + permissionCode);
        }
    }

    public UUID getAuthorizedCompanyId(Authentication auth) {
        ensureWarehouseScope(auth);
        AppUserDetails userDetails = (AppUserDetails) auth.getPrincipal();
        for (UserScopeDto scope : userDetails.getScopes()) {
            if (scope.scopeType() == ScopeType.COMPANY && scope.companyId() != null) {
                return scope.companyId();
            }
            if (scope.scopeType() == ScopeType.PLANT && scope.plantId() != null) {
                return plantRepository.findById(scope.plantId())
                        .map(p -> p.getCompany().getId())
                        .orElseThrow(() -> new AccessDeniedException("Authorized plant has no valid company"));
            }
        }
        throw new AccessDeniedException("No authorized company found for user");
    }

    public Plant authorizePlant(Authentication auth, UUID plantId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new WarehouseNotFoundException("Plant not found: " + plantId));
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
        return plant;
    }

    public Warehouse authorizeWarehouse(Authentication auth, UUID warehouseId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new WarehouseNotFoundException("Warehouse not found: " + warehouseId));
        if (!policyService.isPlantInScope(auth, warehouse.getPlantId())) {
            throw new AccessDeniedException("Access denied: warehouse " + warehouseId + " is out of user plant scope");
        }
        return warehouse;
    }

    public StorageLocation authorizeLocation(Authentication auth, UUID locationId, String permissionCode) {
        checkPermission(auth, permissionCode);
        StorageLocation location = storageLocationRepository.findById(locationId)
                .orElseThrow(() -> new StorageLocationNotFoundException("Storage location not found: " + locationId));
        Warehouse warehouse = warehouseRepository.findById(location.getWarehouseId())
                .orElseThrow(() -> new WarehouseNotFoundException("Warehouse not found: " + location.getWarehouseId()));
        if (!policyService.isPlantInScope(auth, warehouse.getPlantId())) {
            throw new AccessDeniedException("Access denied: location " + locationId + " is out of user plant scope");
        }
        return location;
    }

    public Item authorizeItem(Authentication auth, UUID itemId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + itemId));
        if (!policyService.isCompanyInScope(auth, item.getCompanyId())) {
            throw new AccessDeniedException("Access denied: item " + itemId + " is out of user company scope");
        }
        return item;
    }

    public InventoryLot authorizeLot(Authentication auth, UUID lotId, String permissionCode) {
        checkPermission(auth, permissionCode);
        InventoryLot lot = inventoryLotRepository.findById(lotId)
                .orElseThrow(() -> new InventoryLotNotFoundException("Inventory lot not found: " + lotId));
        Item item = itemRepository.findById(lot.getItemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + lot.getItemId()));
        if (!policyService.isCompanyInScope(auth, item.getCompanyId())) {
            throw new AccessDeniedException("Access denied: lot " + lotId + " is out of user company scope");
        }
        return lot;
    }

    public InventoryMovement authorizeMovement(Authentication auth, UUID movementId, String permissionCode) {
        checkPermission(auth, permissionCode);
        InventoryMovement movement = inventoryMovementRepository.findById(movementId)
                .orElseThrow(() -> new NoSuchElementException("Inventory movement not found: " + movementId));
        if (!policyService.isPlantInScope(auth, movement.getPlantId())) {
            throw new AccessDeniedException("Access denied: movement " + movementId + " is out of user plant scope");
        }
        return movement;
    }

    public Set<UUID> getAllowedPlantIds(Authentication auth) {
        ensureWarehouseScope(auth);
        return policyService.getAllowedPlantIds(auth);
    }
}
