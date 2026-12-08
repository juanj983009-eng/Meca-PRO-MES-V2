package com.mecapro.mes.maintenance.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTechnicianRequest(
        @NotNull(message = "technicianWorkerId is required")
        UUID technicianWorkerId
) {
}
