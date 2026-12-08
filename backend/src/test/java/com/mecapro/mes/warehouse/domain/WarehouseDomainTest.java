package com.mecapro.mes.warehouse.domain;

import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.warehouse.domain.exception.InsufficientStockException;
import com.mecapro.mes.warehouse.domain.exception.InvalidMovementException;
import com.mecapro.mes.warehouse.domain.exception.InvalidQuantityException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Warehouse Domain Invariants & Entity Tests")
class WarehouseDomainTest {

    private static final UUID COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PLANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID WAREHOUSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID LOCATION_A_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID LOCATION_B_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID ITEM_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID HP_ID = UUID.fromString("00000000-0000-0000-0000-000000000008");

    @Nested
    @DisplayName("Item Invariants")
    class ItemTests {

        @Test
        @DisplayName("Should create valid item with all attributes")
        void shouldCreateValidItem() {
            Instant now = Instant.now();
            Item item = new Item(
                    ITEM_ID, COMPANY_ID, "ITM-001", "Eje Mecanizado", "Eje de transmisión",
                    ItemType.FINISHED_GOOD, "UND", true, new BigDecimal("10.000"),
                    true, now, now
            );

            assertThat(item.getId()).isEqualTo(ITEM_ID);
            assertThat(item.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(item.getCode()).isEqualTo("ITM-001");
            assertThat(item.getName()).isEqualTo("Eje Mecanizado");
            assertThat(item.getDescription()).isEqualTo("Eje de transmisión");
            assertThat(item.getItemType()).isEqualTo(ItemType.FINISHED_GOOD);
            assertThat(item.getUnitOfMeasure()).isEqualTo("UND");
            assertThat(item.isLotTracked()).isTrue();
            assertThat(item.getMinStock()).isEqualByComparingTo("10.000");
            assertThat(item.isActive()).isTrue();
            assertThat(item.getCreatedAt()).isEqualTo(now);
            assertThat(item.getUpdatedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("Should reject blank code or name")
        void shouldRejectBlankCodeOrName() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> new Item(ITEM_ID, COMPANY_ID, "  ", "Name", null, ItemType.RAW_MATERIAL, "KG", false, null, true, now, now))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("code must not be blank");

            assertThatThrownBy(() -> new Item(ITEM_ID, COMPANY_ID, "CODE", "", null, ItemType.RAW_MATERIAL, "KG", false, null, true, now, now))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name must not be blank");
        }

        @Test
        @DisplayName("Should reject negative minStock")
        void shouldRejectNegativeMinStock() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> new Item(ITEM_ID, COMPANY_ID, "CODE", "Name", null, ItemType.RAW_MATERIAL, "KG", false, new BigDecimal("-1.000"), true, now, now))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("minStock");
        }

        @ParameterizedTest
        @EnumSource(ItemType.class)
        @DisplayName("Should accept all 6 canonical ItemTypes")
        void shouldAcceptAllItemTypes(ItemType itemType) {
            Instant now = Instant.now();
            Item item = new Item(ITEM_ID, COMPANY_ID, "CODE-" + itemType.name(), "Name", null, itemType, "UND", false, null, true, now, now);
            assertThat(item.getItemType()).isEqualTo(itemType);
        }

