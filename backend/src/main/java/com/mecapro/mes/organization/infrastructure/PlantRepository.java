package com.mecapro.mes.organization.infrastructure;

import com.mecapro.mes.organization.domain.Plant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlantRepository extends JpaRepository<Plant, UUID> {
    List<Plant> findByCompanyId(UUID companyId);
    List<Plant> findByIdIn(Collection<UUID> ids);
    List<Plant> findByCompanyIdIn(Collection<UUID> companyIds);
    Optional<Plant> findByCompanyIdAndCode(UUID companyId, String code);
}
