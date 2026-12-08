package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ReportFailureRequest(
        @NotNull(message = "machineId is required")
        UUID machineId,
        UUID plantId,
        UUID operationExecutionId,
        UUID downtimeEventId,
        @NotBlank(message = "symptomDescription is required")
        @Size(max = 500, message = "symptomDescription cannot exceed 500 characters")
        String symptomDescription,
        @NotNull(message = "category is required")
        FailureCategory category,
        @NotNull(message = "severity is required")
        FailureSeverity severity,
        Boolean requiresMachineBlocking
) {
}
