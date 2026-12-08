package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.MeasurementType;
import java.math.BigDecimal;

public record MeasurementItemInput(
        MeasurementType measurementType,
        String characteristic,
        BigDecimal nominalValue,
        BigDecimal toleranceMin,
        BigDecimal toleranceMax,
        BigDecimal measuredValue,
        String observedValue,
        boolean conforming,
        String notes
) {
    public static MeasurementItemInput numeric(
            String characteristic,
            BigDecimal nominalValue,
            BigDecimal toleranceMin,
            BigDecimal toleranceMax,
            BigDecimal measuredValue,
            boolean conforming,
            String notes
    ) {
        return new MeasurementItemInput(
                MeasurementType.NUMERIC,
                characteristic,
                nominalValue,
                toleranceMin,
                toleranceMax,
                measuredValue,
                null,
                conforming,
                notes
        );
    }

    public static MeasurementItemInput attribute(
            String characteristic,
            String observedValue,
            boolean conforming,
            String notes
    ) {
        return new MeasurementItemInput(
                MeasurementType.ATTRIBUTE,
                characteristic,
                null,
                null,
                null,
                null,
                observedValue,
                conforming,
                notes
        );
    }
}
