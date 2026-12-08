package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.ItemDetail;
import com.mecapro.mes.warehouse.domain.ItemType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ItemResponse(
        UUID id,
        UUID companyId,
        String code,
        String name,
        String description,
        ItemType itemType,
        String unitOfMeasure,
        boolean lotTracked,
        BigDecimal minStock,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static ItemResponse from(ItemDetail d) {
        return new ItemResponse(
                d.id(),
                d.companyId(),
                d.code(),
                d.name(),
                d.description(),
                d.itemType(),
                d.unitOfMeasure(),
                d.lotTracked(),
                d.minStock(),
                d.active(),
                d.createdAt(),
                d.updatedAt()
        );
    }
}
