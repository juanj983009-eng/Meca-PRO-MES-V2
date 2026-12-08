package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.quality.domain.HpQualityState;

import java.math.BigDecimal;
import java.util.UUID;

public record HpQualitySummary(
        UUID hpId,
        String hpCode,
        BigDecimal plannedQty,
        HpQualityState qualityState,
        BigDecimal totalReleasedQty,
        BigDecimal totalScrapQty,
        BigDecimal pendingInspectionQty,
        UUID activeInspectionId,
        int inspectionsCount,
        BigDecimal pendingNonConformityQty,
        BigDecimal pendingDispositionQty,
        UUID activeReworkCycleId,
        OperationStatus activeReworkOperationStatus,
        int reworkCyclesCount
) {}
