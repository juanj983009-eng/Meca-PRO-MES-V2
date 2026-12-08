package com.mecapro.mes.resources.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateMachineRequest(
    @NotNull UUID companyId,
    @NotBlank @Size(max = 30) String code,
    @NotBlank @Size(max = 150) String name,
    @NotBlank @Size(max = 50) String machineType,
    @Size(max = 100) String manufacturer,
    @Size(max = 100) String model,
    @Size(max = 100) String serialNumber
) {}
