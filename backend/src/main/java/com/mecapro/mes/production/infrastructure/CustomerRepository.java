package com.mecapro.mes.production.infrastructure;

import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.CustomerStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByCompanyIdAndCode(UUID companyId, String code);

    List<Customer> findByCompanyIdAndStatus(UUID companyId, CustomerStatus status);

    List<Customer> findByCompanyId(UUID companyId);

    boolean existsByCompanyIdAndCode(UUID companyId, String code);
}
