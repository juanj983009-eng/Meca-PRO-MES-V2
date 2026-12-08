package com.mecapro.mes.warehouse.application.dto;

import com.mecapro.mes.warehouse.domain.InventoryLot;

import java.time.Instant;
import java.util.UUID;

public record InventoryLotDetail(
        UUID id,
        UUID itemId,
        String lotNumber,
        String supplierLot,
        UUID hpId,
        Instant createdAt
) {
    public static InventoryLotDetail fromEntity(InventoryLot lot) {
        return new InventoryLotDetail(
                lot.getId(),
                lot.getItemId(),
                lot.getLotNumber(),
                lot.getSupplierLot(),
                lot.getHpId(),
                lot.getCreatedAt()
        );
    }
}
