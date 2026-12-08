package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.InspectionResult;
import com.mecapro.mes.quality.domain.InspectionStatus;
import com.mecapro.mes.quality.domain.InspectionType;
import com.mecapro.mes.quality.domain.QualityInspection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QualityInspectionHistoryItem(
        UUID id,
        UUID hpId,
        String hpCode,
        InspectionType inspectionType,
        InspectionStatus status,
        InspectionResult result,
        BigDecimal inspectedQty,
        BigDecimal conformingQty,
        BigDecimal nonconformingQty,
        UUID reworkCycleId,
        UUID lastExecutionId,
        UUID inspectorUserId,
        String inspectorUsername,
        Instant startedAt,
        Instant completedAt,
        String observations,
        boolean released
) {
    public static QualityInspectionHistoryItem from(QualityInspection i, boolean released) {
        return new QualityInspectionHistoryItem(
                i.getId(),
                i.getHp().getId(),
                i.getHp().getCode(),
                i.getInspectionType(),
                i.getStatus(),
                i.getResult(),
                i.getInspectedQty(),
                i.getConformingQty(),
                i.getNonconformingQty(),
                i.getReworkCycle() != null ? i.getReworkCycle().getId() : null,
                i.getLastExecution().getId(),
                i.getInspectorUser().getId(),
                i.getInspectorUser().getUsername(),
                i.getStartedAt(),
                i.getCompletedAt(),
                i.getObservations(),
                released
        );
    }
}
