package com.mecapro.mes.warehouse.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductionConsumptionRequest(
        @NotNull UUID hpId,
        @NotNull UUID itemId,
        @NotNull UUID sourceLocationId,
        UUID lotId,
        @NotNull @Positive BigDecimal quantity,
        @Size(max = 500) String notes
) {}
