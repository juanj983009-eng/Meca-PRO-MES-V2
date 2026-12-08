package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.QualityRelease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface QualityReleaseRepository extends JpaRepository<QualityRelease, UUID> {

    @Query("SELECT r FROM QualityRelease r JOIN FETCH r.inspection JOIN FETCH r.hp JOIN FETCH r.releasedByUser WHERE r.inspection.id = :inspectionId")
    Optional<QualityRelease> findByInspectionId(@Param("inspectionId") UUID inspectionId);

    @Query("SELECT COUNT(r) > 0 FROM QualityRelease r WHERE r.inspection.id = :inspectionId")
    boolean existsByInspectionId(@Param("inspectionId") UUID inspectionId);

    @Query("SELECT r FROM QualityRelease r JOIN FETCH r.inspection JOIN FETCH r.hp JOIN FETCH r.releasedByUser WHERE r.hp.id = :hpId ORDER BY r.releasedAt ASC")
    List<QualityRelease> findByHpIdOrderByReleasedAtAsc(@Param("hpId") UUID hpId);

    @Query("SELECT COALESCE(SUM(r.releasedQty), 0) FROM QualityRelease r WHERE r.hp.id = :hpId")
    BigDecimal sumReleasedQtyByHpId(@Param("hpId") UUID hpId);

    @Query("SELECT r FROM QualityRelease r " +
           "JOIN FETCH r.hp hp " +
           "JOIN FETCH hp.workOrder wo " +
           "JOIN FETCH wo.plant p " +
           "WHERE p.id IN :plantIds " +
           "ORDER BY r.releasedAt ASC, r.id ASC")
    List<QualityRelease> findAllWithWorkOrderAndPlantByPlantIds(@Param("plantIds") Set<UUID> plantIds);
}
