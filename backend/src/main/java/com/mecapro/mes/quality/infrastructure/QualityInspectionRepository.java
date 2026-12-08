package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.QualityInspection;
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
public interface QualityInspectionRepository extends JpaRepository<QualityInspection, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM QualityInspection i WHERE i.id = :id")
    Optional<QualityInspection> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT i FROM QualityInspection i JOIN FETCH i.hp JOIN FETCH i.lastExecution JOIN FETCH i.inspectorUser LEFT JOIN FETCH i.reworkCycle WHERE i.hp.id = :hpId AND i.status = 'IN_PROGRESS'")
    Optional<QualityInspection> findActiveByHpId(@Param("hpId") UUID hpId);

    @Query("SELECT COUNT(i) > 0 FROM QualityInspection i WHERE i.hp.id = :hpId AND i.status = 'IN_PROGRESS'")
    boolean existsActiveByHpId(@Param("hpId") UUID hpId);

    @Query("SELECT i FROM QualityInspection i JOIN FETCH i.hp JOIN FETCH i.lastExecution JOIN FETCH i.inspectorUser LEFT JOIN FETCH i.reworkCycle WHERE i.hp.id = :hpId ORDER BY i.startedAt ASC")
    List<QualityInspection> findByHpIdOrderByStartedAtAsc(@Param("hpId") UUID hpId);

    @Query("SELECT i FROM QualityInspection i JOIN FETCH i.hp JOIN FETCH i.lastExecution JOIN FETCH i.inspectorUser LEFT JOIN FETCH i.reworkCycle WHERE i.hp.id = :hpId ORDER BY i.startedAt DESC")
    List<QualityInspection> findByHpIdOrderByStartedAtDesc(@Param("hpId") UUID hpId);

    @Query("SELECT i FROM QualityInspection i JOIN FETCH i.hp JOIN FETCH i.lastExecution JOIN FETCH i.inspectorUser LEFT JOIN FETCH i.reworkCycle WHERE i.id = :id")
    Optional<QualityInspection> findByIdWithDetails(@Param("id") UUID id);

    @Query("SELECT i FROM QualityInspection i JOIN FETCH i.hp JOIN FETCH i.lastExecution JOIN FETCH i.inspectorUser LEFT JOIN FETCH i.reworkCycle WHERE i.reworkCycle.id = :reworkCycleId")
    Optional<QualityInspection> findByReworkCycleId(@Param("reworkCycleId") UUID reworkCycleId);

    boolean existsByReworkCycleId(UUID reworkCycleId);
}
