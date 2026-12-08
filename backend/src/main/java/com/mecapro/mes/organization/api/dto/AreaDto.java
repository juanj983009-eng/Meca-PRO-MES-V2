package com.mecapro.mes.organization.api.dto;

import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import java.io.Serializable;
import java.util.UUID;

public record AreaDto(
    UUID id,
    UUID plantId,
    String code,
    String name,
    AreaType areaType,
    AreaStatus status
) implements Serializable {}
