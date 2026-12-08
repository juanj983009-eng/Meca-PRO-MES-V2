package com.mecapro.mes.quality.domain;

import com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException;
import com.mecapro.mes.quality.domain.exception.InvalidMeasurementException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "quality_measurements", schema = "app")
public class QualityMeasurement {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private QualityInspection inspection;

    @Enumerated(EnumType.STRING)
    @Column(name = "measurement_type", length = 32, nullable = false)
    private MeasurementType measurementType;

    @Column(name = "characteristic", length = 100, nullable = false)
    private String characteristic;

    @Column(name = "nominal_value", precision = 14, scale = 4)
    private BigDecimal nominalValue;

    @Column(name = "tolerance_min", precision = 14, scale = 4)
    private BigDecimal toleranceMin;

    @Column(name = "tolerance_max", precision = 14, scale = 4)
    private BigDecimal toleranceMax;

    @Column(name = "measured_value", precision = 14, scale = 4)
    private BigDecimal measuredValue;

    @Column(name = "observed_value", length = 200)
    private String observedValue;

    @Column(name = "conforming", nullable = false)
    private Boolean conforming;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected QualityMeasurement() {
    }

    public QualityMeasurement(
            UUID id,
            QualityInspection inspection,
            MeasurementType measurementType,
            String characteristic,
            BigDecimal nominalValue,
            BigDecimal toleranceMin,
            BigDecimal toleranceMax,
            BigDecimal measuredValue,
            String observedValue,
            Boolean conforming,
            String notes,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inspection = Objects.requireNonNull(inspection, "inspection must not be null");
        if (!inspection.isInProgress()) {
            throw new InvalidInspectionStateException("Measurements can only be added to an inspection in progress");
        }
        this.measurementType = Objects.requireNonNull(measurementType, "measurementType must not be null");
        if (characteristic == null || characteristic.trim().isEmpty()) {
            throw new IllegalArgumentException("characteristic must not be null or blank");
        }
        if (characteristic.trim().length() > 100) {
            throw new IllegalArgumentException("characteristic cannot exceed 100 characters");
        }
        this.characteristic = characteristic.trim();
        this.conforming = Objects.requireNonNull(conforming, "conforming must not be null");

        if (measurementType == MeasurementType.NUMERIC) {
            if (measuredValue == null) {
                throw new InvalidMeasurementException("measuredValue is required for NUMERIC measurement");
            }
            if (observedValue != null) {
                throw new InvalidMeasurementException("observedValue must be null for NUMERIC measurement");
            }
            this.nominalValue = nominalValue;
            this.toleranceMin = toleranceMin;
            this.toleranceMax = toleranceMax;
            this.measuredValue = measuredValue;
            this.observedValue = null;
        } else if (measurementType == MeasurementType.ATTRIBUTE) {
            if (measuredValue != null) {
                throw new InvalidMeasurementException("measuredValue must be null for ATTRIBUTE measurement");
            }
            if (nominalValue != null || toleranceMin != null || toleranceMax != null) {
                throw new InvalidMeasurementException("nominalValue, toleranceMin, and toleranceMax must be null for ATTRIBUTE measurement");
            }
            if (observedValue != null && observedValue.length() > 200) {
                throw new IllegalArgumentException("observedValue cannot exceed 200 characters");
            }
            this.nominalValue = null;
            this.toleranceMin = null;
            this.toleranceMax = null;
            this.measuredValue = null;
            this.observedValue = observedValue;
        }

        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException("notes cannot exceed 500 characters");
        }
        this.notes = notes;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static QualityMeasurement createNumeric(
            UUID id,
            QualityInspection inspection,
            String characteristic,
            BigDecimal nominalValue,
            BigDecimal toleranceMin,
            BigDecimal toleranceMax,
            BigDecimal measuredValue,
            Boolean conforming,
            String notes,
            Instant createdAt
    ) {
        return new QualityMeasurement(
                id,
                inspection,
                MeasurementType.NUMERIC,
                characteristic,
                nominalValue,
                toleranceMin,
                toleranceMax,
                measuredValue,
                null,
                conforming,
                notes,
                createdAt
        );
    }

    public static QualityMeasurement createAttribute(
            UUID id,
            QualityInspection inspection,
            String characteristic,
            String observedValue,
            Boolean conforming,
            String notes,
            Instant createdAt
    ) {
        return new QualityMeasurement(
                id,
                inspection,
                MeasurementType.ATTRIBUTE,
                characteristic,
                null,
                null,
                null,
                null,
                observedValue,
                conforming,
                notes,
                createdAt
        );
    }

    public UUID getId() {
        return id;
    }

    public QualityInspection getInspection() {
        return inspection;
    }

    public MeasurementType getMeasurementType() {
        return measurementType;
    }

    public String getCharacteristic() {
        return characteristic;
    }

    public BigDecimal getNominalValue() {
        return nominalValue;
    }

    public BigDecimal getToleranceMin() {
        return toleranceMin;
    }

    public BigDecimal getToleranceMax() {
        return toleranceMax;
    }

    public BigDecimal getMeasuredValue() {
        return measuredValue;
    }

    public String getObservedValue() {
        return observedValue;
    }

    public Boolean getConforming() {
        return conforming;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof QualityMeasurement that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
