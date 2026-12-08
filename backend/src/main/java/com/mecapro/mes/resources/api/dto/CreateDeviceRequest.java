package com.mecapro.mes.resources.api.dto;

import com.mecapro.mes.resources.domain.DeviceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateDeviceRequest(
    @NotNull UUID companyId,
    @NotBlank @Size(max = 30) String code,
    @NotBlank @Size(max = 150) String name,
    @NotNull DeviceType deviceType
) {}
