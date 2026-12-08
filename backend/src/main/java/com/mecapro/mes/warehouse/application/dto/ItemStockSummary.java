package com.mecapro.mes.warehouse.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemStockSummary(
        UUID itemId,
        String itemCode,
        String itemName,
        String unitOfMeasure,
        BigDecimal totalQuantity,
        BigDecimal minStock,
        boolean isLowStock,
        int balancesCount
) {
}
