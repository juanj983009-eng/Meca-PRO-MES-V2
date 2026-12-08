package com.mecapro.mes.resources.api.dto;

import java.util.UUID;

public record CapabilityDto(
        UUID id,
        String code,
        String name,
        String description
) {}
