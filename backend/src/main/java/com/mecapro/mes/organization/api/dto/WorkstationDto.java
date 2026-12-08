package com.mecapro.mes.organization.api.dto;

import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import java.io.Serializable;
import java.util.UUID;

public record WorkstationDto(
    UUID id,
    UUID areaId,
    String code,
    String name,
    WorkstationType workstationType,
    WorkstationStatus status
) implements Serializable {}
