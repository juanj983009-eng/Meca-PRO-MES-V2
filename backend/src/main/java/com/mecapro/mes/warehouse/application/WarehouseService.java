package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.quality.domain.QualityInspection;
import com.mecapro.mes.quality.domain.QualityRelease;
import com.mecapro.mes.quality.infrastructure.QualityReleaseRepository;
import com.mecapro.mes.warehouse.application.command.AdjustmentCommand;
import com.mecapro.mes.warehouse.application.command.IssueCommand;
import com.mecapro.mes.warehouse.application.command.ProductionConsumptionCommand;
import com.mecapro.mes.warehouse.application.command.ProductionReceiptCommand;
import com.mecapro.mes.warehouse.application.command.ReceiptCommand;
import com.mecapro.mes.warehouse.application.command.TransferCommand;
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
import com.mecapro.mes.warehouse.domain.exception.DuplicateProductionReceiptException;
import com.mecapro.mes.warehouse.domain.exception.InsufficientStockException;
import com.mecapro.mes.warehouse.domain.exception.InvalidMovementException;
import com.mecapro.mes.warehouse.domain.exception.InvalidQuantityException;
import com.mecapro.mes.warehouse.domain.exception.InvalidWarehouseContextException;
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
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class WarehouseService {

    private static final int LOCK_NAMESPACE_MOVEMENT = 0x4D4F5645; // "MOVE"
    private static final int LOCK_NAMESPACE_LOT = 0x4C4F5400;      // "LOT\0"
    private static final int LOCK_NAMESPACE_BALANCE = 0x42414C00;  // "BAL\0"
    private static final int LOCK_NAMESPACE_PROD_RECEIPT = 0x51524543; // "QREC"
    private static final int LOCK_NAMESPACE_PROD_LOT = 0x504C4F54; // "PLOT"
    private static final int MAX_CORRELATIVE = 999999;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private record BalanceKey(UUID itemId, UUID locationId, UUID lotId) implements Comparable<BalanceKey> {
        @Override
        public int compareTo(BalanceKey other) {
            int cmp = this.itemId.compareTo(other.itemId);
            if (cmp != 0) return cmp;
            cmp = this.locationId.compareTo(other.locationId);
            if (cmp != 0) return cmp;
            if (this.lotId == null && other.lotId == null) return 0;
            if (this.lotId == null) return -1;
            if (other.lotId == null) return 1;
            return this.lotId.compareTo(other.lotId);
        }
    }

    private final ItemRepository itemRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryMovementLineRepository inventoryMovementLineRepository;
    private final QualityReleaseRepository qualityReleaseRepository;
    private final HpRepository hpRepository;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public WarehouseService(
            ItemRepository itemRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository storageLocationRepository,
            StockBalanceRepository stockBalanceRepository,
            InventoryLotRepository inventoryLotRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryMovementLineRepository inventoryMovementLineRepository,
            QualityReleaseRepository qualityReleaseRepository,
            HpRepository hpRepository,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.storageLocationRepository = Objects.requireNonNull(storageLocationRepository, "storageLocationRepository must not be null");
        this.stockBalanceRepository = Objects.requireNonNull(stockBalanceRepository, "stockBalanceRepository must not be null");
        this.inventoryLotRepository = Objects.requireNonNull(inventoryLotRepository, "inventoryLotRepository must not be null");
        this.inventoryMovementRepository = Objects.requireNonNull(inventoryMovementRepository, "inventoryMovementRepository must not be null");
        this.inventoryMovementLineRepository = Objects.requireNonNull(inventoryMovementLineRepository, "inventoryMovementLineRepository must not be null");
        this.qualityReleaseRepository = Objects.requireNonNull(qualityReleaseRepository, "qualityReleaseRepository must not be null");
        this.hpRepository = Objects.requireNonNull(hpRepository, "hpRepository must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public InventoryMovement receiveMaterials(ReceiptCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateCompanyAndPlant(command.companyId(), command.plantId());
        validateUser(command.performedByUserId());

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Receipt quantity must be strictly greater than zero");
        }

        validateStorageLocation(command.destinationLocationId(), command.plantId(), command.companyId());

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }
        if (!item.getCompanyId().equals(command.companyId())) {
            throw new InvalidWarehouseContextException("Item does not belong to the movement company");
        }

        Instant now = Instant.now(clock);
        UUID lotId = null;

        if (item.isLotTracked()) {
            String targetLotNumber = generateExternalLotNumber(item.getId());
            InventoryLot newLot = new InventoryLot(
                    UUID.randomUUID(),
                    item.getId(),
                    targetLotNumber,
                    command.supplierLot(),
                    null,
                    now
            );
            newLot = inventoryLotRepository.save(newLot);
            lotId = newLot.getId();
        } else {
            if (command.supplierLot() != null && !command.supplierLot().isBlank()) {
                throw new InvalidMovementException("Item " + item.getCode() + " is not lot tracked; supplierLot must not be provided");
            }
        }

        creditBalance(item.getId(), command.destinationLocationId(), lotId, command.quantity());

        String movementNumber = generateMovementNumber(command.companyId());
        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                command.companyId(),
                command.plantId(),
                movementNumber,
                InventoryMovementType.RECEIPT,
                MovementStatus.POSTED,
                command.referenceType(),
                command.referenceId(),
                command.notes(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                lotId,
                null,
                command.destinationLocationId(),
                command.quantity(),
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    public InventoryMovement issueMaterials(IssueCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateCompanyAndPlant(command.companyId(), command.plantId());
        validateUser(command.performedByUserId());

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Issue quantity must be strictly greater than zero");
        }

        validateStorageLocation(command.sourceLocationId(), command.plantId(), command.companyId());

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }
        if (!item.getCompanyId().equals(command.companyId())) {
            throw new InvalidWarehouseContextException("Item does not belong to the movement company");
        }

        UUID resolvedLotId = resolveAndValidateLotId(item, command.lotId());

        debitBalance(item.getId(), command.sourceLocationId(), resolvedLotId, command.quantity());

        Instant now = Instant.now(clock);
        String movementNumber = generateMovementNumber(command.companyId());
        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                command.companyId(),
                command.plantId(),
                movementNumber,
                InventoryMovementType.ISSUE,
                MovementStatus.POSTED,
                command.referenceType(),
                command.referenceId(),
                command.notes(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                resolvedLotId,
                command.sourceLocationId(),
                null,
                command.quantity(),
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    public InventoryMovement transferStock(TransferCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateCompanyAndPlant(command.companyId(), command.plantId());
        validateUser(command.performedByUserId());

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Transfer quantity must be strictly greater than zero");
        }

        if (command.sourceLocationId().equals(command.destinationLocationId())) {
            throw new InvalidMovementException("TRANSFER movement requires fromLocationId and toLocationId to be distinct");
        }

        validateStorageLocation(command.sourceLocationId(), command.plantId(), command.companyId());
        validateStorageLocation(command.destinationLocationId(), command.plantId(), command.companyId());

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }
        if (!item.getCompanyId().equals(command.companyId())) {
            throw new InvalidWarehouseContextException("Item does not belong to the movement company");
        }

        UUID resolvedLotId = resolveAndValidateLotId(item, command.lotId());

        // Canonical lock ordering for transfers:
        // Compare source and destination balance keys and acquire advisory locks deterministically
        // to reduce/avoid order-inversion deadlocks between concurrent transfers
        BalanceKey sourceKey = new BalanceKey(item.getId(), command.sourceLocationId(), resolvedLotId);
        BalanceKey destinationKey = new BalanceKey(item.getId(), command.destinationLocationId(), resolvedLotId);

        if (sourceKey.compareTo(destinationKey) < 0) {
            acquireBalanceLock(sourceKey);
            acquireBalanceLock(destinationKey);
        } else {
            acquireBalanceLock(destinationKey);
            acquireBalanceLock(sourceKey);
        }

        // Perform debit on source with lock
        debitBalance(item.getId(), command.sourceLocationId(), resolvedLotId, command.quantity());
        // Perform credit on destination
        creditBalance(item.getId(), command.destinationLocationId(), resolvedLotId, command.quantity());

        Instant now = Instant.now(clock);
        String movementNumber = generateMovementNumber(command.companyId());
        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                command.companyId(),
                command.plantId(),
                movementNumber,
                InventoryMovementType.TRANSFER,
                MovementStatus.POSTED,
                command.referenceType(),
                command.referenceId(),
                command.notes(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                resolvedLotId,
                command.sourceLocationId(),
                command.destinationLocationId(),
                command.quantity(),
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    public InventoryMovement adjustStock(AdjustmentCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateCompanyAndPlant(command.companyId(), command.plantId());
        validateUser(command.performedByUserId());

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Adjustment quantity must be strictly greater than zero");
        }

        validateStorageLocation(command.locationId(), command.plantId(), command.companyId());

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }
        if (!item.getCompanyId().equals(command.companyId())) {
            throw new InvalidWarehouseContextException("Item does not belong to the movement company");
        }

        UUID resolvedLotId = resolveAndValidateLotId(item, command.lotId());

        Instant now = Instant.now(clock);
        String movementNumber = generateMovementNumber(command.companyId());

        UUID fromLocationId = null;
        UUID toLocationId = null;

        if (command.movementType() == InventoryMovementType.ADJUSTMENT_IN) {
            toLocationId = command.locationId();
            creditBalance(item.getId(), command.locationId(), resolvedLotId, command.quantity());
        } else if (command.movementType() == InventoryMovementType.ADJUSTMENT_OUT) {
            fromLocationId = command.locationId();
            debitBalance(item.getId(), command.locationId(), resolvedLotId, command.quantity());
        } else {
            throw new InvalidMovementException("Adjustment movementType must be ADJUSTMENT_IN or ADJUSTMENT_OUT");
        }

        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                command.companyId(),
                command.plantId(),
                movementNumber,
                command.movementType(),
                MovementStatus.POSTED,
                command.referenceType(),
                command.referenceId(),
                command.reason(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                resolvedLotId,
                fromLocationId,
                toLocationId,
                command.quantity(),
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    public InventoryMovement receiveProduction(ProductionReceiptCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateUser(command.performedByUserId());

        QualityRelease release = qualityReleaseRepository.findById(command.qualityReleaseId())
                .orElseThrow(() -> new NoSuchElementException("QualityRelease not found: " + command.qualityReleaseId()));

        // Serialize receipt attempts for the same quality release to ensure idempotency under concurrency
        stockBalanceRepository.acquireAdvisoryLock(LOCK_NAMESPACE_PROD_RECEIPT, deriveAdvisoryKey(release.getId()));

        if (inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", release.getId())) {
            throw new DuplicateProductionReceiptException(
                    "Quality release has already been received into warehouse: " + release.getId()
            );
        }

        QualityInspection inspection = release.getInspection();
        Hp hp = release.getHp();
        WorkOrder workOrder = hp.getWorkOrder();
        Company company = workOrder.getCompany();
        Plant plant = workOrder.getPlant();
        UUID itemId = workOrder.getItemId();
        BigDecimal releasedQty = release.getReleasedQty();

        if (releasedQty == null || releasedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Quality release quantity must be greater than zero");
        }

        validateStorageLocation(command.destinationLocationId(), plant.getId(), company.getId());

        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + itemId));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }

        Instant now = Instant.now(clock);
        UUID lotId = null;

        if (item.isLotTracked()) {
            // Serialize production lot creation for the same (itemId, hpId) so concurrent partial releases share one lot
            stockBalanceRepository.acquireAdvisoryLock(LOCK_NAMESPACE_PROD_LOT, deriveAdvisoryKey(item.getId(), hp.getId()));

            Optional<InventoryLot> existingLot = inventoryLotRepository.findByItemIdAndHpId(item.getId(), hp.getId());
            if (existingLot.isPresent()) {
                lotId = existingLot.get().getId();
            } else {
                String lotNumber = workOrder.getCode() + "-" + hp.getCode();
                InventoryLot newLot = new InventoryLot(
                        UUID.randomUUID(),
                        item.getId(),
                        lotNumber,
                        null,
                        hp.getId(),
                        now
                );
                newLot = inventoryLotRepository.save(newLot);
                lotId = newLot.getId();
            }
        }

        creditBalance(item.getId(), command.destinationLocationId(), lotId, releasedQty);

        String movementNumber = generateMovementNumber(company.getId());
        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                company.getId(),
                plant.getId(),
                movementNumber,
                InventoryMovementType.PRODUCTION_RECEIPT,
                MovementStatus.POSTED,
                "QUALITY_RELEASE",
                release.getId(),
                command.notes(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                lotId,
                null,
                command.destinationLocationId(),
                releasedQty,
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    public InventoryMovement consumeForProduction(ProductionConsumptionCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        validateUser(command.performedByUserId());

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Consumption quantity must be strictly greater than zero");
        }

        Hp hp = hpRepository.findById(command.hpId())
                .orElseThrow(() -> new NoSuchElementException("Hp not found: " + command.hpId()));
        WorkOrder workOrder = hp.getWorkOrder();
        Company company = workOrder.getCompany();
        Plant plant = workOrder.getPlant();

        validateStorageLocation(command.sourceLocationId(), plant.getId(), company.getId());

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));
        if (!item.isActive()) {
            throw new InvalidWarehouseContextException("Item is not active: " + item.getId());
        }
        if (!item.getCompanyId().equals(company.getId())) {
            throw new InvalidWarehouseContextException("Item does not belong to the work order's company");
        }

        if (item.getItemType() == ItemType.TOOLING || item.getItemType() == ItemType.FINISHED_GOOD) {
            throw new InvalidMovementException("Item type " + item.getItemType() + " cannot be consumed in production");
        }

        UUID resolvedLotId = resolveAndValidateLotId(item, command.lotId());

        debitBalance(item.getId(), command.sourceLocationId(), resolvedLotId, command.quantity());

        Instant now = Instant.now(clock);
        String movementNumber = generateMovementNumber(company.getId());
        InventoryMovement movement = new InventoryMovement(
                UUID.randomUUID(),
                company.getId(),
                plant.getId(),
                movementNumber,
                InventoryMovementType.PRODUCTION_CONSUMPTION,
                MovementStatus.POSTED,
                "HP",
                hp.getId(),
                command.notes(),
                command.performedByUserId(),
                now,
                now
        );
        movement = inventoryMovementRepository.save(movement);

        InventoryMovementLine line = movement.createLine(
                UUID.randomUUID(),
                1,
                item.getId(),
                resolvedLotId,
                command.sourceLocationId(),
                null,
                command.quantity(),
                now
        );
        inventoryMovementLineRepository.save(line);

        return movement;
    }

    private void creditBalance(UUID itemId, UUID locationId, UUID lotId, BigDecimal quantity) {
        acquireBalanceLock(new BalanceKey(itemId, locationId, lotId));
        Optional<StockBalance> existingBalance = stockBalanceRepository.findForUpdate(itemId, locationId, lotId);
        if (existingBalance.isPresent()) {
            StockBalance balance = existingBalance.get();
            balance.increase(quantity);
            stockBalanceRepository.save(balance);
        } else {
            StockBalance newBalance = new StockBalance(
                    UUID.randomUUID(),
                    itemId,
                    locationId,
                    lotId,
                    quantity
            );
            stockBalanceRepository.save(newBalance);
        }
    }

    private void debitBalance(UUID itemId, UUID locationId, UUID lotId, BigDecimal quantity) {
        acquireBalanceLock(new BalanceKey(itemId, locationId, lotId));
        StockBalance balance = stockBalanceRepository.findForUpdate(itemId, locationId, lotId)
                .orElseThrow(() -> new InsufficientStockException(
                        "No stock balance found for item " + itemId + " at location " + locationId
                ));
        balance.decrease(quantity);
        stockBalanceRepository.save(balance);
    }

    private UUID resolveAndValidateLotId(Item item, UUID lotId) {
        if (item.isLotTracked()) {
            if (lotId == null) {
                throw new InvalidMovementException("Item " + item.getCode() + " is lot tracked; lotId is required");
            }
            InventoryLot lot = inventoryLotRepository.findById(lotId)
                    .orElseThrow(() -> new InventoryLotNotFoundException("Inventory lot not found: " + lotId));
            if (!lot.getItemId().equals(item.getId())) {
                throw new InvalidMovementException("Lot " + lot.getLotNumber() + " does not belong to item " + item.getCode());
            }
            return lotId;
        } else {
            if (lotId != null) {
                throw new InvalidMovementException("Item " + item.getCode() + " is not lot tracked; lot must not be provided");
            }
            return null;
        }
    }

    private void validateCompanyAndPlant(UUID companyId, UUID plantId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new InvalidWarehouseContextException("Company not found: " + companyId));
        if (!company.isActive()) {
            throw new InvalidWarehouseContextException("Company is not active: " + companyId);
        }
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new InvalidWarehouseContextException("Plant not found: " + plantId));
        if (plant.getStatus() != com.mecapro.mes.organization.domain.PlantStatus.ACTIVA) {
            throw new InvalidWarehouseContextException("Plant is not active: " + plantId);
        }
        if (!plant.getCompany().getId().equals(companyId)) {
            throw new InvalidWarehouseContextException("Plant " + plant.getCode() + " does not belong to company " + company.getCode());
        }
    }

    private void validateUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidWarehouseContextException("User not found: " + userId));
        if (user.getStatus() != com.mecapro.mes.identity.domain.UserStatus.ACTIVE) {
            throw new InvalidWarehouseContextException("User is not active: " + userId);
        }
    }

    private StorageLocation validateStorageLocation(UUID locationId, UUID plantId, UUID companyId) {
        StorageLocation location = storageLocationRepository.findById(locationId)
                .orElseThrow(() -> new StorageLocationNotFoundException("Storage location not found: " + locationId));
        if (!location.isActive()) {
            throw new InvalidWarehouseContextException("Storage location is not active: " + locationId);
        }
        Warehouse warehouse = warehouseRepository.findById(location.getWarehouseId())
                .orElseThrow(() -> new WarehouseNotFoundException("Warehouse not found: " + location.getWarehouseId()));
        if (!warehouse.isActive()) {
            throw new InvalidWarehouseContextException("Warehouse is not active: " + warehouse.getId());
        }
        if (!warehouse.getPlantId().equals(plantId)) {
            throw new InvalidWarehouseContextException("Warehouse " + warehouse.getCode() + " does not belong to plant " + plantId);
        }
        return location;
    }

    private String generateMovementNumber(UUID companyId) {
        inventoryMovementRepository.acquireAdvisoryLock(LOCK_NAMESPACE_MOVEMENT, deriveAdvisoryKey(companyId));
        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        String prefix = "MOV-" + datePart + "-";
        Optional<String> maxNumber = inventoryMovementRepository.findMaxMovementNumberByCompanyIdAndPrefix(companyId, prefix + "%");
        int nextCorrelative = 1;
        if (maxNumber.isPresent()) {
            String currentMax = maxNumber.get();
            int lastHyphen = currentMax.lastIndexOf('-');
            int currentCorrelative = Integer.parseInt(currentMax.substring(lastHyphen + 1));
            nextCorrelative = currentCorrelative + 1;
        }
        if (nextCorrelative > MAX_CORRELATIVE) {
            throw new IllegalStateException(
                    "Movement number sequence overflow for company " + companyId + " on date " + datePart + " (max " + MAX_CORRELATIVE + " reached)"
            );
        }
        return prefix + String.format("%06d", nextCorrelative);
    }

    private String generateExternalLotNumber(UUID itemId) {
        inventoryLotRepository.acquireAdvisoryLock(LOCK_NAMESPACE_LOT, deriveAdvisoryKey(itemId));
        String datePart = DATE_FORMATTER.withZone(clock.getZone()).format(Instant.now(clock));
        String prefix = "LOT-" + datePart + "-";
        Optional<String> maxLot = inventoryLotRepository.findMaxLotNumberByItemIdAndPrefix(itemId, prefix + "%");
        int nextCorrelative = 1;
        if (maxLot.isPresent()) {
            String currentMax = maxLot.get();
            int lastHyphen = currentMax.lastIndexOf('-');
            int currentCorrelative = Integer.parseInt(currentMax.substring(lastHyphen + 1));
            nextCorrelative = currentCorrelative + 1;
        }
        if (nextCorrelative > MAX_CORRELATIVE) {
            throw new IllegalStateException(
                    "Lot number sequence overflow for item " + itemId + " on date " + datePart + " (max " + MAX_CORRELATIVE + " reached)"
            );
        }
        return prefix + String.format("%06d", nextCorrelative);
    }

    private int deriveAdvisoryKey(UUID uuid) {
        return (int) (uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits());
    }

    private int deriveAdvisoryKey(UUID id1, UUID id2) {
        long h1 = id1.getMostSignificantBits() ^ id1.getLeastSignificantBits();
        long h2 = id2.getMostSignificantBits() ^ id2.getLeastSignificantBits();
        long combined = h1 ^ Long.rotateLeft(h2, 32);
        return (int) (combined ^ (combined >>> 32));
    }

    private int deriveBalanceAdvisoryKey(UUID itemId, UUID locationId, UUID lotId) {
        long h1 = itemId.getMostSignificantBits() ^ itemId.getLeastSignificantBits();
        long h2 = locationId.getMostSignificantBits() ^ locationId.getLeastSignificantBits();
        long h3 = (lotId != null)
                ? (lotId.getMostSignificantBits() ^ lotId.getLeastSignificantBits())
                : 0x9e3779b97f4a7c15L;
        long combined = h1 ^ Long.rotateLeft(h2, 21) ^ Long.rotateLeft(h3, 42);
        return (int) (combined ^ (combined >>> 32));
    }

    private void acquireBalanceLock(BalanceKey key) {
        int hash = deriveBalanceAdvisoryKey(key.itemId(), key.locationId(), key.lotId());
        stockBalanceRepository.acquireAdvisoryLock(LOCK_NAMESPACE_BALANCE, hash);
    }
}
