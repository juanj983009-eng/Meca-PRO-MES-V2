package com.mecapro.mes.sig.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SigRiskAssessmentJpaRepository extends JpaRepository<SigRiskAssessmentJpaEntity, UUID> {

    @Query("SELECT a FROM SigRiskAssessmentJpaEntity a WHERE a.companyId = :companyId AND a.plantId = :plantId " +
            "AND ((:areaId IS NULL AND a.areaId IS NULL) OR a.areaId = :areaId) " +
            "AND a.code = :code AND a.revisionNumber = :revisionNumber")
    Optional<SigRiskAssessmentJpaEntity> findByLogicalIdentityAndRevision(
            @Param("companyId") UUID companyId,
            @Param("plantId") UUID plantId,
            @Param("areaId") UUID areaId,
            @Param("code") String code,
            @Param("revisionNumber") int revisionNumber
    );

    @Query("SELECT a FROM SigRiskAssessmentJpaEntity a WHERE a.companyId = :companyId AND a.plantId = :plantId " +
            "AND ((:areaId IS NULL AND a.areaId IS NULL) OR a.areaId = :areaId) " +
            "AND a.code = :code AND a.status = 'ACTIVE'")
    Optional<SigRiskAssessmentJpaEntity> findActiveByLogicalIdentity(
            @Param("companyId") UUID companyId,
            @Param("plantId") UUID plantId,
            @Param("areaId") UUID areaId,
            @Param("code") String code
    );

    List<SigRiskAssessmentJpaEntity> findByCompanyIdAndPlantId(UUID companyId, UUID plantId);

    List<SigRiskAssessmentJpaEntity> findByCompanyId(UUID companyId);

    List<SigRiskAssessmentJpaEntity> findByPlantId(UUID plantId);

    List<SigRiskAssessmentJpaEntity> findByAreaId(UUID areaId);

    List<SigRiskAssessmentJpaEntity> findByCompanyIdAndPlantIdAndAreaId(UUID companyId, UUID plantId, UUID areaId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM SigRiskAssessmentJpaEntity a WHERE a.id = :id")
    Optional<SigRiskAssessmentJpaEntity> findByIdForUpdate(@Param("id") UUID id);
}
