package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.InspectionResult;
import com.mecapro.mes.quality.domain.InspectionStatus;
import com.mecapro.mes.quality.domain.InspectionType;
import com.mecapro.mes.quality.domain.QualityInspection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record QualityInspectionDetail(
        UUID id,
        UUID hpId,
        String hpCode,
        UUID lastExecutionId,
        UUID reworkCycleId,
        InspectionType inspectionType,
        InspectionStatus status,
        InspectionResult result,
        BigDecimal inspectedQty,
        BigDecimal conformingQty,
        BigDecimal nonconformingQty,
        UUID inspectorUserId,
        String inspectorUsername,
        Instant startedAt,
        Instant completedAt,
        String observations,
        List<QualityMeasurementDetail> measurements,
        QualityReleaseDetail release,
        List<NonConformityDetail> nonConformities
) {
    public static QualityInspectionDetail from(
            QualityInspection i,
            List<QualityMeasurementDetail> measurements,
            QualityReleaseDetail release,
            List<NonConformityDetail> nonConformities
    ) {
        return new QualityInspectionDetail(
                i.getId(),
                i.getHp().getId(),
                i.getHp().getCode(),
                i.getLastExecution().getId(),
                i.getReworkCycle() != null ? i.getReworkCycle().getId() : null,
                i.getInspectionType(),
                i.getStatus(),
                i.getResult(),
                i.getInspectedQty(),
                i.getConformingQty(),
                i.getNonconformingQty(),
                i.getInspectorUser().getId(),
                i.getInspectorUser().getUsername(),
                i.getStartedAt(),
                i.getCompletedAt(),
                i.getObservations(),
                measurements != null ? measurements : List.of(),
                release,
                nonConformities != null ? nonConformities : List.of()
        );
    }
}
