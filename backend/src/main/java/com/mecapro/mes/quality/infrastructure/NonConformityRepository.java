package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.NonConformityDisposition;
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
public interface NonConformityRepository extends JpaRepository<NonConformity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT nc FROM NonConformity nc WHERE nc.id = :id")
    Optional<NonConformity> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT nc.hp.id FROM NonConformity nc WHERE nc.id = :id")
    Optional<UUID> findHpIdById(@Param("id") UUID id);

    @Query("SELECT nc FROM NonConformity nc JOIN FETCH nc.inspection JOIN FETCH nc.hp JOIN FETCH nc.createdByUser LEFT JOIN FETCH nc.disposedByUser WHERE nc.inspection.id = :inspectionId ORDER BY nc.createdAt ASC")
    List<NonConformity> findByInspectionIdOrderByCreatedAtAsc(@Param("inspectionId") UUID inspectionId);

    @Query("SELECT nc FROM NonConformity nc JOIN FETCH nc.inspection JOIN FETCH nc.hp JOIN FETCH nc.createdByUser LEFT JOIN FETCH nc.disposedByUser WHERE nc.hp.id = :hpId ORDER BY nc.createdAt ASC")
    List<NonConformity> findByHpIdOrderByCreatedAtAsc(@Param("hpId") UUID hpId);

    @Query("SELECT nc FROM NonConformity nc JOIN FETCH nc.inspection JOIN FETCH nc.hp JOIN FETCH nc.createdByUser LEFT JOIN FETCH nc.disposedByUser WHERE nc.inspection.id = :inspectionId AND nc.disposition = :disposition ORDER BY nc.createdAt ASC")
    List<NonConformity> findByInspectionIdAndDisposition(@Param("inspectionId") UUID inspectionId, @Param("disposition") NonConformityDisposition disposition);

    @Query("SELECT COALESCE(SUM(nc.affectedQty), 0) FROM NonConformity nc WHERE nc.inspection.id = :inspectionId")
    BigDecimal sumAffectedQtyByInspectionId(@Param("inspectionId") UUID inspectionId);

    @Query("SELECT nc FROM NonConformity nc JOIN FETCH nc.inspection JOIN FETCH nc.hp JOIN FETCH nc.createdByUser LEFT JOIN FETCH nc.disposedByUser WHERE nc.id = :id")
    Optional<NonConformity> findByIdWithDetails(@Param("id") UUID id);
}
