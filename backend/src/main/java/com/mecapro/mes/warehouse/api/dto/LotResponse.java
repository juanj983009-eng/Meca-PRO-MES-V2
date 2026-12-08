package com.mecapro.mes.warehouse.api.dto;

import com.mecapro.mes.warehouse.application.dto.InventoryLotDetail;

import java.time.Instant;
import java.util.UUID;

public record LotResponse(
        UUID id,
        UUID itemId,
        String itemCode,
        String lotNumber,
        String supplierLot,
        UUID hpId,
        Instant createdAt
) {
    public static LotResponse from(InventoryLotDetail d, String itemCode) {
        return new LotResponse(
                d.id(),
                d.itemId(),
                itemCode,
                d.lotNumber(),
                d.supplierLot(),
                d.hpId(),
                d.createdAt()
        );
    }
}
