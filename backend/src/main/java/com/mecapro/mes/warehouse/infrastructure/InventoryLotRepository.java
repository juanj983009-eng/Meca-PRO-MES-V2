package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.InventoryLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryLotRepository extends JpaRepository<InventoryLot, UUID> {

    Optional<InventoryLot> findByItemIdAndLotNumber(UUID itemId, String lotNumber);

    boolean existsByItemIdAndLotNumber(UUID itemId, String lotNumber);

    List<InventoryLot> findByItemId(UUID itemId);

    List<InventoryLot> findByHpId(UUID hpId);

    Optional<InventoryLot> findByItemIdAndHpId(UUID itemId, UUID hpId);

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key1, :key2)) AS locked", nativeQuery = true)
    Integer acquireAdvisoryLock(@Param("key1") int key1, @Param("key2") int key2);

    @Query("SELECT MAX(l.lotNumber) FROM InventoryLot l WHERE l.itemId = :itemId AND l.lotNumber LIKE :prefixPattern")
    Optional<String> findMaxLotNumberByItemIdAndPrefix(@Param("itemId") UUID itemId, @Param("prefixPattern") String prefixPattern);
}
