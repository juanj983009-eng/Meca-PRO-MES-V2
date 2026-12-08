package com.mecapro.mes.warehouse.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record StockBalanceDetail(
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
    public StockBalanceDetail(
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
            BigDecimal availableQty
    ) {
        this(id, itemId, itemCode, itemName, storageLocationId, storageLocationCode, warehouseId, warehouseCode, lotId, lotNumber, quantity, availableQty, false);
    }
}
