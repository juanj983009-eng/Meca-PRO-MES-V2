package com.mecapro.mes.resources.api.dto;

import java.time.LocalDate;
import java.util.UUID;

public record ScheduledOperationImpactDto(
        UUID scheduleId,
        Long version,
        UUID operationId,
        String operationCode,
        String operationType,
        UUID workstationId,
        LocalDate scheduledDate,
        UUID shiftId,
        String shiftCode,
        Integer queuePosition
) {}
