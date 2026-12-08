package com.mecapro.mes.maintenance.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelFailureReportRequest(
        @NotBlank(message = "cancellationReason is required")
        @Size(min = 5, max = 500, message = "cancellationReason must be between 5 and 500 characters")
        String cancellationReason
) {
}
