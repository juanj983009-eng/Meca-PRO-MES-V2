package com.mecapro.mes.warehouse.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PendingProductionReleaseResponse(
        UUID qualityReleaseId,
        BigDecimal releasedQty,
        Instant releasedAt,
        UUID hpId,
        String hpCode,
        UUID workOrderId,
        String workOrderCode,
        UUID itemId,
        String itemCode,
        String itemName,
        String unitOfMeasure,
        UUID plantId,
        String plantCode,
        String plantName
) {
}
