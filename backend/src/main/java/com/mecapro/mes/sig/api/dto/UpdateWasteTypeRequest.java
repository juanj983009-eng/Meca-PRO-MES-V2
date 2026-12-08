package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateWasteTypeRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull Boolean hazardous,
        @NotNull Boolean active
) {}
