package com.mecapro.mes.quality.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record StartInspectionRequest(
        @NotNull(message = "hpId must not be null")
        UUID hpId
) {}
