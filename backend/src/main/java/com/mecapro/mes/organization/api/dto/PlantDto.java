package com.mecapro.mes.organization.api.dto;

import com.mecapro.mes.organization.domain.PlantStatus;
import java.io.Serializable;
import java.util.UUID;

public record PlantDto(
    UUID id,
    UUID companyId,
    String code,
    String name,
    String description,
    String location,
    PlantStatus status
) implements Serializable {}
