package com.mecapro.mes.resources.infrastructure;

import com.mecapro.mes.resources.domain.Machine;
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
public interface MachineRepository extends JpaRepository<Machine, UUID> {
    List<Machine> findByCompanyId(UUID companyId);
    List<Machine> findByCompanyIdIn(Collection<UUID> companyIds);
    Optional<Machine> findByCompanyIdAndCode(UUID companyId, String code);

    @Query("""
        SELECT m FROM Machine m
        JOIN MachineAssignment ma ON ma.machine = m
        WHERE ma.validTo IS NULL
          AND ma.workstation.area.plant.id IN :plantIds
    """)
    List<Machine> findActiveByPlantIds(@Param("plantIds") Collection<UUID> plantIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Machine m WHERE m.id = :id")
    Optional<Machine> findByIdForUpdate(@Param("id") UUID id);
}
