package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.CustomerStatus;

import java.time.Instant;
import java.util.UUID;

public record CustomerDto(
        UUID id,
        UUID companyId,
        String code,
        String name,
        String taxId,
        CustomerStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static CustomerDto from(Customer c) {
        return new CustomerDto(
                c.getId(),
                c.getCompany().getId(),
                c.getCode(),
                c.getName(),
                c.getTaxId(),
                c.getStatus(),
                c.getCreatedAt(),
                c.getUpdatedAt(),
                c.getVersion()
        );
    }
}
