package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.maintenance.domain.InterventionResult;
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
public interface MaintenanceInterventionJpaRepository extends JpaRepository<MaintenanceInterventionJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM MaintenanceInterventionJpaEntity i WHERE i.id = :id")
    Optional<MaintenanceInterventionJpaEntity> findByIdForUpdate(@Param("id") UUID id);

    List<MaintenanceInterventionJpaEntity> findByFailureReportIdOrderByStartedAtAsc(UUID failureReportId);

    Optional<MaintenanceInterventionJpaEntity> findByFailureReportIdAndResult(
            UUID failureReportId, InterventionResult result
    );
}
