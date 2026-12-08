package com.mecapro.mes.downtime.api.dto;

import com.mecapro.mes.downtime.domain.DowntimeCategory;
import com.mecapro.mes.downtime.domain.DowntimeReason;

import java.util.UUID;

public record DowntimeReasonResponse(
        UUID id,
        String code,
        String name,
        DowntimeCategory category,
        boolean planned
) {
    public static DowntimeReasonResponse from(DowntimeReason reason) {
        return new DowntimeReasonResponse(
                reason.getId(),
                reason.getCode(),
                reason.getName(),
                reason.getCategory(),
                reason.isPlanned()
        );
    }
}
