package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.production.domain.HpPriority;

import java.time.LocalDate;

public record FloorQueueItemDto(
        Integer queuePosition,
        String operationCode,
        String hpCode,
        HpPriority hpPriority,
        String workOrderCode,
        Integer estimatedDurationMinutes,
        LocalDate scheduledDate
) {}
