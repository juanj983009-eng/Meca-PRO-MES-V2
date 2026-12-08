package com.mecapro.mes.quality.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CompleteInspectionCommand(
        UUID inspectionId,
        BigDecimal inspectedQty,
        BigDecimal conformingQty,
        BigDecimal nonconformingQty,
        String observations,
        List<MeasurementItemInput> measurements,
        Instant completedAt
) {
    public CompleteInspectionCommand(
            UUID inspectionId,
            BigDecimal inspectedQty,
            BigDecimal conformingQty,
            BigDecimal nonconformingQty,
            String observations,
            List<MeasurementItemInput> measurements
    ) {
        this(inspectionId, inspectedQty, conformingQty, nonconformingQty, observations, measurements, null);
    }
}
