package com.mecapro.mes.sig.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SigPpeDefinitionJpaRepository extends JpaRepository<SigPpeDefinitionJpaEntity, UUID> {

    Optional<SigPpeDefinitionJpaEntity> findByCompanyIdAndItemId(UUID companyId, UUID itemId);

    List<SigPpeDefinitionJpaEntity> findByCompanyId(UUID companyId);

    boolean existsByCompanyIdAndItemId(UUID companyId, UUID itemId);
}
