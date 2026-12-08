package com.mecapro.mes.production.application;

import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.CustomerStatus;
import com.mecapro.mes.production.domain.exception.InvalidSequenceException;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CompanyRepository companyRepository;

    public CustomerService(CustomerRepository customerRepository, CompanyRepository companyRepository) {
        this.customerRepository = customerRepository;
        this.companyRepository = companyRepository;
    }

    public Customer createCustomer(UUID companyId, String code, String name, String taxId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + companyId));

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Customer code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Customer name must not be blank");
        }

        if (customerRepository.existsByCompanyIdAndCode(companyId, code.trim())) {
            throw new InvalidSequenceException("Customer code already exists in company: " + code);
        }

        Instant now = Instant.now();
        Customer customer = new Customer(
                UUID.randomUUID(),
                company,
                code.trim(),
                name.trim(),
                taxId != null ? taxId.trim() : null,
                CustomerStatus.ACTIVE,
                now,
                now
        );
        return customerRepository.save(customer);
    }

    public Customer updateCustomer(UUID customerId, String name, String taxId, CustomerStatus status) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found: " + customerId));

        if (name != null && !name.isBlank()) {
            customer.setName(name.trim());
        }
        if (taxId != null) {
            customer.setTaxId(taxId.trim());
        }
        if (status != null) {
            customer.setStatus(status);
        }
        customer.setUpdatedAt(Instant.now());
        return customerRepository.save(customer);
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findById(UUID customerId) {
        return customerRepository.findById(customerId);
    }

    @Transactional(readOnly = true)
    public Customer getById(UUID customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found: " + customerId));
    }

    @Transactional(readOnly = true)
    public List<Customer> findByCompanyId(UUID companyId) {
        return customerRepository.findByCompanyId(companyId);
    }
}
