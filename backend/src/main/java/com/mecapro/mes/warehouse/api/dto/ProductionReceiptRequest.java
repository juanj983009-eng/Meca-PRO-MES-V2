package com.mecapro.mes.warehouse.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ProductionReceiptRequest(
        @NotNull UUID qualityReleaseId,
        @NotNull UUID destinationLocationId,
        @Size(max = 500) String notes
) {}
