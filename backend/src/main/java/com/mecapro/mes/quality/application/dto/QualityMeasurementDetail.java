package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.MeasurementType;
import com.mecapro.mes.quality.domain.QualityMeasurement;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QualityMeasurementDetail(
        UUID id,
        UUID inspectionId,
        MeasurementType measurementType,
        String characteristic,
        BigDecimal nominalValue,
        BigDecimal toleranceMin,
        BigDecimal toleranceMax,
        BigDecimal measuredValue,
        String observedValue,
        boolean conforming,
        String notes,
        Instant createdAt
) {
    public static QualityMeasurementDetail from(QualityMeasurement m) {
        return new QualityMeasurementDetail(
                m.getId(),
                m.getInspection().getId(),
                m.getMeasurementType(),
                m.getCharacteristic(),
                m.getNominalValue(),
                m.getToleranceMin(),
                m.getToleranceMax(),
                m.getMeasuredValue(),
                m.getObservedValue(),
                Boolean.TRUE.equals(m.getConforming()),
                m.getNotes(),
                m.getCreatedAt()
        );
    }
}
