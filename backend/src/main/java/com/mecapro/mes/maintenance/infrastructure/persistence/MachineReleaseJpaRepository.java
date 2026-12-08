package com.mecapro.mes.maintenance.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MachineReleaseJpaRepository extends JpaRepository<MachineReleaseJpaEntity, UUID> {

    Optional<MachineReleaseJpaEntity> findByFailureReportId(UUID failureReportId);

    boolean existsByFailureReportId(UUID failureReportId);

    List<MachineReleaseJpaEntity> findByMachineIdOrderByReleasedAtDesc(UUID machineId);
}
