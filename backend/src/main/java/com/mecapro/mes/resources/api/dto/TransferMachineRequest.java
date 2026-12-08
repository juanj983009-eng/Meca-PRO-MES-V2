package com.mecapro.mes.resources.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record TransferMachineRequest(
        @NotNull UUID targetWorkstationId,
        @NotBlank @Size(min = 3, max = 500) String reason,
        @NotNull Boolean expectUnassigned,
        UUID expectedAssignmentId,
        @NotBlank String expectedImpactDigest
) {
    @AssertTrue(message = "expectedAssignmentId must be null when expectUnassigned is true and non-null when expectUnassigned is false")
    public boolean isAssignmentPreconditionConsistent() {
        if (expectUnassigned == null) {
            return true;
        }
        return Boolean.TRUE.equals(expectUnassigned)
                ? expectedAssignmentId == null
                : expectedAssignmentId != null;
    }
}
