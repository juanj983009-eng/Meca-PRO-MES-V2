package com.mecapro.mes.maintenance.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReleaseMachineRequest(
        @NotBlank(message = "verificationNotes is required")
        @Size(min = 10, max = 1000, message = "verificationNotes must be between 10 and 1000 characters")
        String verificationNotes,
        @Size(max = 500, message = "observations cannot exceed 500 characters")
        String observations
) {
}
