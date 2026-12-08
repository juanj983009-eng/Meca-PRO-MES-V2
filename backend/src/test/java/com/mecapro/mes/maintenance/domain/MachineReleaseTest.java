package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MachineRelease Pure Domain Unit Tests")
class MachineReleaseTest {

    private static final Instant T0 = Instant.parse("2026-10-23T12:00:00Z");

    @Test
    @DisplayName("create() succeeds only when FailureReportStatus is RESOLVED and verificationNotes >= 10 chars")
    void createValidRelease() {
        UUID id = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        MachineRelease release = MachineRelease.create(
                id,
                reportId,
                machineId,
                userId,
                T0,
                "  Pruebas en vacío y verificación de guardas de seguridad completadas  ",
                "Lista para verificación de puesta a punto por operario",
                FailureReportStatus.RESOLVED
        );

        assertThat(release.getId()).isEqualTo(id);
        assertThat(release.getFailureReportId()).isEqualTo(reportId);
        assertThat(release.getMachineId()).isEqualTo(machineId);
        assertThat(release.getReleasedByUserId()).isEqualTo(userId);
        assertThat(release.getReleasedAt()).isEqualTo(T0);
        assertThat(release.getVerificationNotes()).isEqualTo("Pruebas en vacío y verificación de guardas de seguridad completadas");
        assertThat(release.getObservations()).isEqualTo("Lista para verificación de puesta a punto por operario");
    }

    @Test
    @DisplayName("create() rejects non-RESOLVED status and short or over-limit verificationNotes")
    void rejectsInvalidStateAndNotes() {
        UUID id = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        for (FailureReportStatus status : FailureReportStatus.values()) {
            if (status == FailureReportStatus.RESOLVED) continue;
            assertThatThrownBy(() -> MachineRelease.create(
                    id, reportId, machineId, userId, T0,
                    "Pruebas de seguridad completadas correctamente", null, status
            )).isInstanceOf(InvalidMaintenanceStateException.class);
        }

        assertThatThrownBy(() -> MachineRelease.create(
                id, reportId, machineId, userId, T0,
                "Corto", null, FailureReportStatus.RESOLVED
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> MachineRelease.create(
                id, reportId, machineId, userId, T0,
                "N".repeat(1001), null, FailureReportStatus.RESOLVED
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
