package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;

public record DismissSigEventRequest(
        @NotBlank String reason
) {}
