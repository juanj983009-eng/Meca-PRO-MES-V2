package com.mecapro.mes.warehouse.application.dto;

import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ItemDetail(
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
    public static ItemDetail fromEntity(Item item) {
        return new ItemDetail(
                item.getId(),
                item.getCompanyId(),
                item.getCode(),
                item.getName(),
                item.getDescription(),
                item.getItemType(),
                item.getUnitOfMeasure(),
                item.isLotTracked(),
                item.getMinStock(),
                item.isActive(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
