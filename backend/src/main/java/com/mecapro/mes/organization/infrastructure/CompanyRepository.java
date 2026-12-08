package com.mecapro.mes.organization.infrastructure;

import com.mecapro.mes.organization.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CompanyRepository extends JpaRepository<Company, UUID> {
    Optional<Company> findByCode(String code);
    boolean existsByCode(String code);
}
