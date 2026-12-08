package com.mecapro.mes.resources.infrastructure;

import com.mecapro.mes.resources.domain.DeviceAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeviceAssignmentRepository extends JpaRepository<DeviceAssignment, UUID> {
    @EntityGraph(attributePaths = {"device", "workstation", "workstation.area", "workstation.area.plant"})
    Optional<DeviceAssignment> findByDeviceIdAndValidToIsNull(UUID deviceId);

    @EntityGraph(attributePaths = {"device", "workstation", "workstation.area", "workstation.area.plant"})
    Optional<DeviceAssignment> findByWorkstationIdAndValidToIsNull(UUID workstationId);

    @EntityGraph(attributePaths = {"device", "workstation", "workstation.area", "workstation.area.plant"})
    List<DeviceAssignment> findByDeviceIdOrderByValidFromDesc(UUID deviceId);

    @EntityGraph(attributePaths = {"device", "workstation", "workstation.area", "workstation.area.plant"})
    List<DeviceAssignment> findByWorkstationIdOrderByValidFromDesc(UUID workstationId);
}
