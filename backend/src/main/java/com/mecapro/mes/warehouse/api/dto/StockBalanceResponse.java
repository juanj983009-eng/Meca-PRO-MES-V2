package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.StockBalanceDetail;

import java.math.BigDecimal;
import java.util.UUID;

public record StockBalanceResponse(
        UUID id,
        UUID itemId,
        String itemCode,
        String itemName,
        UUID storageLocationId,
        String storageLocationCode,
        UUID warehouseId,
        String warehouseCode,
        UUID lotId,
        String lotNumber,
        BigDecimal quantity,
        BigDecimal availableQty,
        Boolean lowStock
) {
    public static StockBalanceResponse from(StockBalanceDetail d) {
        return from(d, d.lowStock());
    }

    public static StockBalanceResponse from(StockBalanceDetail d, Boolean lowStock) {
        return new StockBalanceResponse(
                d.id(),
                d.itemId(),
                d.itemCode(),
                d.itemName(),
                d.storageLocationId(),
                d.storageLocationCode(),
                d.warehouseId(),
                d.warehouseCode(),
                d.lotId(),
                d.lotNumber(),
                d.quantity(),
                d.availableQty(),
                lowStock
        );
    }
}
