package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.InventoryMovementLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InventoryMovementLineRepository extends JpaRepository<InventoryMovementLine, UUID> {

    List<InventoryMovementLine> findByMovementIdOrderByLineNumberAsc(UUID movementId);

    List<InventoryMovementLine> findByItemId(UUID itemId);

    List<InventoryMovementLine> findByLotId(UUID lotId);
}
