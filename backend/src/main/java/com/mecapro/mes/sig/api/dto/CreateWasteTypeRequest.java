package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateWasteTypeRequest(
        @NotNull UUID companyId,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) String name,
        @NotNull Boolean hazardous,
        @NotBlank @Size(max = 20) String unitOfMeasure,
        @NotNull Boolean active
) {}
