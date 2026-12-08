package com.mecapro.mes.downtime.api.dto;

import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeEvent;

import java.time.Instant;
import java.util.UUID;

public record DowntimeEventResponse(
        UUID id,
        UUID operationExecutionId,
        UUID reasonId,
        String reasonCode,
        String reasonName,
        DowntimeCategory reasonCategory,
        boolean planned,
        String note,
        String status,
        Instant startedAt,
        Instant endedAt,
        Long durationSeconds,
        String startedByUsername,
        String endedByUsername
) {
    public static DowntimeEventResponse from(DowntimeEvent event) {
        return new DowntimeEventResponse(
                event.getId(),
                event.getOperationExecution().getId(),
                event.getReason().getId(),
                event.getReason().getCode(),
                event.getReason().getName(),
                event.getReason().getCategory(),
                event.getReason().isPlanned(),
                event.getNote(),
                event.isActive() ? "ACTIVE" : "CLOSED",
                event.getStartedAt(),
                event.getEndedAt(),
                event.getDurationSeconds(),
                event.getStartedByUser().getUsername(),
                event.getEndedByUser() != null ? event.getEndedByUser().getUsername() : null
        );
    }
}
