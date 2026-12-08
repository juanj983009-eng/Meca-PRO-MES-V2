package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
        @NotBlank(message = "code is required")
        @Size(max = 32, message = "code must not exceed 32 characters")
        String code,

        @NotBlank(message = "name is required")
        @Size(max = 255, message = "name must not exceed 255 characters")
        String name,

        @Size(max = 32, message = "taxId must not exceed 32 characters")
        String taxId
) {}
