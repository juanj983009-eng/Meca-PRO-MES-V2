package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.HpQualityState;
import com.mecapro.mes.quality.domain.InspectionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QualityQueueItem(
        UUID hpId,
        String hpCode,
        UUID workOrderId,
        String workOrderCode,
        UUID plantId,
        String plantName,
        BigDecimal plannedQty,
        InspectionType pendingInspectionType,
        HpQualityState qualityState,
        UUID activeInspectionId,
        Instant productionCompletedAt
) {}
