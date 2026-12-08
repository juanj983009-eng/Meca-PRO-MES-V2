package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse, UUID> {

    Optional<Warehouse> findByPlantIdAndCode(UUID plantId, String code);

    boolean existsByPlantIdAndCode(UUID plantId, String code);

    List<Warehouse> findByPlantId(UUID plantId);

    List<Warehouse> findByPlantIdAndActiveTrue(UUID plantId);
}
