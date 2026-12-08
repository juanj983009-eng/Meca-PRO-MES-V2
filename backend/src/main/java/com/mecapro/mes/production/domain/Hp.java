package com.mecapro.mes.production.domain;

import com.mecapro.mes.identity.domain.User;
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
@Table(name = "hps", schema = "app")
public class Hp {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrder workOrder;

    @Column(name = "code", length = 32, nullable = false)
    private String code;

    @Column(name = "sequence_in_order", nullable = false)
    private Integer sequenceInOrder;

    @Column(name = "planned_qty", precision = 14, scale = 3, nullable = false)
    private BigDecimal plannedQty;

    @Column(name = "unit_of_measure", length = 16, nullable = false)
    private String unitOfMeasure;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", length = 20, nullable = false)
    private HpPriority priority = HpPriority.NORMAL;

    @Column(name = "priority_reason", length = 255)
    private String priorityReason;

    @Column(name = "priority_changed_at")
    private Instant priorityChangedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "priority_changed_by")
    private User priorityChangedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private HpStatus status = HpStatus.PLANNED;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected Hp() {
    }

    public Hp(UUID id, WorkOrder workOrder, String code, Integer sequenceInOrder,
              BigDecimal plannedQty, String unitOfMeasure, HpPriority priority,
              HpStatus status, String description, User createdBy,
              Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.workOrder = Objects.requireNonNull(workOrder, "workOrder must not be null");
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.sequenceInOrder = Objects.requireNonNull(sequenceInOrder, "sequenceInOrder must not be null");
        this.plannedQty = Objects.requireNonNull(plannedQty, "plannedQty must not be null");
        this.unitOfMeasure = Objects.requireNonNull(unitOfMeasure, "unitOfMeasure must not be null");
        this.priority = priority != null ? priority : HpPriority.NORMAL;
        this.status = status != null ? status : HpStatus.PLANNED;
        this.description = description;
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public WorkOrder getWorkOrder() {
        return workOrder;
    }

    public void setWorkOrder(WorkOrder workOrder) {
        this.workOrder = workOrder;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Integer getSequenceInOrder() {
        return sequenceInOrder;
    }

    public void setSequenceInOrder(Integer sequenceInOrder) {
        this.sequenceInOrder = sequenceInOrder;
    }

    public BigDecimal getPlannedQty() {
        return plannedQty;
    }

    public void setPlannedQty(BigDecimal plannedQty) {
        this.plannedQty = plannedQty;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public HpPriority getPriority() {
        return priority;
    }

    public void setPriority(HpPriority priority) {
        this.priority = priority;
    }

    public String getPriorityReason() {
        return priorityReason;
    }

    public void setPriorityReason(String priorityReason) {
        this.priorityReason = priorityReason;
    }

    public Instant getPriorityChangedAt() {
        return priorityChangedAt;
    }

    public void setPriorityChangedAt(Instant priorityChangedAt) {
        this.priorityChangedAt = priorityChangedAt;
    }

    public User getPriorityChangedBy() {
        return priorityChangedBy;
    }

    public void setPriorityChangedBy(User priorityChangedBy) {
        this.priorityChangedBy = priorityChangedBy;
    }

    public HpStatus getStatus() {
        return status;
    }

    public void setStatus(HpStatus status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Hp hp)) return false;
        return Objects.equals(getId(), hp.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
