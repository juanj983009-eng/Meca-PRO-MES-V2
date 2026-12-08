package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.StockBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StockBalanceRepository extends JpaRepository<StockBalance, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sb FROM StockBalance sb WHERE sb.itemId = :itemId AND sb.storageLocationId = :storageLocationId AND ((:lotId IS NULL AND sb.lotId IS NULL) OR (sb.lotId = :lotId))")
    Optional<StockBalance> findForUpdate(@Param("itemId") UUID itemId, @Param("storageLocationId") UUID storageLocationId, @Param("lotId") UUID lotId);

    @Query("SELECT sb FROM StockBalance sb WHERE sb.itemId = :itemId AND sb.storageLocationId = :storageLocationId AND ((:lotId IS NULL AND sb.lotId IS NULL) OR (sb.lotId = :lotId))")
    Optional<StockBalance> findByItemIdAndStorageLocationIdAndLotId(@Param("itemId") UUID itemId, @Param("storageLocationId") UUID storageLocationId, @Param("lotId") UUID lotId);

    List<StockBalance> findByItemId(UUID itemId);

    List<StockBalance> findByStorageLocationId(UUID storageLocationId);

    @Query("SELECT COALESCE(SUM(sb.quantity), 0) FROM StockBalance sb WHERE sb.itemId = :itemId")
    BigDecimal sumQuantityByItemId(@Param("itemId") UUID itemId);

    @Query("SELECT COALESCE(SUM(sb.quantity), 0) FROM StockBalance sb WHERE sb.itemId = :itemId AND sb.storageLocationId = :storageLocationId")
    BigDecimal sumQuantityByItemIdAndStorageLocationId(@Param("itemId") UUID itemId, @Param("storageLocationId") UUID storageLocationId);

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key1, :key2)) AS locked", nativeQuery = true)
    Integer acquireAdvisoryLock(@Param("key1") int key1, @Param("key2") int key2);
}
