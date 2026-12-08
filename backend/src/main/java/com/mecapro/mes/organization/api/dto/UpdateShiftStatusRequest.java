package com.mecapro.mes.organization.api.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateShiftStatusRequest(
        @NotNull Boolean active
) {}
