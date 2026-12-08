package com.mecapro.mes.sig.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SigWasteTypeJpaRepository extends JpaRepository<SigWasteTypeJpaEntity, UUID> {

    Optional<SigWasteTypeJpaEntity> findByCompanyIdAndCode(UUID companyId, String code);

    List<SigWasteTypeJpaEntity> findByCompanyId(UUID companyId);

    boolean existsByCompanyIdAndCode(UUID companyId, String code);
}
