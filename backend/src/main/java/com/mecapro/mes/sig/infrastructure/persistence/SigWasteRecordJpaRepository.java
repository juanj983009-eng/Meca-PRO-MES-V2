package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigWasteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SigWasteRecordJpaRepository extends JpaRepository<SigWasteRecordJpaEntity, UUID> {

    List<SigWasteRecordJpaEntity> findByCompanyId(UUID companyId);

    List<SigWasteRecordJpaEntity> findByCompanyIdAndPlantId(UUID companyId, UUID plantId);

    List<SigWasteRecordJpaEntity> findByPlantId(UUID plantId);

    List<SigWasteRecordJpaEntity> findByPlantIdAndStatus(UUID plantId, SigWasteStatus status);

    List<SigWasteRecordJpaEntity> findByWasteTypeId(UUID wasteTypeId);

    List<SigWasteRecordJpaEntity> findByAreaId(UUID areaId);

    List<SigWasteRecordJpaEntity> findByCompanyIdAndPlantIdAndAreaId(UUID companyId, UUID plantId, UUID areaId);
}
