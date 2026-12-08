package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.ReworkCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReworkCycleRepository extends JpaRepository<ReworkCycle, UUID> {

    @Query("SELECT rc FROM ReworkCycle rc JOIN FETCH rc.nonConformity JOIN FETCH rc.hp JOIN FETCH rc.createdByUser WHERE rc.nonConformity.id = :nonConformityId")
    Optional<ReworkCycle> findByNonConformityId(@Param("nonConformityId") UUID nonConformityId);

    @Query("SELECT rc FROM ReworkCycle rc JOIN FETCH rc.nonConformity JOIN FETCH rc.hp JOIN FETCH rc.createdByUser WHERE rc.hp.id = :hpId ORDER BY rc.cycleNumber ASC")
    List<ReworkCycle> findByHpIdOrderByCycleNumberAsc(@Param("hpId") UUID hpId);

    @Query("SELECT rc FROM ReworkCycle rc JOIN FETCH rc.nonConformity JOIN FETCH rc.hp JOIN FETCH rc.createdByUser WHERE rc.id = :id")
    Optional<ReworkCycle> findByIdWithDetails(@Param("id") UUID id);
}
