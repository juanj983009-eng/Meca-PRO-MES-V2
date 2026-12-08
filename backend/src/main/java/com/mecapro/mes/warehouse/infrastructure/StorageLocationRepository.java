package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.StorageLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StorageLocationRepository extends JpaRepository<StorageLocation, UUID> {

    Optional<StorageLocation> findByWarehouseIdAndCode(UUID warehouseId, String code);

    boolean existsByWarehouseIdAndCode(UUID warehouseId, String code);

    List<StorageLocation> findByWarehouseId(UUID warehouseId);

    List<StorageLocation> findByWarehouseIdAndActiveTrue(UUID warehouseId);
}
