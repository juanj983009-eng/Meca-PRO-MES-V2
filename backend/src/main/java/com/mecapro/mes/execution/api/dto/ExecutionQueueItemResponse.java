package com.mecapro.mes.execution.api.dto;

import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.production.domain.HpPriority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ExecutionQueueItemResponse(
        UUID scheduleId,
        UUID operationId,
        Integer queuePosition,
        String workOrderCode,
        String hpCode,
        HpPriority hpPriority,
        BigDecimal plannedQty,
        String unitOfMeasure,
        String operationCode,
        String operationType,
        Integer estimatedDurationMinutes,
        LocalDate scheduledDate,
        UUID shiftId,
        String shiftCode,
        String shiftName,
        String workstationCode,
        String workstationName
) {
    public static ExecutionQueueItemResponse from(OperationSchedule s) {
        return new ExecutionQueueItemResponse(
                s.getId(),
                s.getOperation().getId(),
                s.getQueuePosition(),
                s.getOperation().getHp().getWorkOrder().getCode(),
                s.getOperation().getHp().getCode(),
                s.getOperation().getHp().getPriority(),
                s.getOperation().getHp().getPlannedQty(),
                s.getOperation().getHp().getUnitOfMeasure(),
                s.getOperation().getCode(),
                s.getOperation().getOperationType(),
                s.getOperation().getEstimatedDurationMinutes(),
                s.getScheduledDate(),
                s.getShift().getId(),
                s.getShift().getCode(),
                s.getShift().getName(),
                s.getWorkstation().getCode(),
                s.getWorkstation().getName()
        );
    }
}
