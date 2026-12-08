package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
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
import com.mecapro.mes.warehouse.domain.WarehouseType;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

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
    private QualityReleaseRepository qualityReleaseRepository;
    @Mock
    private HpRepository hpRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private PlantRepository plantRepository;
    @Mock
    private UserRepository userRepository;

    private Clock clock;
    private WarehouseService warehouseService;

    private Company company;
    private Plant plant;
    private User user;
    private Warehouse warehouse;
    private StorageLocation location1;
    private StorageLocation location2;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-09-21T10:00:00Z"), ZoneOffset.UTC);
        warehouseService = new WarehouseService(
                itemRepository,
                warehouseRepository,
                storageLocationRepository,
                stockBalanceRepository,
                inventoryLotRepository,
                inventoryMovementRepository,
                inventoryMovementLineRepository,
                qualityReleaseRepository,
                hpRepository,
                companyRepository,
                plantRepository,
                userRepository,
                clock
        );

        UUID companyId = UUID.randomUUID();
        company = new Company(companyId, "CMP-01", "Meca-PRO SA", "TAX-123", true, Instant.now(clock), Instant.now(clock));
        plant = new Plant(UUID.randomUUID(), company, "PL-01", "Planta Principal", "Desc", "Dir", PlantStatus.ACTIVA, Instant.now(clock), Instant.now(clock));
        user = new User(UUID.randomUUID(), company, null, "operator", "hash", com.mecapro.mes.identity.domain.UserStatus.ACTIVE, Instant.now(clock), Instant.now(clock));

        warehouse = new Warehouse(UUID.randomUUID(), plant.getId(), "WH-01", "Almacen Principal", WarehouseType.GENERAL, true, Instant.now(clock), Instant.now(clock));
        location1 = new StorageLocation(UUID.randomUUID(), warehouse.getId(), "LOC-A1", "Estanteria A1", true, Instant.now(clock), Instant.now(clock));
        location2 = new StorageLocation(UUID.randomUUID(), warehouse.getId(), "LOC-A2", "Estanteria A2", true, Instant.now(clock), Instant.now(clock));
    }

    private void stubOrgContext() {
        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    private void stubLocation(StorageLocation loc) {
        when(storageLocationRepository.findById(loc.getId())).thenReturn(Optional.of(loc));
        when(warehouseRepository.findById(loc.getWarehouseId())).thenReturn(Optional.of(warehouse));
    }

    private Item createItem(UUID itemId, ItemType type, boolean lotTracked) {
        return new Item(
                itemId,
                company.getId(),
                "ITM-" + type.name(),
                "Item " + type.name(),
                "Desc",
                type,
                "UND",
                lotTracked,
                BigDecimal.valueOf(5),
                true,
                Instant.now(clock),
                Instant.now(clock)
        );
    }

    // =========================================================================
    // 1. RECEIPT
    // =========================================================================

    @Test
    @DisplayName("receiveMaterials without lot tracking succeeds and creates stock balance")
    void receiveMaterialsWithoutLotTrackingSucceeds() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("100.000"),
                null,
                "PO-001",
                UUID.randomUUID(),
                "Initial receipt",
                user.getId()
        );

        InventoryMovement movement = warehouseService.receiveMaterials(cmd);

        assertThat(movement).isNotNull();
        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.RECEIPT);
        assertThat(movement.getMovementNumber()).isEqualTo("MOV-20260921-000001");

        ArgumentCaptor<StockBalance> balanceCaptor = ArgumentCaptor.forClass(StockBalance.class);
        verify(stockBalanceRepository).save(balanceCaptor.capture());
        assertThat(balanceCaptor.getValue().getQuantity()).isEqualByComparingTo("100.000");
        assertThat(balanceCaptor.getValue().getLotId()).isNull();

        ArgumentCaptor<InventoryMovementLine> lineCaptor = ArgumentCaptor.forClass(InventoryMovementLine.class);
        verify(inventoryMovementLineRepository).save(lineCaptor.capture());
        assertThat(lineCaptor.getValue().getLotId()).isNull();
        assertThat(lineCaptor.getValue().getToLocationId()).isEqualTo(location1.getId());
    }

    @Test
    @DisplayName("receiveMaterials with lot tracking auto-generates internal lot when not provided")
    void receiveMaterialsWithLotTrackingAutoGeneratesLot() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.COMPONENT, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(inventoryLotRepository.save(any(InventoryLot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockBalanceRepository.findForUpdate(eq(itemId), eq(location1.getId()), any())).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("50.000"),
                "SUPP-LOT-XYZ",
                null,
                null,
                "Lotted receipt",
                user.getId()
        );

        InventoryMovement movement = warehouseService.receiveMaterials(cmd);

        assertThat(movement).isNotNull();
        ArgumentCaptor<InventoryLot> lotCaptor = ArgumentCaptor.forClass(InventoryLot.class);
        verify(inventoryLotRepository).save(lotCaptor.capture());
        assertThat(lotCaptor.getValue().getLotNumber()).isEqualTo("LOT-20260921-000001");
        assertThat(lotCaptor.getValue().getSupplierLot()).isEqualTo("SUPP-LOT-XYZ");
        assertThat(lotCaptor.getValue().getHpId()).isNull();
    }

    @Test
    @DisplayName("receiveMaterials with untracked item rejects supplierLot with InvalidMovementException")
    void receiveMaterialsWithUntrackedItemRejectsLotNumber() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("10.000"),
                "ILLEGAL-SUPP-LOT",
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.receiveMaterials(cmd))
                .isInstanceOf(InvalidMovementException.class)
                .hasMessageContaining("not lot tracked");
    }

    @Test
    @DisplayName("receiveMaterials updates existing balance quantity")
    void receiveMaterialsIncreasesExistingBalance() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance existingBalance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("20.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(existingBalance));
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("30.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        warehouseService.receiveMaterials(cmd);

        assertThat(existingBalance.getQuantity()).isEqualByComparingTo("50.000");
        verify(stockBalanceRepository).save(existingBalance);
    }

    @Test
    @DisplayName("receiveMaterials with same supplierLot creates separate authoritative lots")
    void receiveMaterialsWithSameSupplierLotCreatesSeparateLots() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.COMPONENT, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(inventoryLotRepository.save(any(InventoryLot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockBalanceRepository.findForUpdate(eq(itemId), eq(location1.getId()), any())).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // First receipt
        ReceiptCommand cmd1 = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("25.000"),
                "SAME-SUPPLIER-LOT",
                null,
                null,
                "First receipt",
                user.getId()
        );
        warehouseService.receiveMaterials(cmd1);

        // Next call will see max lot as LOT-20260921-000001
        when(inventoryLotRepository.findMaxLotNumberByItemIdAndPrefix(eq(itemId), any()))
                .thenReturn(Optional.of("LOT-20260921-000001"));
        when(inventoryMovementRepository.findMaxMovementNumberByCompanyIdAndPrefix(eq(company.getId()), any()))
                .thenReturn(Optional.of("MOV-20260921-000001"));

        // Second receipt with SAME supplierLot
        ReceiptCommand cmd2 = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("35.000"),
                "SAME-SUPPLIER-LOT",
                null,
                null,
                "Second receipt",
                user.getId()
        );
        InventoryMovement movement2 = warehouseService.receiveMaterials(cmd2);

        assertThat(movement2.getMovementNumber()).isEqualTo("MOV-20260921-000002");

        ArgumentCaptor<InventoryLot> lotCaptor = ArgumentCaptor.forClass(InventoryLot.class);
        verify(inventoryLotRepository, org.mockito.Mockito.times(2)).save(lotCaptor.capture());
        List<InventoryLot> capturedLots = lotCaptor.getAllValues();
        assertThat(capturedLots).hasSize(2);
        assertThat(capturedLots.get(0).getLotNumber()).isEqualTo("LOT-20260921-000001");
        assertThat(capturedLots.get(1).getLotNumber()).isEqualTo("LOT-20260921-000002");
        assertThat(capturedLots.get(0).getSupplierLot()).isEqualTo("SAME-SUPPLIER-LOT");
        assertThat(capturedLots.get(1).getSupplierLot()).isEqualTo("SAME-SUPPLIER-LOT");
        assertThat(capturedLots.get(0).getId()).isNotEqualTo(capturedLots.get(1).getId());
    }

    @Test
    @DisplayName("generateMovementNumber throws IllegalStateException when daily sequence overflows 999999")
    void generateMovementNumberThrowsOnOverflow() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(inventoryMovementRepository.findMaxMovementNumberByCompanyIdAndPrefix(eq(company.getId()), any()))
                .thenReturn(Optional.of("MOV-20260921-999999"));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("10.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.receiveMaterials(cmd))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("overflow")
                .hasMessageContaining("999999");
    }

    @Test
    @DisplayName("generateExternalLotNumber throws IllegalStateException when daily sequence overflows 999999")
    void generateExternalLotNumberThrowsOnOverflow() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(inventoryLotRepository.findMaxLotNumberByItemIdAndPrefix(eq(itemId), any()))
                .thenReturn(Optional.of("LOT-20260921-999999"));

        ReceiptCommand cmd = new ReceiptCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("10.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.receiveMaterials(cmd))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("overflow")
                .hasMessageContaining("999999");
    }

    // =========================================================================
    // 2. ISSUE
    // =========================================================================

    @Test
    @DisplayName("issueMaterials debits existing stock balance")
    void issueMaterialsDebitsBalance() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance existingBalance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("50.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(existingBalance));
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IssueCommand cmd = new IssueCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("20.000"),
                null,
                "DISPATCH",
                null,
                "Issue note",
                user.getId()
        );

        InventoryMovement movement = warehouseService.issueMaterials(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.ISSUE);
        assertThat(existingBalance.getQuantity()).isEqualByComparingTo("30.000");
    }

    @Test
    @DisplayName("issueMaterials with insufficient stock throws InsufficientStockException")
    void issueMaterialsWithInsufficientStockThrowsException() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance existingBalance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("10.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(existingBalance));

        IssueCommand cmd = new IssueCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("20.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.issueMaterials(cmd))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Insufficient stock");
    }

    @Test
    @DisplayName("issueMaterials with missing stock balance throws InsufficientStockException")
    void issueMaterialsWithMissingStockBalanceThrowsException() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.empty());

        IssueCommand cmd = new IssueCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("5.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.issueMaterials(cmd))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("No stock balance found");
    }

    @Test
    @DisplayName("issueMaterials on lot-tracked item requires lotId")
    void issueMaterialsOnLotTrackedItemRequiresLotId() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.COMPONENT, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        IssueCommand cmd = new IssueCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("5.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.issueMaterials(cmd))
                .isInstanceOf(InvalidMovementException.class)
                .hasMessageContaining("lotId is required");
    }

    // =========================================================================
    // 3. TRANSFER
    // =========================================================================

    @Test
    @DisplayName("transferStock intra-plant transfers quantity between locations")
    void transferStockIntraPlantSucceeds() {
        stubOrgContext();
        stubLocation(location1);
        stubLocation(location2);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance fromBalance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("40.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(fromBalance));
        when(stockBalanceRepository.findForUpdate(itemId, location2.getId(), null)).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferCommand cmd = new TransferCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                location2.getId(),
                itemId,
                new BigDecimal("15.000"),
                null,
                null,
                null,
                "Intra-plant transfer",
                user.getId()
        );

        InventoryMovement movement = warehouseService.transferStock(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.TRANSFER);
        assertThat(fromBalance.getQuantity()).isEqualByComparingTo("25.000");

        ArgumentCaptor<StockBalance> balanceCaptor = ArgumentCaptor.forClass(StockBalance.class);
        verify(stockBalanceRepository, org.mockito.Mockito.times(2)).save(balanceCaptor.capture());
        assertThat(balanceCaptor.getAllValues().get(0).getQuantity()).isEqualByComparingTo("25.000");
        assertThat(balanceCaptor.getAllValues().get(1).getQuantity()).isEqualByComparingTo("15.000");
    }

    @Test
    @DisplayName("transferStock with identical source and destination throws InvalidMovementException")
    void transferStockIdenticalLocationsThrowsException() {
        stubOrgContext();

        TransferCommand cmd = new TransferCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                location1.getId(),
                UUID.randomUUID(),
                new BigDecimal("5.000"),
                null,
                null,
                null,
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.transferStock(cmd))
                .isInstanceOf(InvalidMovementException.class)
                .hasMessageContaining("distinct");
    }

    // =========================================================================
    // 4. ADJUSTMENT
    // =========================================================================

    @Test
    @DisplayName("adjustStock ADJUSTMENT_IN credits location with valid reason")
    void adjustStockInSucceeds() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdjustmentCommand cmd = new AdjustmentCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("8.000"),
                InventoryMovementType.ADJUSTMENT_IN,
                null,
                "Found extra material during audit",
                null,
                null,
                user.getId()
        );

        InventoryMovement movement = warehouseService.adjustStock(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.ADJUSTMENT_IN);
        assertThat(movement.getReason()).isEqualTo("Found extra material during audit");

        ArgumentCaptor<StockBalance> balanceCaptor = ArgumentCaptor.forClass(StockBalance.class);
        verify(stockBalanceRepository).save(balanceCaptor.capture());
        assertThat(balanceCaptor.getValue().getQuantity()).isEqualByComparingTo("8.000");
    }

    @Test
    @DisplayName("adjustStock ADJUSTMENT_OUT debits location (inventory write-off)")
    void adjustStockOutSucceeds() {
        stubOrgContext();
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance balance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("20.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(balance));
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdjustmentCommand cmd = new AdjustmentCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("5.000"),
                InventoryMovementType.ADJUSTMENT_OUT,
                null,
                "Material damaged during storage",
                null,
                null,
                user.getId()
        );

        InventoryMovement movement = warehouseService.adjustStock(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.ADJUSTMENT_OUT);
        assertThat(balance.getQuantity()).isEqualByComparingTo("15.000");
    }

    @Test
    @DisplayName("adjustStock rejects reason with less than 10 characters")
    void adjustStockRejectsShortReason() {
        assertThatThrownBy(() -> new AdjustmentCommand(
                company.getId(),
                plant.getId(),
                location1.getId(),
                UUID.randomUUID(),
                new BigDecimal("5.000"),
                InventoryMovementType.ADJUSTMENT_IN,
                null,
                "Short",
                null,
                null,
                user.getId()
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("at least 10 characters");
    }

    // =========================================================================
    // 5. PRODUCTION RECEIPT
    // =========================================================================

    @Test
    @DisplayName("receiveProduction derives item, releasedQty, plant and creates lot for lot-tracked finished good")
    void receiveProductionDerivesFromQualityRelease() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UUID qualityReleaseId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.FINISHED_GOOD, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                null,
                "OT-2026-0001",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF",
                "WO Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(clock),
                null,
                WorkOrderStatus.CONFIRMED,
                user,
                Instant.now(clock),
                Instant.now(clock)
        );
        Hp hp = new Hp(
                UUID.randomUUID(),
                wo,
                "HP-01",
                1,
                new BigDecimal("10.000"),
                "UND",
                null,
                HpStatus.PLANNED,
                "Hp desc",
                user,
                Instant.now(clock),
                Instant.now(clock)
        );

        QualityInspection inspection = org.mockito.Mockito.mock(QualityInspection.class);
        QualityRelease release = org.mockito.Mockito.mock(QualityRelease.class);
        when(release.getId()).thenReturn(qualityReleaseId);
        when(release.getInspection()).thenReturn(inspection);
        when(release.getHp()).thenReturn(hp);
        when(release.getReleasedQty()).thenReturn(new BigDecimal("8.000"));

        when(qualityReleaseRepository.findById(qualityReleaseId)).thenReturn(Optional.of(release));
        when(inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", qualityReleaseId
        )).thenReturn(false);

        stubLocation(location1);

        when(inventoryLotRepository.findByItemIdAndHpId(itemId, hp.getId())).thenReturn(Optional.empty());
        when(inventoryLotRepository.save(any(InventoryLot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockBalanceRepository.findForUpdate(eq(itemId), eq(location1.getId()), any())).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProductionReceiptCommand cmd = new ProductionReceiptCommand(
                qualityReleaseId,
                location1.getId(),
                "Production receipt note",
                user.getId()
        );

        InventoryMovement movement = warehouseService.receiveProduction(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.PRODUCTION_RECEIPT);
        assertThat(movement.getReferenceType()).isEqualTo("QUALITY_RELEASE");
        assertThat(movement.getReferenceId()).isEqualTo(qualityReleaseId);

        ArgumentCaptor<InventoryLot> lotCaptor = ArgumentCaptor.forClass(InventoryLot.class);
        verify(inventoryLotRepository).save(lotCaptor.capture());
        assertThat(lotCaptor.getValue().getLotNumber()).isEqualTo("OT-2026-0001-HP-01");
        assertThat(lotCaptor.getValue().getHpId()).isEqualTo(hp.getId());

        ArgumentCaptor<StockBalance> balanceCaptor = ArgumentCaptor.forClass(StockBalance.class);
        verify(stockBalanceRepository).save(balanceCaptor.capture());
        assertThat(balanceCaptor.getValue().getQuantity()).isEqualByComparingTo("8.000");

        // Verify QualityRelease was NOT mutated
        verify(qualityReleaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("receiveProduction reuses existing lot for partial releases of the same HP")
    void receiveProductionReusesExistingLotForPartialRelease() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UUID qualityReleaseId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.FINISHED_GOOD, true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                null,
                "OT-2026-0001",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF",
                "WO Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(clock),
                null,
                WorkOrderStatus.CONFIRMED,
                user,
                Instant.now(clock),
                Instant.now(clock)
        );
        Hp hp = new Hp(
                UUID.randomUUID(),
                wo,
                "HP-01",
                1,
                new BigDecimal("10.000"),
                "UND",
                null,
                HpStatus.PLANNED,
                "Hp desc",
                user,
                Instant.now(clock),
                Instant.now(clock)
        );

        QualityInspection inspection = org.mockito.Mockito.mock(QualityInspection.class);
        QualityRelease release = org.mockito.Mockito.mock(QualityRelease.class);
        when(release.getId()).thenReturn(qualityReleaseId);
        when(release.getInspection()).thenReturn(inspection);
        when(release.getHp()).thenReturn(hp);
        when(release.getReleasedQty()).thenReturn(new BigDecimal("2.000"));

        when(qualityReleaseRepository.findById(qualityReleaseId)).thenReturn(Optional.of(release));
        when(inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", qualityReleaseId
        )).thenReturn(false);

        stubLocation(location1);

        InventoryLot existingLot = new InventoryLot(UUID.randomUUID(), itemId, "OT-2026-0001-HP-01", null, hp.getId(), Instant.now(clock));
        when(inventoryLotRepository.findByItemIdAndHpId(itemId, hp.getId())).thenReturn(Optional.of(existingLot));

        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), existingLot.getId())).thenReturn(Optional.empty());
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProductionReceiptCommand cmd = new ProductionReceiptCommand(
                qualityReleaseId,
                location1.getId(),
                "Partial release receipt",
                user.getId()
        );

        warehouseService.receiveProduction(cmd);

        // Verify that NO new lot was saved
        verify(inventoryLotRepository, never()).save(any());
    }

    @Test
    @DisplayName("receiveProduction duplicate receipt throws DuplicateProductionReceiptException (1:1 idempotency)")
    void receiveProductionDuplicateThrowsException() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UUID qualityReleaseId = UUID.randomUUID();
        QualityRelease release = org.mockito.Mockito.mock(QualityRelease.class);
        when(release.getId()).thenReturn(qualityReleaseId);
        when(qualityReleaseRepository.findById(qualityReleaseId)).thenReturn(Optional.of(release));

        when(inventoryMovementRepository.existsByMovementTypeAndReferenceTypeAndReferenceId(
                InventoryMovementType.PRODUCTION_RECEIPT, "QUALITY_RELEASE", qualityReleaseId
        )).thenReturn(true);

        ProductionReceiptCommand cmd = new ProductionReceiptCommand(
                qualityReleaseId,
                location1.getId(),
                null,
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.receiveProduction(cmd))
                .isInstanceOf(DuplicateProductionReceiptException.class)
                .hasMessageContaining("already been received");
    }

    // =========================================================================
    // 6. PRODUCTION CONSUMPTION
    // =========================================================================

    @Test
    @DisplayName("consumeForProduction debits stock and references HP for allowed item types")
    void consumeForProductionAllowedItemTypesSucceed() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                null,
                "OT-2026-0002",
                UUID.randomUUID(),
                WorkOrderOrigin.INTERNAL,
                "REF",
                "WO Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(clock),
                null,
                WorkOrderStatus.CONFIRMED,
                user,
                Instant.now(clock),
                Instant.now(clock)
        );
        Hp hp = new Hp(
                UUID.randomUUID(),
                wo,
                "HP-02",
                1,
                new BigDecimal("10.000"),
                "UND",
                null,
                HpStatus.PLANNED,
                "Hp desc",
                user,
                Instant.now(clock),
                Instant.now(clock)
        );

        when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.RAW_MATERIAL, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        StockBalance balance = new StockBalance(UUID.randomUUID(), itemId, location1.getId(), null, new BigDecimal("50.000"));
        when(stockBalanceRepository.findForUpdate(itemId, location1.getId(), null)).thenReturn(Optional.of(balance));
        when(inventoryMovementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProductionConsumptionCommand cmd = new ProductionConsumptionCommand(
                hp.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("15.000"),
                null,
                "Raw material consumption",
                user.getId()
        );

        InventoryMovement movement = warehouseService.consumeForProduction(cmd);

        assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.PRODUCTION_CONSUMPTION);
        assertThat(movement.getReferenceType()).isEqualTo("HP");
        assertThat(movement.getReferenceId()).isEqualTo(hp.getId());
        assertThat(balance.getQuantity()).isEqualByComparingTo("35.000");
    }

    @Test
    @DisplayName("consumeForProduction rejects TOOLING item type with InvalidMovementException")
    void consumeForProductionRejectsTooling() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                null,
                "OT-2026-0002",
                UUID.randomUUID(),
                WorkOrderOrigin.INTERNAL,
                "REF",
                "WO Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(clock),
                null,
                WorkOrderStatus.CONFIRMED,
                user,
                Instant.now(clock),
                Instant.now(clock)
        );
        Hp hp = new Hp(
                UUID.randomUUID(),
                wo,
                "HP-02",
                1,
                new BigDecimal("10.000"),
                "UND",
                null,
                HpStatus.PLANNED,
                "Hp desc",
                user,
                Instant.now(clock),
                Instant.now(clock)
        );

        when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.TOOLING, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        ProductionConsumptionCommand cmd = new ProductionConsumptionCommand(
                hp.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("1.000"),
                null,
                "Tooling consumption",
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.consumeForProduction(cmd))
                .isInstanceOf(InvalidMovementException.class)
                .hasMessageContaining("cannot be consumed in production");
    }

    @Test
    @DisplayName("consumeForProduction rejects FINISHED_GOOD item type with InvalidMovementException")
    void consumeForProductionRejectsFinishedGood() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                null,
                "OT-2026-0002",
                UUID.randomUUID(),
                WorkOrderOrigin.INTERNAL,
                "REF",
                "WO Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(clock),
                null,
                WorkOrderStatus.CONFIRMED,
                user,
                Instant.now(clock),
                Instant.now(clock)
        );
        Hp hp = new Hp(
                UUID.randomUUID(),
                wo,
                "HP-02",
                1,
                new BigDecimal("10.000"),
                "UND",
                null,
                HpStatus.PLANNED,
                "Hp desc",
                user,
                Instant.now(clock),
                Instant.now(clock)
        );

        when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
        stubLocation(location1);

        UUID itemId = UUID.randomUUID();
        Item item = createItem(itemId, ItemType.FINISHED_GOOD, false);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        ProductionConsumptionCommand cmd = new ProductionConsumptionCommand(
                hp.getId(),
                location1.getId(),
                itemId,
                new BigDecimal("1.000"),
                null,
                "Finished good consumption",
                user.getId()
        );

        assertThatThrownBy(() -> warehouseService.consumeForProduction(cmd))
                .isInstanceOf(InvalidMovementException.class)
                .hasMessageContaining("cannot be consumed in production");
    }
}