        @Test
        @DisplayName("Should support both lotTracked true and false")
        void shouldSupportLotTracked() {
            Instant now = Instant.now();
            Item lotTrackedItem = new Item(ITEM_ID, COMPANY_ID, "ITM-LOT", "Loteado", null, ItemType.RAW_MATERIAL, "KG", true, null, true, now, now);
            Item nonLotTrackedItem = new Item(UUID.randomUUID(), COMPANY_ID, "ITM-NOLOT", "No Loteado", null, ItemType.CONSUMABLE, "UND", false, null, true, now, now);

            assertThat(lotTrackedItem.isLotTracked()).isTrue();
            assertThat(nonLotTrackedItem.isLotTracked()).isFalse();
        }
    }

    @Nested
    @DisplayName("Warehouse Invariants")
    class WarehouseTests {

        @Test
        @DisplayName("Should create valid warehouse with required fields")
        void shouldCreateValidWarehouse() {
            Instant now = Instant.now();
            Warehouse warehouse = new Warehouse(
                    WAREHOUSE_ID, PLANT_ID, "WH-MAIN", "Almacén Central",
                    WarehouseType.GENERAL, true, now, now
            );

            assertThat(warehouse.getId()).isEqualTo(WAREHOUSE_ID);
            assertThat(warehouse.getPlantId()).isEqualTo(PLANT_ID);
            assertThat(warehouse.getCode()).isEqualTo("WH-MAIN");
            assertThat(warehouse.getName()).isEqualTo("Almacén Central");
            assertThat(warehouse.getWarehouseType()).isEqualTo(WarehouseType.GENERAL);
            assertThat(warehouse.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should reject blank code or name in Warehouse")
        void shouldRejectBlankWarehouseCode() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> new Warehouse(WAREHOUSE_ID, PLANT_ID, "", "Name", WarehouseType.GENERAL, true, now, now))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new Warehouse(WAREHOUSE_ID, PLANT_ID, "CODE", " ", WarehouseType.GENERAL, true, now, now))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @EnumSource(WarehouseType.class)
        @DisplayName("Should accept all canonical WarehouseTypes")
        void shouldAcceptAllWarehouseTypes(WarehouseType type) {
            Instant now = Instant.now();
            Warehouse warehouse = new Warehouse(WAREHOUSE_ID, PLANT_ID, "WH-" + type.name(), "Name", type, true, now, now);
            assertThat(warehouse.getWarehouseType()).isEqualTo(type);
        }
    }

    @Nested
    @DisplayName("StorageLocation Invariants")
    class StorageLocationTests {

        @Test
        @DisplayName("Should create valid location under warehouse")
        void shouldCreateValidLocation() {
            Instant now = Instant.now();
            StorageLocation location = new StorageLocation(
                    LOCATION_A_ID, WAREHOUSE_ID, "EST-A1", "Estantería A1", true, now, now
            );

            assertThat(location.getId()).isEqualTo(LOCATION_A_ID);
            assertThat(location.getWarehouseId()).isEqualTo(WAREHOUSE_ID);
            assertThat(location.getCode()).isEqualTo("EST-A1");
            assertThat(location.getName()).isEqualTo("Estantería A1");
            assertThat(location.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should reject null warehouseId or blank code/name")
        void shouldRejectInvalidLocationFields() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> new StorageLocation(LOCATION_A_ID, null, "EST", "Name", true, now, now))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new StorageLocation(LOCATION_A_ID, WAREHOUSE_ID, " ", "Name", true, now, now))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new StorageLocation(LOCATION_A_ID, WAREHOUSE_ID, "EST", "", true, now, now))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("InventoryLot Invariants")
    class InventoryLotTests {

        @Test
        @DisplayName("Should create internal production lot with hpId")
        void shouldCreateInternalProductionLot() {
            Instant now = Instant.now();
            InventoryLot lot = new InventoryLot(
                    UUID.randomUUID(), ITEM_ID, "OT-2026-0001-HP-01", null, HP_ID, now
            );

            assertThat(lot.getItemId()).isEqualTo(ITEM_ID);
            assertThat(lot.getLotNumber()).isEqualTo("OT-2026-0001-HP-01");
            assertThat(lot.getHpId()).isEqualTo(HP_ID);
            assertThat(lot.isProductionLot()).isTrue();
            assertThat(lot.isExternalLot()).isFalse();
            assertThat(lot.getSupplierLot()).isNull();
        }

        @Test
        @DisplayName("Should create external purchase lot with null hpId and optional supplierLot")
        void shouldCreateExternalLot() {
            Instant now = Instant.now();
            InventoryLot lot = new InventoryLot(
                    UUID.randomUUID(), ITEM_ID, "LOT-REC-001", "COL-9842A", null, now
            );

            assertThat(lot.getLotNumber()).isEqualTo("LOT-REC-001");
            assertThat(lot.getSupplierLot()).isEqualTo("COL-9842A");
            assertThat(lot.getHpId()).isNull();
            assertThat(lot.isProductionLot()).isFalse();
            assertThat(lot.isExternalLot()).isTrue();
        }

        @Test
        @DisplayName("Should reject blank lotNumber")
        void shouldRejectBlankLotNumber() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> new InventoryLot(UUID.randomUUID(), ITEM_ID, "  ", null, null, now))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("lotNumber must not be blank");
        }
    }

    @Nested
    @DisplayName("StockBalance Invariants")
    class StockBalanceTests {

        @Test
        @DisplayName("Should create valid stock balance and allow zero quantity")
        void shouldCreateValidStockBalance() {
            StockBalance balance = new StockBalance(
                    UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, BigDecimal.ZERO
            );

            assertThat(balance.getItemId()).isEqualTo(ITEM_ID);
            assertThat(balance.getStorageLocationId()).isEqualTo(LOCATION_A_ID);
            assertThat(balance.getLotId()).isNull();
            assertThat(balance.getQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should reject negative initial quantity")
        void shouldRejectNegativeInitialQuantity() {
            assertThatThrownBy(() -> new StockBalance(UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, new BigDecimal("-0.001")))
                    .isInstanceOf(InvalidQuantityException.class);
        }

        @Test
        @DisplayName("Should increase stock correctly")
        void shouldIncreaseStock() {
            StockBalance balance = new StockBalance(UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, new BigDecimal("10.000"));
            balance.increase(new BigDecimal("5.500"));

            assertThat(balance.getQuantity()).isEqualByComparingTo("15.500");
        }

        @Test
        @DisplayName("Should reject zero or negative increase")
        void shouldRejectInvalidIncrease() {
            StockBalance balance = new StockBalance(UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, new BigDecimal("10.000"));
            assertThatThrownBy(() -> balance.increase(BigDecimal.ZERO))
                    .isInstanceOf(InvalidQuantityException.class);
            assertThatThrownBy(() -> balance.increase(new BigDecimal("-1.000")))
                    .isInstanceOf(InvalidQuantityException.class);
        }

        @Test
        @DisplayName("Should decrease stock correctly down to zero")
        void shouldDecreaseStockExact() {
            StockBalance balance = new StockBalance(UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, new BigDecimal("10.000"));
            balance.decrease(new BigDecimal("10.000"));

            assertThat(balance.getQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should reject decrease exceeding available stock with InsufficientStockException")
        void shouldRejectInsufficientDecrease() {
            StockBalance balance = new StockBalance(UUID.randomUUID(), ITEM_ID, LOCATION_A_ID, null, new BigDecimal("5.000"));
            assertThatThrownBy(() -> balance.decrease(new BigDecimal("5.001")))
                    .isInstanceOf(InsufficientStockException.class)
                    .hasMessageContaining("Insufficient stock");
        }
    }

    @Nested
    @DisplayName("InventoryMovement & Line Invariants")
    class MovementTests {

        private InventoryMovement createBaseMovement(InventoryMovementType type, String reason) {
            return new InventoryMovement(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, "MOV-2026-0001",
                    type, MovementStatus.POSTED, null, null, reason,
                    USER_ID, Instant.now(), Instant.now()
            );
        }

        @Test
        @DisplayName("RECEIPT direction: from=null, to!=null")
        void shouldValidateReceiptLocations() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.RECEIPT, null);

            InventoryMovementLine line = movement.createLine(
                    UUID.randomUUID(), 1, ITEM_ID, null, null, LOCATION_A_ID, new BigDecimal("10.000"), Instant.now()
            );
            assertThat(line.getFromLocationId()).isNull();
            assertThat(line.getToLocationId()).isEqualTo(LOCATION_A_ID);

            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 2, ITEM_ID, null, LOCATION_B_ID, LOCATION_A_ID, new BigDecimal("1.000"), Instant.now()))
                    .isInstanceOf(InvalidMovementException.class);
            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 3, ITEM_ID, null, null, null, new BigDecimal("1.000"), Instant.now()))
                    .isInstanceOf(InvalidMovementException.class);
        }

        @Test
        @DisplayName("ISSUE direction: from!=null, to=null")
        void shouldValidateIssueLocations() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.ISSUE, null);

            InventoryMovementLine line = movement.createLine(
                    UUID.randomUUID(), 1, ITEM_ID, null, LOCATION_A_ID, null, new BigDecimal("5.000"), Instant.now()
            );
            assertThat(line.getFromLocationId()).isEqualTo(LOCATION_A_ID);
            assertThat(line.getToLocationId()).isNull();

            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 2, ITEM_ID, null, null, LOCATION_B_ID, new BigDecimal("1.000"), Instant.now()))
                    .isInstanceOf(InvalidMovementException.class);
            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 3, ITEM_ID, null, LOCATION_A_ID, LOCATION_B_ID, new BigDecimal("1.000"), Instant.now()))
                    .isInstanceOf(InvalidMovementException.class);
        }

        @Test
        @DisplayName("TRANSFER direction: from!=null, to!=null, from!=to")
        void shouldValidateTransferLocations() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.TRANSFER, null);

            InventoryMovementLine line = movement.createLine(
                    UUID.randomUUID(), 1, ITEM_ID, null, LOCATION_A_ID, LOCATION_B_ID, new BigDecimal("3.000"), Instant.now()
            );
            assertThat(line.getFromLocationId()).isEqualTo(LOCATION_A_ID);
            assertThat(line.getToLocationId()).isEqualTo(LOCATION_B_ID);

            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 2, ITEM_ID, null, LOCATION_A_ID, LOCATION_A_ID, new BigDecimal("1.000"), Instant.now()))
                    .isInstanceOf(InvalidMovementException.class)
                    .hasMessageContaining("distinct");
        }

        @Test
        @DisplayName("PRODUCTION_RECEIPT direction: from=null, to!=null")
        void shouldValidateProductionReceiptLocations() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.PRODUCTION_RECEIPT, null);

            InventoryMovementLine line = movement.createLine(
                    UUID.randomUUID(), 1, ITEM_ID, null, null, LOCATION_B_ID, new BigDecimal("8.000"), Instant.now()
            );
            assertThat(line.getFromLocationId()).isNull();
            assertThat(line.getToLocationId()).isEqualTo(LOCATION_B_ID);
        }

        @Test
        @DisplayName("PRODUCTION_CONSUMPTION direction: from!=null, to=null")
        void shouldValidateProductionConsumptionLocations() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.PRODUCTION_CONSUMPTION, null);

            InventoryMovementLine line = movement.createLine(
                    UUID.randomUUID(), 1, ITEM_ID, null, LOCATION_A_ID, null, new BigDecimal("2.000"), Instant.now()
            );
            assertThat(line.getFromLocationId()).isEqualTo(LOCATION_A_ID);
            assertThat(line.getToLocationId()).isNull();
        }

        @Test
        @DisplayName("ADJUSTMENT_IN and ADJUSTMENT_OUT require reason >= 10 characters")
        void shouldEnforceAdjustmentReasonLength() {
            assertThatThrownBy(() -> createBaseMovement(InventoryMovementType.ADJUSTMENT_IN, "Short"))
                    .isInstanceOf(InvalidMovementException.class)
                    .hasMessageContaining("at least 10 characters");

            assertThatThrownBy(() -> createBaseMovement(InventoryMovementType.ADJUSTMENT_OUT, null))
                    .isInstanceOf(InvalidMovementException.class)
                    .hasMessageContaining("at least 10 characters");

            InventoryMovement validAdjIn = createBaseMovement(InventoryMovementType.ADJUSTMENT_IN, "Inventario físico sobrante verificado");
            assertThat(validAdjIn.getReason()).isEqualTo("Inventario físico sobrante verificado");

            InventoryMovement validAdjOut = createBaseMovement(InventoryMovementType.ADJUSTMENT_OUT, "Descarte por corrosión severa");
            assertThat(validAdjOut.getReason()).isEqualTo("Descarte por corrosión severa");
        }

        @Test
        @DisplayName("Movement status is always POSTED and immutable")
        void shouldHavePostedStatus() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.RECEIPT, null);
            assertThat(movement.getStatus()).isEqualTo(MovementStatus.POSTED);
        }

        @Test
        @DisplayName("Movement line rejects non-positive quantity")
        void shouldRejectNonPositiveQuantity() {
            InventoryMovement movement = createBaseMovement(InventoryMovementType.RECEIPT, null);

            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 1, ITEM_ID, null, null, LOCATION_A_ID, BigDecimal.ZERO, Instant.now()))
                    .isInstanceOf(InvalidQuantityException.class);
            assertThatThrownBy(() -> movement.createLine(UUID.randomUUID(), 2, ITEM_ID, null, null, LOCATION_A_ID, new BigDecimal("-2.000"), Instant.now()))
                    .isInstanceOf(InvalidQuantityException.class);
        }
    }

    @Nested
    @DisplayName("WorkOrder itemId Invariant")
    class WorkOrderTests {

        @Test
        @DisplayName("Should require non-null itemId in canonical constructor")
        void shouldRequireNonNullItemId() {
            Company company = org.mockito.Mockito.mock(Company.class);
            Plant plant = org.mockito.Mockito.mock(Plant.class);
            User user = org.mockito.Mockito.mock(User.class);

            assertThatThrownBy(() -> new WorkOrder(
                    UUID.randomUUID(), company, plant, null, "WO-001",
                    null, // null itemId
                    WorkOrderOrigin.INTERNAL, null, "Desc",
                    new BigDecimal("10.000"), "UND", Instant.now(),
                    LocalDate.now(), WorkOrderStatus.DRAFT, user,
                    Instant.now(), Instant.now()
            )).isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("itemId must not be null");

            WorkOrder validWo = new WorkOrder(
                    UUID.randomUUID(), company, plant, null, "WO-001",
                    ITEM_ID,
                    WorkOrderOrigin.INTERNAL, null, "Desc",
                    new BigDecimal("10.000"), "UND", Instant.now(),
                    LocalDate.now(), WorkOrderStatus.DRAFT, user,
                    Instant.now(), Instant.now()
            );

            assertThat(validWo.getItemId()).isEqualTo(ITEM_ID);
        }

        @Test
        @DisplayName("setItemId should reject null")
        void shouldRejectNullInSetItemId() {
            Company company = org.mockito.Mockito.mock(Company.class);
            Plant plant = org.mockito.Mockito.mock(Plant.class);
            User user = org.mockito.Mockito.mock(User.class);

            WorkOrder wo = new WorkOrder(
                    UUID.randomUUID(), company, plant, null, "WO-001",
                    ITEM_ID,
                    WorkOrderOrigin.INTERNAL, null, "Desc",
                    new BigDecimal("10.000"), "UND", Instant.now(),
                    LocalDate.now(), WorkOrderStatus.DRAFT, user,
                    Instant.now(), Instant.now()
            );

            assertThatThrownBy(() -> wo.setItemId(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("itemId must not be null");
        }

        @Test
        @DisplayName("No constructor without itemId should exist in WorkOrder (except JPA protected no-arg)")
        void shouldNotHaveConstructorWithoutItemId() {
            java.lang.reflect.Constructor<?>[] constructors = WorkOrder.class.getDeclaredConstructors();
            for (java.lang.reflect.Constructor<?> c : constructors) {
                if (c.getParameterCount() == 0) {
                    assertThat(java.lang.reflect.Modifier.isProtected(c.getModifiers())).isTrue();
                } else {
                    assertThat(c.getParameterCount()).isEqualTo(17);
                    assertThat(c.getParameterTypes()[5]).isEqualTo(UUID.class);
                }
            }
        }
    }

    @Nested
    @DisplayName("Equality and HashCode")
    class EqualityTests {

        @Test
        @DisplayName("Item: hardened equality and hashCode contract")
        void itemEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            Item item1 = new Item(ITEM_ID, COMPANY_ID, "ITM-1", "Name 1", null, ItemType.RAW_MATERIAL, "UND", false, null, true, now, now);
            Item item2 = new Item(ITEM_ID, COMPANY_ID, "ITM-2", "Name 2", null, ItemType.COMPONENT, "KG", true, null, true, now, now);
            Item item3 = new Item(UUID.randomUUID(), COMPANY_ID, "ITM-1", "Name 1", null, ItemType.RAW_MATERIAL, "UND", false, null, true, now, now);
            Item transient1 = new Item();
            Item transient2 = new Item();

            // sameReferenceEqualsItself
            assertThat(item1.equals(item1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();

            // twoDifferentTransientEntitiesAreNotEqual
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();

            // sameNonNullIdEquals
            assertThat(item1).isEqualTo(item2);

            // differentIdsNotEqual
            assertThat(item1).isNotEqualTo(item3);

            // entityNotEqualNull
            assertThat(item1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();

            // entityNotEqualDifferentType
            assertThat(item1.equals("string")).isFalse();
            assertThat(item1.equals(new Warehouse())).isFalse();

            // hashCode stable / contract based on persistent class
            assertThat(item1.hashCode()).isEqualTo(Item.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(Item.class.hashCode());
            assertThat(item1.hashCode()).isEqualTo(item2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("Warehouse: hardened equality and hashCode contract")
        void warehouseEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            Warehouse w1 = new Warehouse(WAREHOUSE_ID, PLANT_ID, "WH-01", "Principal", WarehouseType.GENERAL, true, now, now);
            Warehouse w2 = new Warehouse(WAREHOUSE_ID, PLANT_ID, "WH-02", "Secundario", WarehouseType.RAW_MATERIALS, true, now, now);
            Warehouse w3 = new Warehouse(UUID.randomUUID(), PLANT_ID, "WH-01", "Principal", WarehouseType.GENERAL, true, now, now);
            Warehouse transient1 = new Warehouse();
            Warehouse transient2 = new Warehouse();

            assertThat(w1.equals(w1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(w1).isEqualTo(w2);
            assertThat(w1).isNotEqualTo(w3);
            assertThat(w1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(w1.equals("string")).isFalse();
            assertThat(w1.hashCode()).isEqualTo(Warehouse.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(Warehouse.class.hashCode());
            assertThat(w1.hashCode()).isEqualTo(w2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("StorageLocation: hardened equality and hashCode contract")
        void storageLocationEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            StorageLocation loc1 = new StorageLocation(LOCATION_A_ID, WAREHOUSE_ID, "LOC-A", "Rack A", true, now, now);
            StorageLocation loc2 = new StorageLocation(LOCATION_A_ID, WAREHOUSE_ID, "LOC-B", "Rack B", true, now, now);
            StorageLocation loc3 = new StorageLocation(UUID.randomUUID(), WAREHOUSE_ID, "LOC-A", "Rack A", true, now, now);
            StorageLocation transient1 = new StorageLocation();
            StorageLocation transient2 = new StorageLocation();

            assertThat(loc1.equals(loc1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(loc1).isEqualTo(loc2);
            assertThat(loc1).isNotEqualTo(loc3);
            assertThat(loc1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(loc1.equals("string")).isFalse();
            assertThat(loc1.hashCode()).isEqualTo(StorageLocation.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(StorageLocation.class.hashCode());
            assertThat(loc1.hashCode()).isEqualTo(loc2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("InventoryLot: hardened equality and hashCode contract")
        void inventoryLotEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            UUID lotId1 = UUID.randomUUID();
            UUID lotId2 = UUID.randomUUID();
            InventoryLot lot1 = new InventoryLot(lotId1, ITEM_ID, "LOT-001", null, HP_ID, now);
            InventoryLot lot2 = new InventoryLot(lotId1, ITEM_ID, "LOT-002", null, HP_ID, now);
            InventoryLot lot3 = new InventoryLot(lotId2, ITEM_ID, "LOT-001", null, HP_ID, now);
            InventoryLot transient1 = new InventoryLot();
            InventoryLot transient2 = new InventoryLot();

            assertThat(lot1.equals(lot1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(lot1).isEqualTo(lot2);
            assertThat(lot1).isNotEqualTo(lot3);
            assertThat(lot1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(lot1.equals("string")).isFalse();
            assertThat(lot1.hashCode()).isEqualTo(InventoryLot.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(InventoryLot.class.hashCode());
            assertThat(lot1.hashCode()).isEqualTo(lot2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("StockBalance: hardened equality and hashCode contract")
        void stockBalanceEqualityAndHashCodeContract() {
            UUID sbId1 = UUID.fromString("00000000-0000-0000-0000-000000000010");
            UUID sbId2 = UUID.randomUUID();
            StockBalance balance1 = new StockBalance(sbId1, ITEM_ID, LOCATION_A_ID, null, BigDecimal.TEN);
            StockBalance balance2 = new StockBalance(sbId1, ITEM_ID, LOCATION_B_ID, null, BigDecimal.ONE);
            StockBalance balance3 = new StockBalance(sbId2, ITEM_ID, LOCATION_A_ID, null, BigDecimal.TEN);
            StockBalance transient1 = new StockBalance();
            StockBalance transient2 = new StockBalance();

            assertThat(balance1.equals(balance1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(balance1).isEqualTo(balance2);
            assertThat(balance1).isNotEqualTo(balance3);
            assertThat(balance1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(balance1.equals("string")).isFalse();
            assertThat(balance1.hashCode()).isEqualTo(StockBalance.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(StockBalance.class.hashCode());
            assertThat(balance1.hashCode()).isEqualTo(balance2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("InventoryMovement: hardened equality and hashCode contract")
        void inventoryMovementEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            UUID movId1 = UUID.randomUUID();
            UUID movId2 = UUID.randomUUID();
            InventoryMovement m1 = new InventoryMovement(movId1, COMPANY_ID, PLANT_ID, "MOV-001", InventoryMovementType.RECEIPT, MovementStatus.POSTED, "PO", UUID.randomUUID(), null, USER_ID, now, now);
            InventoryMovement m2 = new InventoryMovement(movId1, COMPANY_ID, PLANT_ID, "MOV-002", InventoryMovementType.TRANSFER, MovementStatus.POSTED, "TR", UUID.randomUUID(), null, USER_ID, now, now);
            InventoryMovement m3 = new InventoryMovement(movId2, COMPANY_ID, PLANT_ID, "MOV-001", InventoryMovementType.RECEIPT, MovementStatus.POSTED, "PO", UUID.randomUUID(), null, USER_ID, now, now);
            InventoryMovement transient1 = new InventoryMovement();
            InventoryMovement transient2 = new InventoryMovement();

            assertThat(m1.equals(m1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(m1).isEqualTo(m2);
            assertThat(m1).isNotEqualTo(m3);
            assertThat(m1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(m1.equals("string")).isFalse();
            assertThat(m1.hashCode()).isEqualTo(InventoryMovement.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(InventoryMovement.class.hashCode());
            assertThat(m1.hashCode()).isEqualTo(m2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("InventoryMovementLine: hardened equality and hashCode contract")
        void inventoryMovementLineEqualityAndHashCodeContract() {
            Instant now = Instant.now();
            UUID lineId1 = UUID.randomUUID();
            UUID lineId2 = UUID.randomUUID();
            UUID movId = UUID.randomUUID();
            InventoryMovementLine l1 = new InventoryMovementLine(lineId1, movId, 1, ITEM_ID, null, null, LOCATION_A_ID, BigDecimal.TEN, now);
            InventoryMovementLine l2 = new InventoryMovementLine(lineId1, movId, 2, ITEM_ID, null, null, LOCATION_B_ID, BigDecimal.ONE, now);
            InventoryMovementLine l3 = new InventoryMovementLine(lineId2, movId, 1, ITEM_ID, null, null, LOCATION_A_ID, BigDecimal.TEN, now);
            InventoryMovementLine transient1 = new InventoryMovementLine();
            InventoryMovementLine transient2 = new InventoryMovementLine();

            assertThat(l1.equals(l1)).isTrue();
            assertThat(transient1.equals(transient1)).isTrue();
            assertThat(transient1.equals(transient2)).isFalse();
            assertThat(transient2.equals(transient1)).isFalse();
            assertThat(l1).isEqualTo(l2);
            assertThat(l1).isNotEqualTo(l3);
            assertThat(l1.equals(null)).isFalse();
            assertThat(transient1.equals(null)).isFalse();
            assertThat(l1.equals("string")).isFalse();
            assertThat(l1.hashCode()).isEqualTo(InventoryMovementLine.class.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(InventoryMovementLine.class.hashCode());
            assertThat(l1.hashCode()).isEqualTo(l2.hashCode());
            assertThat(transient1.hashCode()).isEqualTo(transient2.hashCode());
        }

        @Test
        @DisplayName("All 7 Warehouse entities: hash stability across transient -> persisted lifecycle and HashSet retention")
        void allSevenEntitiesHashStabilityAndHashSetContract() {
            testEntityHashLifecycle(new Item(), Item.class);
            testEntityHashLifecycle(new Warehouse(), Warehouse.class);
            testEntityHashLifecycle(new StorageLocation(), StorageLocation.class);
            testEntityHashLifecycle(new InventoryLot(), InventoryLot.class);
            testEntityHashLifecycle(new StockBalance(), StockBalance.class);
            testEntityHashLifecycle(new InventoryMovement(), InventoryMovement.class);
            testEntityHashLifecycle(new InventoryMovementLine(), InventoryMovementLine.class);
        }

        private <T> void testEntityHashLifecycle(T entity, Class<T> expectedClass) {
            int hashBefore = entity.hashCode();
            assertThat(hashBefore)
                    .as("Initial hash must be class-based for " + expectedClass.getSimpleName())
                    .isEqualTo(expectedClass.hashCode());

            java.util.Set<T> set = new java.util.HashSet<>();
            set.add(entity);

            // Simulate Hibernate assigning an ID upon persist
            UUID generatedId = UUID.randomUUID();
            setEntityId(entity, generatedId);

            int hashAfter = entity.hashCode();
            assertThat(hashAfter)
                    .as("Hash must not mutate when id transitions from null to non-null for " + expectedClass.getSimpleName())
                    .isEqualTo(hashBefore);

            assertThat(set.contains(entity))
                    .as("Entity must remain searchable in HashSet after ID assignment for " + expectedClass.getSimpleName())
                    .isTrue();
        }

        private void setEntityId(Object entity, UUID id) {
            try {
                Class<?> clazz = entity.getClass();
                while (clazz != null) {
                    try {
                        java.lang.reflect.Field idField = clazz.getDeclaredField("id");
                        idField.setAccessible(true);
                        idField.set(entity, id);
                        return;
                    } catch (NoSuchFieldException e) {
                        clazz = clazz.getSuperclass();
                    }
                }
                throw new IllegalArgumentException("No id field found on " + entity.getClass());
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
