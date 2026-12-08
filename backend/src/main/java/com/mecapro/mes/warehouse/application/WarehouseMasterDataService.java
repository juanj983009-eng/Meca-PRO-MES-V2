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
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.domain.WarehouseType;
import com.mecapro.mes.warehouse.domain.exception.InvalidWarehouseContextException;
import com.mecapro.mes.warehouse.domain.exception.ItemNotFoundException;
import com.mecapro.mes.warehouse.domain.exception.WarehouseNotFoundException;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class WarehouseMasterDataService {

    private final ItemRepository itemRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final Clock clock;

    public WarehouseMasterDataService(
            ItemRepository itemRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository storageLocationRepository,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            Clock clock
    ) {
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.storageLocationRepository = Objects.requireNonNull(storageLocationRepository, "storageLocationRepository must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public ItemDetail createItem(CreateItemCommand command) {
        Objects.requireNonNull(command, "command must not be null");

        if (!companyRepository.existsById(command.companyId())) {
            throw new InvalidWarehouseContextException("Company not found: " + command.companyId());
        }

        String trimmedCode = command.code().trim();
        if (itemRepository.findByCompanyIdAndCode(command.companyId(), trimmedCode).isPresent()) {
            throw new InvalidWarehouseContextException("Item code already exists in company: " + trimmedCode);
        }

        Instant now = Instant.now(clock);
        Item item = new Item(
                UUID.randomUUID(),
                command.companyId(),
                trimmedCode,
                command.name().trim(),
                command.description(),
                command.itemType(),
                command.unitOfMeasure().trim(),
                command.lotTracked(),
                command.minStock(),
                command.active(),
                now,
                now
        );

        Item saved = itemRepository.save(item);
        return ItemDetail.fromEntity(saved);
    }

    public ItemDetail updateItem(UpdateItemCommand command) {
        Objects.requireNonNull(command, "command must not be null");

        Item item = itemRepository.findById(command.itemId())
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + command.itemId()));

        if (!item.getCompanyId().equals(command.companyId())) {
            throw new InvalidWarehouseContextException("Item does not belong to authorized company");
        }

        // Structural immutability checks
        if (command.lotTracked() != item.isLotTracked()) {
            throw new InvalidWarehouseContextException("Modifying lotTracked is not permitted for existing items");
        }
        if (command.itemType() != item.getItemType()) {
            throw new InvalidWarehouseContextException("Modifying itemType is not permitted for existing items");
        }
        if (!item.getUnitOfMeasure().equalsIgnoreCase(command.unitOfMeasure().trim())) {
            throw new InvalidWarehouseContextException("Modifying unitOfMeasure is not permitted for existing items");
        }

        String newCode = command.code().trim();
        if (!item.getCode().equalsIgnoreCase(newCode)) {
            var existingWithSameCode = itemRepository.findByCompanyIdAndCode(command.companyId(), newCode);
            if (existingWithSameCode.isPresent() && !existingWithSameCode.get().getId().equals(item.getId())) {
                throw new InvalidWarehouseContextException("Item code already exists in company: " + newCode);
            }
            item.setCode(newCode);
        }

        item.setName(command.name().trim());
        item.setDescription(command.description());
        item.setMinStock(command.minStock());
        item.setActive(command.active());
        item.setUpdatedAt(Instant.now(clock));

        Item saved = itemRepository.save(item);
        return ItemDetail.fromEntity(saved);
    }

    public WarehouseDetail createWarehouse(CreateWarehouseCommand command) {
        Objects.requireNonNull(command, "command must not be null");

        if (!plantRepository.existsById(command.plantId())) {
            throw new WarehouseNotFoundException("Plant not found: " + command.plantId());
        }

        String trimmedCode = command.code().trim();
        if (warehouseRepository.findByPlantIdAndCode(command.plantId(), trimmedCode).isPresent()) {
            throw new InvalidWarehouseContextException("Warehouse code already exists in plant: " + trimmedCode);
        }

        Instant now = Instant.now(clock);
        WarehouseType type = command.warehouseType() != null ? command.warehouseType() : WarehouseType.GENERAL;
        boolean active = command.active() == null || command.active();

        Warehouse warehouse = new Warehouse(
                UUID.randomUUID(),
                command.plantId(),
                trimmedCode,
                command.name().trim(),
                type,
                active,
                now,
                now
        );

        Warehouse saved = warehouseRepository.save(warehouse);
        return WarehouseDetail.fromEntity(saved);
    }

    public StorageLocationDetail createLocation(CreateStorageLocationCommand command) {
        Objects.requireNonNull(command, "command must not be null");

        if (!warehouseRepository.existsById(command.warehouseId())) {
            throw new WarehouseNotFoundException("Warehouse not found: " + command.warehouseId());
        }

        String trimmedCode = command.code().trim();
        if (storageLocationRepository.findByWarehouseIdAndCode(command.warehouseId(), trimmedCode).isPresent()) {
            throw new InvalidWarehouseContextException("Location code already exists in warehouse: " + trimmedCode);
        }

        Instant now = Instant.now(clock);
        boolean active = command.active() == null || command.active();

        StorageLocation location = new StorageLocation(
                UUID.randomUUID(),
                command.warehouseId(),
                trimmedCode,
                command.name().trim(),
                active,
                now,
                now
        );

        StorageLocation saved = storageLocationRepository.save(location);
        return StorageLocationDetail.fromEntity(saved);
    }
}
