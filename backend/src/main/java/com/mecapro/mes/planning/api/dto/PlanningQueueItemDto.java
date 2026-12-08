package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.production.domain.HpPriority;

import java.time.LocalDate;
import java.util.UUID;

public record PlanningQueueItemDto(
        UUID scheduleId,
        Integer queuePosition,
        UUID operationId,
        String operationCode,
        String operationType,
        Integer estimatedDurationMinutes,
        UUID hpId,
        String hpCode,
        HpPriority hpPriority,
        UUID workOrderId,
        String workOrderCode,
        UUID workstationId,
        String workstationCode,
        String workstationName,
        UUID shiftId,
        String shiftCode,
        String shiftName,
        LocalDate scheduledDate
) {}
