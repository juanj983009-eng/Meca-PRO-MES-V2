package com.mecapro.mes.organization.infrastructure;

import com.mecapro.mes.organization.domain.Shift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShiftRepository extends JpaRepository<Shift, UUID> {
    List<Shift> findByCompanyId(UUID companyId);
    Optional<Shift> findByCompanyIdAndCode(UUID companyId, String code);
    List<Shift> findByCompanyIdAndActiveTrueOrderByNameAsc(UUID companyId);
}
