package com.mecapro.mes.production.api;

import com.mecapro.mes.production.api.dto.CreateCustomerRequest;
import com.mecapro.mes.production.api.dto.CustomerDto;
import com.mecapro.mes.production.api.dto.UpdateCustomerRequest;
import com.mecapro.mes.production.application.CustomerService;
import com.mecapro.mes.production.application.ProductionAuthorizationService;
import com.mecapro.mes.production.domain.Customer;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class CustomerController {

    private final CustomerService customerService;
    private final ProductionAuthorizationService authorizationService;

    public CustomerController(
            CustomerService customerService,
            ProductionAuthorizationService authorizationService) {
        this.customerService = customerService;
        this.authorizationService = authorizationService;
    }

    @GetMapping("/api/v1/companies/{companyId}/customers")
    public ResponseEntity<List<CustomerDto>> listCustomersByCompany(
            @PathVariable("companyId") UUID companyId,
            Authentication auth) {

        authorizationService.authorizeCompanyForCustomer(auth, companyId, "CLIENTE_VER", false);
        List<CustomerDto> customers = customerService.findByCompanyId(companyId).stream()
                .map(CustomerDto::from)
                .toList();
        return ResponseEntity.ok(customers);
    }

    @PostMapping("/api/v1/companies/{companyId}/customers")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<CustomerDto> createCustomer(
            @PathVariable("companyId") UUID companyId,
            @Valid @RequestBody CreateCustomerRequest request,
            Authentication auth) {

        authorizationService.authorizeCompanyForCustomer(auth, companyId, "CLIENTE_GESTIONAR", true);
        Customer created = customerService.createCustomer(
                companyId,
                request.code(),
                request.name(),
                request.taxId()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(CustomerDto.from(created));
    }

    @GetMapping("/api/v1/customers/{customerId}")
    public ResponseEntity<CustomerDto> getCustomer(
            @PathVariable("customerId") UUID customerId,
            Authentication auth) {

        Customer customer = authorizationService.authorizeCustomer(auth, customerId, "CLIENTE_VER", false);
        return ResponseEntity.ok(CustomerDto.from(customer));
    }

    @PatchMapping("/api/v1/customers/{customerId}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<CustomerDto> updateCustomer(
            @PathVariable("customerId") UUID customerId,
            @Valid @RequestBody UpdateCustomerRequest request,
            Authentication auth) {

        Customer customer = authorizationService.authorizeCustomer(auth, customerId, "CLIENTE_GESTIONAR", true);
        authorizationService.authorizeCompanyForCustomer(auth, customer.getCompany().getId(), "CLIENTE_GESTIONAR", true);

        Customer updated = customerService.updateCustomer(
                customerId,
                request.name(),
                request.taxId(),
                request.status()
        );
        return ResponseEntity.ok(CustomerDto.from(updated));
    }
}
