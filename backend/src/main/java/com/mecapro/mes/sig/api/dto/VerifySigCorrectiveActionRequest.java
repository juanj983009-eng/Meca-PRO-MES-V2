package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifySigCorrectiveActionRequest(
        @NotBlank String verificationNotes
) {}
