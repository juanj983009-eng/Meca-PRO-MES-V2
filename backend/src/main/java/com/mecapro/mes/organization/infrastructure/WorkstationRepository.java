package com.mecapro.mes.organization.infrastructure;

import com.mecapro.mes.organization.domain.Workstation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkstationRepository extends JpaRepository<Workstation, UUID> {
    List<Workstation> findByAreaId(UUID areaId);
    List<Workstation> findByAreaIdIn(Collection<UUID> areaIds);
    List<Workstation> findByAreaPlantIdIn(Collection<UUID> plantIds);
    Optional<Workstation> findByAreaIdAndCode(UUID areaId, String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Workstation w WHERE w.id = :id")
    Optional<Workstation> findByIdForUpdate(@Param("id") UUID id);
}
