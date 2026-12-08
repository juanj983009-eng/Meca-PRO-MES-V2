package com.mecapro.mes.planning.api.dto;

import com.mecapro.mes.organization.domain.Shift;

import java.time.LocalTime;
import java.util.UUID;

public record ShiftDto(
        UUID id,
        String code,
        String name,
        LocalTime startTime,
        LocalTime endTime,
        boolean active
) {
    public static ShiftDto from(Shift s) {
        return new ShiftDto(
                s.getId(),
                s.getCode(),
                s.getName(),
                s.getStartTime(),
                s.getEndTime(),
                s.isActive()
        );
    }
}
