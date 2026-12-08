package com.mecapro.mes.quality.api.dto;

import jakarta.validation.constraints.NotBlank;

public record DispositionRequest(
        @NotBlank(message = "disposition must not be blank")
        String disposition,
        String reworkDescription,
        Integer estimatedMinutes,
        String scrapReasonCode,
        String notes
) {}
