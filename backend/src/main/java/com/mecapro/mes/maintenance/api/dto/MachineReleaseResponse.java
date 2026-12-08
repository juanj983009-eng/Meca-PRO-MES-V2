package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.domain.MachineRelease;

import java.time.Instant;
import java.util.UUID;

public record MachineReleaseResponse(
        UUID id,
        UUID failureReportId,
        UUID machineId,
        UUID releasedByUserId,
        Instant releasedAt,
        String verificationNotes,
        String observations
) {
    public static MachineReleaseResponse fromDomain(MachineRelease release) {
        return new MachineReleaseResponse(
                release.getId(),
                release.getFailureReportId(),
                release.getMachineId(),
                release.getReleasedByUserId(),
                release.getReleasedAt(),
                release.getVerificationNotes(),
                release.getObservations()
        );
    }
}
