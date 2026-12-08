package com.mecapro.mes.execution.api.dto;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OperationExecutionResponse(
        UUID executionId,
        UUID scheduleId,
        UUID operationId,
        String operationCode,
        String hpCode,
        String workOrderCode,
        OperationExecutionStatus status,
        UUID workstationId,
        String workstationCode,
        UUID machineId,
        String machineCode,
        UUID shiftId,
        String shiftCode,
        Instant startedAt,
        Instant completedAt,
        BigDecimal processedQty,
        BigDecimal plannedQty
) {
    public static OperationExecutionResponse from(OperationExecution exec) {
        return new OperationExecutionResponse(
                exec.getId(),
                exec.getOperationSchedule().getId(),
                exec.getOperation().getId(),
                exec.getOperation().getCode(),
                exec.getOperation().getHp().getCode(),
                exec.getOperation().getHp().getWorkOrder().getCode(),
                exec.getStatus(),
                exec.getWorkstation().getId(),
                exec.getWorkstation().getCode(),
                exec.getMachine() != null ? exec.getMachine().getId() : null,
                exec.getMachine() != null ? exec.getMachine().getCode() : null,
                exec.getShift().getId(),
                exec.getShift().getCode(),
                exec.getStartedAt(),
                exec.getCompletedAt(),
                exec.getProcessedQty(),
                exec.getOperation().getHp().getPlannedQty()
        );
    }
}
