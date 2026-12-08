package com.mecapro.mes.organization.api.dto;

import java.time.LocalTime;
import java.util.UUID;

public record ShiftDto(
        UUID id,
        UUID companyId,
        String code,
        String name,
        LocalTime startTime,
        LocalTime endTime,
        boolean active
) {}
