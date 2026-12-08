package com.mecapro.mes.maintenance.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FailureReportJpaRepository extends JpaRepository<FailureReportJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM FailureReportJpaEntity r WHERE r.id = :id")
    Optional<FailureReportJpaEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT r FROM FailureReportJpaEntity r
            WHERE r.machineId = :machineId
              AND r.requiresMachineBlocking = true
              AND r.status NOT IN (
                  com.mecapro.mes.maintenance.domain.FailureReportStatus.RESOLVED,
                  com.mecapro.mes.maintenance.domain.FailureReportStatus.CLOSED,
                  com.mecapro.mes.maintenance.domain.FailureReportStatus.CANCELLED
              )
            """)
    Optional<FailureReportJpaEntity> findActiveBlockingByMachineId(@Param("machineId") UUID machineId);

    List<FailureReportJpaEntity> findByCompanyIdOrderByReportedAtDesc(UUID companyId);

    List<FailureReportJpaEntity> findByCompanyIdAndPlantIdOrderByReportedAtDesc(UUID companyId, UUID plantId);

    List<FailureReportJpaEntity> findByCompanyIdAndPlantIdAndAreaIdOrderByReportedAtDesc(
            UUID companyId, UUID plantId, UUID areaId
    );

    List<FailureReportJpaEntity> findByMachineIdOrderByReportedAtDesc(UUID machineId);
}
