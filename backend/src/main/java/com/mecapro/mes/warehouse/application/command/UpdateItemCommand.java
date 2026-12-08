package com.mecapro.mes.warehouse.application.command;

import com.mecapro.mes.warehouse.domain.ItemType;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record UpdateItemCommand(
        UUID itemId,
        UUID companyId,
        String code,
        String name,
        String description,
        ItemType itemType,
        String unitOfMeasure,
        boolean lotTracked,
        BigDecimal minStock,
        boolean active
) {
    public UpdateItemCommand {
        Objects.requireNonNull(itemId, "itemId must not be null");
        Objects.requireNonNull(companyId, "companyId must not be null");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(itemType, "itemType must not be null");
        if (unitOfMeasure == null || unitOfMeasure.isBlank()) {
            throw new IllegalArgumentException("unitOfMeasure must not be blank");
        }
        if (minStock != null && minStock.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("minStock must not be negative");
        }
    }
}
