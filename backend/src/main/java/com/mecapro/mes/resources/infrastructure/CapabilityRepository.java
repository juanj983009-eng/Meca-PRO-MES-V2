package com.mecapro.mes.resources.infrastructure;

import com.mecapro.mes.resources.domain.Capability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CapabilityRepository extends JpaRepository<Capability, UUID> {
    Optional<Capability> findByCode(String code);
    List<Capability> findByIdIn(Collection<UUID> ids);
    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM app.capabilities ORDER BY code COLLATE \"C\" ASC", nativeQuery = true)
    List<Capability> findAllByOrderByCodeAsc();
}
