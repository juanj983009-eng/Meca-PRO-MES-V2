package com.mecapro.mes.execution.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.Machine;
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
@Table(name = "operation_executions", schema = "app")
public class OperationExecution {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_schedule_id", nullable = false)
    private OperationSchedule operationSchedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workstation_id", nullable = false)
    private Workstation workstation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "machine_id")
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "processed_qty", precision = 14, scale = 3)
    private BigDecimal processedQty;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OperationExecutionStatus status = OperationExecutionStatus.IN_PROGRESS;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OperationExecution() {
    }

    public OperationExecution(
            UUID id,
            Operation operation,
            OperationSchedule operationSchedule,
            Workstation workstation,
            Machine machine,
            Device device,
            Worker worker,
            User user,
            Shift shift,
            Instant startedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.operation = Objects.requireNonNull(operation, "operation must not be null");
        this.operationSchedule = Objects.requireNonNull(operationSchedule, "operationSchedule must not be null");
        this.workstation = Objects.requireNonNull(workstation, "workstation must not be null");
        this.machine = machine; // nullable (e.g. manual workstation)
        this.device = Objects.requireNonNull(device, "device must not be null");
        this.worker = Objects.requireNonNull(worker, "worker must not be null");
        this.user = Objects.requireNonNull(user, "user must not be null");
        this.shift = Objects.requireNonNull(shift, "shift must not be null");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt must not be null");
        this.status = OperationExecutionStatus.IN_PROGRESS;
        this.completedAt = null;
        this.processedQty = null;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static OperationExecution start(
            UUID id,
            Operation operation,
            OperationSchedule operationSchedule,
            Workstation workstation,
            Machine machine,
            Device device,
            Worker worker,
            User user,
            Shift shift,
            Instant startedAt
    ) {
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        return new OperationExecution(
                id, operation, operationSchedule, workstation, machine, device, worker, user, shift, startedAt, startedAt, startedAt
        );
    }

    public void complete(BigDecimal processedQty, Instant completedAt) {
        if (this.status != OperationExecutionStatus.IN_PROGRESS) {
            throw new IllegalStateException("Cannot complete execution with status: " + this.status);
        }
        Objects.requireNonNull(processedQty, "processedQty must not be null");
        if (processedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("processedQty must be greater than zero");
        }
        Objects.requireNonNull(completedAt, "completedAt must not be null");
        if (completedAt.isBefore(this.startedAt)) {
            throw new IllegalArgumentException("completedAt cannot be earlier than startedAt");
        }
        this.status = OperationExecutionStatus.COMPLETED;
        this.processedQty = processedQty;
        this.completedAt = completedAt;
        this.updatedAt = completedAt;
    }

    public UUID getId() {
        return id;
    }

    public Operation getOperation() {
        return operation;
    }

    public OperationSchedule getOperationSchedule() {
        return operationSchedule;
    }

    public Workstation getWorkstation() {
        return workstation;
    }

    public Machine getMachine() {
        return machine;
    }

    public Device getDevice() {
        return device;
    }

    public Worker getWorker() {
        return worker;
    }

    public User getUser() {
        return user;
    }

    public Shift getShift() {
        return shift;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public BigDecimal getProcessedQty() {
        return processedQty;
    }

    public OperationExecutionStatus getStatus() {
        return status;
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
        if (!(o instanceof OperationExecution that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
