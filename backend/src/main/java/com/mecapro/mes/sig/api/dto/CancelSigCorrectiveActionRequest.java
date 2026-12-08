package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CancelSigCorrectiveActionRequest(
        @NotBlank String reason
) {}
