package com.mecapro.mes.resources.infrastructure;

import com.mecapro.mes.resources.domain.MachineAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MachineAssignmentRepository extends JpaRepository<MachineAssignment, UUID> {
    @EntityGraph(attributePaths = {"machine", "workstation", "workstation.area", "workstation.area.plant"})
    Optional<MachineAssignment> findByMachineIdAndValidToIsNull(UUID machineId);

    @EntityGraph(attributePaths = {"machine", "workstation", "workstation.area", "workstation.area.plant"})
    Optional<MachineAssignment> findByWorkstationIdAndValidToIsNull(UUID workstationId);

    @EntityGraph(attributePaths = {"machine", "workstation", "workstation.area", "workstation.area.plant"})
    List<MachineAssignment> findByMachineIdOrderByValidFromDesc(UUID machineId);

    @EntityGraph(attributePaths = {"machine", "workstation", "workstation.area", "workstation.area.plant"})
    List<MachineAssignment> findByWorkstationIdOrderByValidFromDesc(UUID workstationId);
}
