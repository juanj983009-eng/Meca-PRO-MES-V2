package com.mecapro.mes.resources.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignWorkstationRequest(
    @NotNull UUID workstationId,
    @NotBlank String reason
) {}
