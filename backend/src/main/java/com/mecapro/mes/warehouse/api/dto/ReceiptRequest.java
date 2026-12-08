package com.mecapro.mes.warehouse.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ReceiptRequest(
        @NotNull UUID itemId,
        @NotNull UUID destinationLocationId,
        @NotNull @Positive BigDecimal quantity,
        @Size(max = 100) String supplierLot,
        @Size(max = 500) String notes
) {}
