package com.mecapro.mes.sig.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SigPpeAssignmentJpaRepository extends JpaRepository<SigPpeAssignmentJpaEntity, UUID> {

    List<SigPpeAssignmentJpaEntity> findByCompanyIdAndWorkerId(UUID companyId, UUID workerId);

    List<SigPpeAssignmentJpaEntity> findByCompanyId(UUID companyId);

    List<SigPpeAssignmentJpaEntity> findByWorkerId(UUID workerId);

    Optional<SigPpeAssignmentJpaEntity> findByWarehouseMovementId(UUID warehouseMovementId);

    boolean existsByWarehouseMovementId(UUID warehouseMovementId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT a FROM SigPpeAssignmentJpaEntity a WHERE a.id = :id")
    Optional<SigPpeAssignmentJpaEntity> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
