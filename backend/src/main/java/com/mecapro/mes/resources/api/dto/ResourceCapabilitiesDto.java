package com.mecapro.mes.resources.api.dto;

import java.util.List;
import java.util.UUID;

public record ResourceCapabilitiesDto(
        UUID resourceId,
        String resourceCode,
        List<String> capabilityCodes
) {}
