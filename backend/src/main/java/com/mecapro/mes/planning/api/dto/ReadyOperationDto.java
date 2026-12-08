package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.production.domain.HpPriority;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReadyOperationDto(
        UUID operationId,
        String operationCode,
        String operationType,
        String description,
        Integer estimatedDurationMinutes,
        List<CapabilitySummaryDto> requiredCapabilities,
        UUID hpId,
        String hpCode,
        HpPriority hpPriority,
        UUID workOrderId,
        String workOrderCode,
        LocalDate requiredDate
) {}
