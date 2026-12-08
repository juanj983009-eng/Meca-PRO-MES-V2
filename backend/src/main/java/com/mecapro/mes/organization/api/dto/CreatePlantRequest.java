package com.mecapro.mes.organization.api.dto;

import com.mecapro.mes.organization.domain.PlantStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreatePlantRequest(
    @NotNull UUID companyId,
    @NotBlank @Size(max = 30) String code,
    @NotBlank @Size(max = 150) String name,
    String description,
    String location,
    PlantStatus status
) {}
