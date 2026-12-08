package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.planning.domain.OperationScheduleStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record OperationScheduleHistoryDto(
        UUID scheduleId,
        OperationScheduleStatus status,
        UUID workstationId,
        String workstationCode,
        String workstationName,
        UUID shiftId,
        String shiftCode,
        String shiftName,
        LocalDate scheduledDate,
        Integer queuePosition,
        UUID previousScheduleId,
        Instant scheduledAt,
        UUID scheduledByUserId,
        String scheduledByUsername,
        Instant rescheduledAt,
        UUID rescheduledByUserId,
        String rescheduledByUsername,
        String rescheduleReason,
        Instant cancelledAt,
        UUID cancelledByUserId,
        String cancelledByUsername,
        String cancellationReason
) {}
