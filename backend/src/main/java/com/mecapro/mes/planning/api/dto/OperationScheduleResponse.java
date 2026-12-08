package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record OperationScheduleResponse(
        UUID id,
        UUID operationId,
        UUID workstationId,
        UUID shiftId,
        LocalDate scheduledDate,
        Integer queuePosition,
        OperationScheduleStatus status,
        UUID previousScheduleId,
        UUID scheduledByUserId,
        Instant scheduledAt,
        UUID rescheduledByUserId,
        Instant rescheduledAt,
        String rescheduleReason,
        UUID cancelledByUserId,
        Instant cancelledAt,
        String cancellationReason,
        Long version
) {
    public static OperationScheduleResponse from(OperationSchedule s) {
        return new OperationScheduleResponse(
                s.getId(),
                s.getOperation().getId(),
                s.getWorkstation().getId(),
                s.getShift().getId(),
                s.getScheduledDate(),
                s.getQueuePosition(),
                s.getStatus(),
                s.getPreviousSchedule() != null ? s.getPreviousSchedule().getId() : null,
                s.getScheduledBy().getId(),
                s.getScheduledAt(),
                s.getRescheduledBy() != null ? s.getRescheduledBy().getId() : null,
                s.getRescheduledAt(),
                s.getRescheduleReason(),
                s.getCancelledBy() != null ? s.getCancelledBy().getId() : null,
                s.getCancelledAt(),
                s.getCancellationReason(),
                s.getVersion()
        );
    }
}
