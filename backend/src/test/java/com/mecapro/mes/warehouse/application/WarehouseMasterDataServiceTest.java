package com.mecapro.mes.warehouse.application;

import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.warehouse.application.command.CreateItemCommand;
import com.mecapro.mes.warehouse.application.command.CreateStorageLocationCommand;
import com.mecapro.mes.warehouse.application.command.CreateWarehouseCommand;
import com.mecapro.mes.warehouse.application.command.UpdateItemCommand;
import com.mecapro.mes.warehouse.application.dto.ItemDetail;
import com.mecapro.mes.warehouse.application.dto.StorageLocationDetail;
import com.mecapro.mes.warehouse.application.dto.WarehouseDetail;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;
import com.mecapro.mes.warehouse.domain.exception.InvalidWarehouseContextException;
import com.mecapro.mes.warehouse.domain.exception.ItemNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.WarehouseNotFoundException;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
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
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WarehouseMasterDataService Unit Tests")
class WarehouseMasterDataServiceTest {

    @Mock private ItemRepository itemRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private StorageLocationRepository storageLocationRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private PlantRepository plantRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-09-21T10:00:00Z"), ZoneId.of("UTC"));
    private WarehouseMasterDataService service;

    private UUID companyId;
    private UUID plantId;
    private UUID warehouseId;
    private UUID itemId;

    @BeforeEach
    void setUp() {
        service = new WarehouseMasterDataService(
                itemRepository, warehouseRepository, storageLocationRepository,
                companyRepository, plantRepository, clock
        );
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        warehouseId = UUID.randomUUID();
        itemId = UUID.randomUUID();
    }

    @Test
    @DisplayName("createItem: creates item successfully with explicit active true")
    void createItemSuccess() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(itemRepository.findByCompanyIdAndCode(companyId, "ITM-001")).thenReturn(Optional.empty());
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateItemCommand cmd = new CreateItemCommand(
                companyId, "ITM-001", "Acero 1045", "Barra redonda",
                ItemType.RAW_MATERIAL, "KG", true, BigDecimal.valueOf(50), true
        );

        ItemDetail detail = service.createItem(cmd);

        assertThat(detail).isNotNull();
        assertThat(detail.code()).isEqualTo("ITM-001");
        assertThat(detail.name()).isEqualTo("Acero 1045");
        assertThat(detail.itemType()).isEqualTo(ItemType.RAW_MATERIAL);
        assertThat(detail.lotTracked()).isTrue();
        assertThat(detail.active()).isTrue();

