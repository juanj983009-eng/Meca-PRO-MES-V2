package com.mecapro.mes.production.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.resources.domain.Capability;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import com.mecapro.mes.quality.domain.ReworkCycle;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "operations", schema = "app")
public class Operation {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @Column(name = "sequence_no", nullable = false)
    private Integer sequenceNo;

    @Column(name = "code", length = 32, nullable = false)
    private String code;

    @Column(name = "operation_type", length = 32, nullable = false)
    private String operationType;

    @Column(name = "description", length = 255, nullable = false)
    private String description;

    @Column(name = "estimated_duration_minutes")
    private Integer estimatedDurationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OperationStatus status = OperationStatus.PENDING;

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

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "operation_required_capabilities",
            schema = "app",
            joinColumns = @JoinColumn(name = "operation_id", nullable = false),
            inverseJoinColumns = @JoinColumn(name = "capability_id", nullable = false)
    )
    private Set<Capability> requiredCapabilities = new HashSet<>();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rework_cycle_id")
    private ReworkCycle reworkCycle;

    protected Operation() {
    }

    public Operation(UUID id, Hp hp, Integer sequenceNo, String code, String operationType,
                     String description, Integer estimatedDurationMinutes, OperationStatus status,
                     User createdBy, Instant createdAt, Instant updatedAt) {
        this(id, hp, sequenceNo, code, operationType, description, estimatedDurationMinutes, status, createdBy, createdAt, updatedAt, null);
    }

    public Operation(UUID id, Hp hp, Integer sequenceNo, String code, String operationType,
                     String description, Integer estimatedDurationMinutes, OperationStatus status,
                     User createdBy, Instant createdAt, Instant updatedAt, ReworkCycle reworkCycle) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.sequenceNo = Objects.requireNonNull(sequenceNo, "sequenceNo must not be null");
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.operationType = Objects.requireNonNull(operationType, "operationType must not be null");
        this.description = Objects.requireNonNull(description, "description must not be null");
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        this.status = status != null ? status : OperationStatus.PENDING;
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.reworkCycle = reworkCycle;
    }

    public UUID getId() {
        return id;
    }

    public Hp getHp() {
        return hp;
    }

    public void setHp(Hp hp) {
        this.hp = hp;
    }

    public Integer getSequenceNo() {
        return sequenceNo;
    }

    public void setSequenceNo(Integer sequenceNo) {
        this.sequenceNo = sequenceNo;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getOperationType() {
        return operationType;
    }

    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public void setEstimatedDurationMinutes(Integer estimatedDurationMinutes) {
        this.estimatedDurationMinutes = estimatedDurationMinutes;
    }

    public OperationStatus getStatus() {
        return status;
    }

    public void setStatus(OperationStatus status) {
        this.status = status;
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

    public Set<Capability> getRequiredCapabilities() {
        return requiredCapabilities;
    }

    public void setRequiredCapabilities(Set<Capability> requiredCapabilities) {
        this.requiredCapabilities = requiredCapabilities != null ? requiredCapabilities : new HashSet<>();
    }

    public void addRequiredCapability(Capability capability) {
        if (capability != null) {
            this.requiredCapabilities.add(capability);
        }
    }

    public void removeRequiredCapability(Capability capability) {
        if (capability != null) {
            this.requiredCapabilities.remove(capability);
        }
    }

    public ReworkCycle getReworkCycle() {
        return reworkCycle;
    }

    public void setReworkCycle(ReworkCycle reworkCycle) {
        this.reworkCycle = reworkCycle;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Operation that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
