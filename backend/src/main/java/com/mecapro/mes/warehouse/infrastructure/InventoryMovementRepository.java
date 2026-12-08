package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    Optional<InventoryMovement> findByCompanyIdAndMovementNumber(UUID companyId, String movementNumber);

    boolean existsByMovementTypeAndReferenceTypeAndReferenceId(InventoryMovementType movementType, String referenceType, UUID referenceId);

    List<InventoryMovement> findByReferenceTypeAndReferenceId(String referenceType, UUID referenceId);

    List<InventoryMovement> findByCompanyId(UUID companyId);

    List<InventoryMovement> findByPlantId(UUID plantId);

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key1, :key2)) AS locked", nativeQuery = true)
    Integer acquireAdvisoryLock(@Param("key1") int key1, @Param("key2") int key2);

    @Query("SELECT MAX(m.movementNumber) FROM InventoryMovement m WHERE m.companyId = :companyId AND m.movementNumber LIKE :prefixPattern")
    Optional<String> findMaxMovementNumberByCompanyIdAndPrefix(@Param("companyId") UUID companyId, @Param("prefixPattern") String prefixPattern);

    @Query("SELECT m.referenceId FROM InventoryMovement m " +
           "WHERE m.movementType = :movementType " +
           "AND m.referenceType = :referenceType " +
           "AND m.referenceId IN :referenceIds")
    Set<UUID> findReceivedReferenceIds(
            @Param("movementType") InventoryMovementType movementType,
            @Param("referenceType") String referenceType,
            @Param("referenceIds") Set<UUID> referenceIds
    );
}
