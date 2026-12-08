package com.mecapro.mes.quality.domain;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "quality_inspections", schema = "app")
public class QualityInspection {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "last_execution_id", nullable = false)
    private OperationExecution lastExecution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rework_cycle_id")
    private ReworkCycle reworkCycle;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_type", length = 32, nullable = false)
    private InspectionType inspectionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private InspectionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", length = 32)
    private InspectionResult result;

    @Column(name = "inspected_qty", precision = 14, scale = 3)
    private BigDecimal inspectedQty;

    @Column(name = "conforming_qty", precision = 14, scale = 3)
    private BigDecimal conformingQty;

    @Column(name = "nonconforming_qty", precision = 14, scale = 3)
    private BigDecimal nonconformingQty;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_user_id", nullable = false)
    private User inspectorUser;

    @Column(name = "observations", length = 500)
    private String observations;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected QualityInspection() {
    }

    public QualityInspection(
            UUID id,
            Hp hp,
            OperationExecution lastExecution,
            ReworkCycle reworkCycle,
            InspectionType inspectionType,
            User inspectorUser,
            Instant startedAt,
            String observations,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.lastExecution = Objects.requireNonNull(lastExecution, "lastExecution must not be null");
        this.inspectionType = Objects.requireNonNull(inspectionType, "inspectionType must not be null");
        this.inspectorUser = Objects.requireNonNull(inspectorUser, "inspectorUser must not be null");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt must not be null");

        if (inspectionType == InspectionType.REWORK_REINSPECTION) {
            if (reworkCycle == null) {
                throw new IllegalArgumentException("reworkCycle is required for REWORK_REINSPECTION");
            }
            if (!hp.equals(reworkCycle.getHp())) {
                throw new IllegalArgumentException("reworkCycle hp must match inspection hp");
            }
        } else if (inspectionType == InspectionType.FINAL) {
            if (reworkCycle != null) {
                throw new IllegalArgumentException("reworkCycle must be null for FINAL inspection");
            }
        }

        if (observations != null && observations.length() > 500) {
            throw new IllegalArgumentException("observations cannot exceed 500 characters");
        }

        this.reworkCycle = reworkCycle;
        this.observations = observations;
        this.status = InspectionStatus.IN_PROGRESS;
        this.result = null;
        this.inspectedQty = null;
        this.conformingQty = null;
        this.nonconformingQty = null;
        this.completedAt = null;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static QualityInspection start(
            UUID id,
            Hp hp,
            OperationExecution lastExecution,
            ReworkCycle reworkCycle,
            InspectionType inspectionType,
            User inspectorUser,
            Instant startedAt,
            String observations
    ) {
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        return new QualityInspection(
                id,
                hp,
                lastExecution,
                reworkCycle,
                inspectionType,
                inspectorUser,
                startedAt,
                observations,
                startedAt,
                startedAt
        );
    }

    public void complete(
            BigDecimal inspectedQty,
            BigDecimal conformingQty,
            BigDecimal nonconformingQty,
            String observations,
            Instant completedAt
    ) {
        if (this.status != InspectionStatus.IN_PROGRESS) {
            throw new InvalidInspectionStateException("Cannot complete inspection with status: " + this.status);
        }
        Objects.requireNonNull(completedAt, "completedAt must not be null");
        if (completedAt.isBefore(this.startedAt)) {
            throw new IllegalArgumentException("completedAt cannot be earlier than startedAt");
        }
        if (inspectedQty == null || inspectedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("inspectedQty must be greater than zero");
        }
        if (conformingQty == null || conformingQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidQuantityException("conformingQty cannot be negative");
        }
        if (nonconformingQty == null || nonconformingQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidQuantityException("nonconformingQty cannot be negative");
        }
        if (inspectedQty.compareTo(conformingQty.add(nonconformingQty)) != 0) {
            throw new InvalidQuantityException("inspectedQty must equal conformingQty + nonconformingQty");
        }
        if (observations != null && observations.length() > 500) {
            throw new IllegalArgumentException("observations cannot exceed 500 characters");
        }

        InspectionResult derivedResult;
        if (conformingQty.compareTo(BigDecimal.ZERO) > 0 && nonconformingQty.compareTo(BigDecimal.ZERO) == 0) {
            derivedResult = InspectionResult.CONFORMING;
        } else if (conformingQty.compareTo(BigDecimal.ZERO) > 0 && nonconformingQty.compareTo(BigDecimal.ZERO) > 0) {
            derivedResult = InspectionResult.PARTIALLY_CONFORMING;
        } else {
            derivedResult = InspectionResult.NON_CONFORMING;
        }

        this.status = InspectionStatus.COMPLETED;
        this.result = derivedResult;
        this.inspectedQty = inspectedQty;
        this.conformingQty = conformingQty;
        this.nonconformingQty = nonconformingQty;
        if (observations != null) {
            this.observations = observations;
        }
        this.completedAt = completedAt;
        this.updatedAt = completedAt;
    }

    public boolean isInProgress() {
        return this.status == InspectionStatus.IN_PROGRESS;
    }

    public boolean isCompleted() {
        return this.status == InspectionStatus.COMPLETED;
    }

    public UUID getId() {
        return id;
    }

    public Hp getHp() {
        return hp;
    }

    public OperationExecution getLastExecution() {
        return lastExecution;
    }

    public ReworkCycle getReworkCycle() {
        return reworkCycle;
    }

    public InspectionType getInspectionType() {
        return inspectionType;
    }

    public InspectionStatus getStatus() {
        return status;
    }

    public InspectionResult getResult() {
        return result;
    }

    public BigDecimal getInspectedQty() {
        return inspectedQty;
    }

    public BigDecimal getConformingQty() {
        return conformingQty;
    }

    public BigDecimal getNonconformingQty() {
        return nonconformingQty;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public User getInspectorUser() {
        return inspectorUser;
    }

    public String getObservations() {
        return observations;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof QualityInspection that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
