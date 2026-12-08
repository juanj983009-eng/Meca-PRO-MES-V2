package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigEventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SigEventJpaRepository extends JpaRepository<SigEventJpaEntity, UUID> {

    List<SigEventJpaEntity> findByCompanyId(UUID companyId);

    List<SigEventJpaEntity> findByPlantId(UUID plantId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT e FROM SigEventJpaEntity e WHERE e.id = :id")
    java.util.Optional<SigEventJpaEntity> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    List<SigEventJpaEntity> findByPlantIdAndStatus(UUID plantId, SigEventStatus status);

    List<SigEventJpaEntity> findByAreaId(UUID areaId);

    List<SigEventJpaEntity> findByCompanyIdAndPlantId(UUID companyId, UUID plantId);

    List<SigEventJpaEntity> findByCompanyIdAndPlantIdAndAreaId(UUID companyId, UUID plantId, UUID areaId);
}
