package com.mecapro.mes.planning.api.dto;

import java.util.UUID;

public record CapabilitySummaryDto(
        UUID id,
        String code,
        String name
) {}