        ArgumentCaptor<Item> captor = ArgumentCaptor.forClass(Item.class);
        verify(itemRepository).save(captor.capture());
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(Instant.now(clock));
    }

    @Test
    @DisplayName("createItem: creates item successfully with explicit active false")
    void createItemExplicitActiveFalse() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(itemRepository.findByCompanyIdAndCode(companyId, "ITM-002")).thenReturn(Optional.empty());
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateItemCommand cmd = new CreateItemCommand(
                companyId, "ITM-002", "Acero 1045", "Barra redonda",
                ItemType.RAW_MATERIAL, "KG", true, BigDecimal.valueOf(50), false
        );

        ItemDetail detail = service.createItem(cmd);

        assertThat(detail).isNotNull();
        assertThat(detail.code()).isEqualTo("ITM-002");
        assertThat(detail.active()).isFalse();
    }

    @Test
    @DisplayName("createItem: throws NullPointerException when active is null")
    void createItemNullActiveThrows() {
        assertThatThrownBy(() -> new CreateItemCommand(
                companyId, "ITM-001", "Acero 1045", "Barra redonda",
                ItemType.RAW_MATERIAL, "KG", true, BigDecimal.valueOf(50), null
        )).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("active must not be null");
    }

    @Test
    @DisplayName("createItem: throws when item code already exists in company")
    void createItemDuplicateCodeThrows() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        Item existing = new Item(UUID.randomUUID(), companyId, "ITM-001", "Existing", null,
                ItemType.RAW_MATERIAL, "KG", false, null, true, Instant.now(clock), Instant.now(clock));
        when(itemRepository.findByCompanyIdAndCode(companyId, "ITM-001")).thenReturn(Optional.of(existing));

        CreateItemCommand cmd = new CreateItemCommand(
                companyId, "ITM-001", "Acero 1045", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true
        );

        assertThatThrownBy(() -> service.createItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Item code already exists in company");
    }

    @Test
    @DisplayName("createItem: throws when company does not exist")
    void createItemNonExistentCompanyThrows() {
        when(companyRepository.existsById(companyId)).thenReturn(false);

        CreateItemCommand cmd = new CreateItemCommand(
                companyId, "ITM-001", "Acero 1045", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true
        );

        assertThatThrownBy(() -> service.createItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Company not found");
    }

    @Test
    @DisplayName("updateItem: updates non-structural fields successfully")
    void updateItemSuccess() {
        Item existing = new Item(itemId, companyId, "ITM-001", "Acero 1045", "Desc vieja",
                ItemType.RAW_MATERIAL, "KG", true, BigDecimal.valueOf(10), true,
                Instant.now(clock).minusSeconds(3600), Instant.now(clock).minusSeconds(3600));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-001", "Acero 1045 Modificado", "Desc nueva",
                ItemType.RAW_MATERIAL, "KG", true, BigDecimal.valueOf(25), false
        );

        ItemDetail detail = service.updateItem(cmd);

        assertThat(detail.name()).isEqualTo("Acero 1045 Modificado");
        assertThat(detail.description()).isEqualTo("Desc nueva");
        assertThat(detail.minStock()).isEqualByComparingTo(BigDecimal.valueOf(25));
        assertThat(detail.active()).isFalse();
        assertThat(detail.updatedAt()).isEqualTo(Instant.now(clock));
    }

    @Test
    @DisplayName("updateItem: changing code to unique code succeeds")
    void updateItemCodeChangeSuccess() {
        Item existing = new Item(itemId, companyId, "ITM-OLD", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));
        when(itemRepository.findByCompanyIdAndCode(companyId, "ITM-NEW")).thenReturn(Optional.empty());
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-NEW", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true
        );

        ItemDetail detail = service.updateItem(cmd);
        assertThat(detail.code()).isEqualTo("ITM-NEW");
    }

    @Test
    @DisplayName("updateItem: changing code to one used by another item in company throws")
    void updateItemDuplicateCodeThrows() {
        Item existing = new Item(itemId, companyId, "ITM-OLD", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));
        Item other = new Item(UUID.randomUUID(), companyId, "ITM-TAKEN", "Other", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));
        when(itemRepository.findByCompanyIdAndCode(companyId, "ITM-TAKEN")).thenReturn(Optional.of(other));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-TAKEN", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true
        );

        assertThatThrownBy(() -> service.updateItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Item code already exists in company");
    }

    @Test
    @DisplayName("updateItem: mutating lotTracked is forbidden and throws")
    void updateItemLotTrackedChangeForbidden() {
        Item existing = new Item(itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "KG", false, null, true
        );

        assertThatThrownBy(() -> service.updateItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Modifying lotTracked is not permitted");
    }

    @Test
    @DisplayName("updateItem: mutating itemType is forbidden and throws")
    void updateItemTypeChangeForbidden() {
        Item existing = new Item(itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-001", "Name", null,
                ItemType.FINISHED_GOOD, "KG", true, null, true
        );

        assertThatThrownBy(() -> service.updateItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Modifying itemType is not permitted");
    }

    @Test
    @DisplayName("updateItem: mutating unitOfMeasure is forbidden and throws")
    void updateItemUomChangeForbidden() {
        Item existing = new Item(itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true,
                Instant.now(clock), Instant.now(clock));

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(existing));

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "UND", true, null, true
        );

        assertThatThrownBy(() -> service.updateItem(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Modifying unitOfMeasure is not permitted");
    }

    @Test
    @DisplayName("updateItem: throws when item not found")
    void updateItemNotFoundThrows() {
        when(itemRepository.findById(itemId)).thenReturn(Optional.empty());

        UpdateItemCommand cmd = new UpdateItemCommand(
                itemId, companyId, "ITM-001", "Name", null,
                ItemType.RAW_MATERIAL, "KG", true, null, true
        );

        assertThatThrownBy(() -> service.updateItem(cmd))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    @DisplayName("createWarehouse: creates warehouse successfully")
    void createWarehouseSuccess() {
        when(plantRepository.existsById(plantId)).thenReturn(true);
        when(warehouseRepository.findByPlantIdAndCode(plantId, "WH-01")).thenReturn(Optional.empty());
        when(warehouseRepository.save(any(Warehouse.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateWarehouseCommand cmd = new CreateWarehouseCommand(plantId, "WH-01", "Almacen Central", WarehouseType.GENERAL, true);
        WarehouseDetail detail = service.createWarehouse(cmd);

        assertThat(detail).isNotNull();
        assertThat(detail.code()).isEqualTo("WH-01");
        assertThat(detail.name()).isEqualTo("Almacen Central");
        assertThat(detail.warehouseType()).isEqualTo(WarehouseType.GENERAL);
        assertThat(detail.active()).isTrue();
    }

    @Test
    @DisplayName("createWarehouse: throws when code exists in plant")
    void createWarehouseDuplicateCodeThrows() {
        when(plantRepository.existsById(plantId)).thenReturn(true);
        Warehouse existing = new Warehouse(UUID.randomUUID(), plantId, "WH-01", "Almacen", WarehouseType.GENERAL, true, Instant.now(clock), Instant.now(clock));
        when(warehouseRepository.findByPlantIdAndCode(plantId, "WH-01")).thenReturn(Optional.of(existing));

        CreateWarehouseCommand cmd = new CreateWarehouseCommand(plantId, "WH-01", "Almacen Central", WarehouseType.GENERAL, true);

        assertThatThrownBy(() -> service.createWarehouse(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Warehouse code already exists in plant");
    }

    @Test
    @DisplayName("createWarehouse: throws when plant does not exist")
    void createWarehouseNonExistentPlantThrows() {
        when(plantRepository.existsById(plantId)).thenReturn(false);

        CreateWarehouseCommand cmd = new CreateWarehouseCommand(plantId, "WH-01", "Almacen Central", WarehouseType.GENERAL, true);

        assertThatThrownBy(() -> service.createWarehouse(cmd))
                .isInstanceOf(WarehouseNotFoundException.class)
                .hasMessageContaining("Plant not found");
    }

    @Test
    @DisplayName("createLocation: creates storage location successfully")
    void createLocationSuccess() {
        when(warehouseRepository.existsById(warehouseId)).thenReturn(true);
        when(storageLocationRepository.findByWarehouseIdAndCode(warehouseId, "LOC-A1")).thenReturn(Optional.empty());
        when(storageLocationRepository.save(any(StorageLocation.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateStorageLocationCommand cmd = new CreateStorageLocationCommand(warehouseId, "LOC-A1", "Estante A1", true);
        StorageLocationDetail detail = service.createLocation(cmd);

        assertThat(detail).isNotNull();
        assertThat(detail.code()).isEqualTo("LOC-A1");
        assertThat(detail.name()).isEqualTo("Estante A1");
        assertThat(detail.active()).isTrue();
    }

    @Test
    @DisplayName("createLocation: throws when code exists in warehouse")
    void createLocationDuplicateCodeThrows() {
        when(warehouseRepository.existsById(warehouseId)).thenReturn(true);
        StorageLocation existing = new StorageLocation(UUID.randomUUID(), warehouseId, "LOC-A1", "Estante", true, Instant.now(clock), Instant.now(clock));
        when(storageLocationRepository.findByWarehouseIdAndCode(warehouseId, "LOC-A1")).thenReturn(Optional.of(existing));

        CreateStorageLocationCommand cmd = new CreateStorageLocationCommand(warehouseId, "LOC-A1", "Estante A1", true);

        assertThatThrownBy(() -> service.createLocation(cmd))
                .isInstanceOf(InvalidWarehouseContextException.class)
                .hasMessageContaining("Location code already exists in warehouse");
    }

    @Test
    @DisplayName("createLocation: throws when warehouse does not exist")
    void createLocationNonExistentWarehouseThrows() {
        when(warehouseRepository.existsById(warehouseId)).thenReturn(false);

        CreateStorageLocationCommand cmd = new CreateStorageLocationCommand(warehouseId, "LOC-A1", "Estante A1", true);

        assertThatThrownBy(() -> service.createLocation(cmd))
                .isInstanceOf(WarehouseNotFoundException.class)
                .hasMessageContaining("Warehouse not found");
    }
}
