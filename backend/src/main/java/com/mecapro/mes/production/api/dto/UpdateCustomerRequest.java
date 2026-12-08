package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.CustomerStatus;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @Size(max = 255, message = "name must not exceed 255 characters")
        String name,

        @Size(max = 32, message = "taxId must not exceed 32 characters")
        String taxId,

        CustomerStatus status
) {}
