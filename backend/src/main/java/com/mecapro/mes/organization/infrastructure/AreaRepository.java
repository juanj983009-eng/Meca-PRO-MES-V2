package com.mecapro.mes.organization.infrastructure;

import com.mecapro.mes.organization.domain.Area;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AreaRepository extends JpaRepository<Area, UUID> {
    List<Area> findByPlantId(UUID plantId);
    List<Area> findByPlantIdIn(Collection<UUID> plantIds);
    Optional<Area> findByPlantIdAndCode(UUID plantId, String code);
}
