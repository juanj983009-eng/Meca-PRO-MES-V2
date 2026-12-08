package com.mecapro.mes.production.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelWorkOrderRequest(
        @NotBlank(message = "Cancellation reason is required")
        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {}
