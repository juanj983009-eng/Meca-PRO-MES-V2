package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MaintenancePersistenceMapper Roundtrip Unit Tests")
class MaintenancePersistenceMapperTest {

    private final MaintenancePersistenceMapper mapper = new MaintenancePersistenceMapper();

    @Test
    @DisplayName("FailureReport survives domain -> JPA -> domain roundtrip")
    void failureReportRoundtrip() {
        Instant t0 = Instant.parse("2026-10-23T10:00:00Z");
        Instant t1 = Instant.parse("2026-10-23T10:15:00Z");
        FailureReport report = FailureReport.report(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                null, null, "FALLA-2026-00099", "Alarma térmica en servo X",
                FailureCategory.ELECTRICA, FailureSeverity.CRITICAL, true,
                t0, UUID.randomUUID(), UUID.randomUUID()
        );
        report.acknowledge(UUID.randomUUID(), t1);

        FailureReportJpaEntity jpa = mapper.toJpaEntity(report, 2L);
        FailureReport restored = mapper.toDomain(jpa);

        assertThat(restored.getId()).isEqualTo(report.getId());
        assertThat(restored.getCode()).isEqualTo("FALLA-2026-00099");
        assertThat(restored.getSymptomDescription()).isEqualTo("Alarma térmica en servo X");
        assertThat(restored.getStatus()).isEqualTo(FailureReportStatus.ACKNOWLEDGED);
        assertThat(restored.getAcknowledgedAt()).isEqualTo(t1);
        assertThat(restored.getVersion()).isEqualTo(2L);
    }

    @Test
    @DisplayName("MaintenanceIntervention survives domain -> JPA -> domain roundtrip")
    void interventionRoundtrip() {
        Instant t0 = Instant.parse("2026-10-23T10:30:00Z");
        Instant t1 = Instant.parse("2026-10-23T11:30:00Z");
        MaintenanceIntervention intervention = MaintenanceIntervention.start(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), t0, "Revisión inicial"
        );
        intervention.finish(
                InterventionResult.SUCCESSFUL,
                "Ventilador de driver obstruido",
                "Limpieza y reemplazo de filtro",
                "Temperatura estabilizada",
                t1
        );

        MaintenanceInterventionJpaEntity jpa = mapper.toJpaEntity(intervention, 1L);
        MaintenanceIntervention restored = mapper.toDomain(jpa);

        assertThat(restored.getId()).isEqualTo(intervention.getId());
        assertThat(restored.getResult()).isEqualTo(InterventionResult.SUCCESSFUL);
        assertThat(restored.getDiagnosis()).isEqualTo("Ventilador de driver obstruido");
        assertThat(restored.getActionsPerformed()).isEqualTo("Limpieza y reemplazo de filtro");
        assertThat(restored.getEndedAt()).isEqualTo(t1);
        assertThat(restored.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("MachineRelease survives domain -> JPA -> domain roundtrip")
    void machineReleaseRoundtrip() {
        Instant t0 = Instant.parse("2026-10-23T12:00:00Z");
        MachineRelease release = MachineRelease.create(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), t0,
                "Pruebas de giro en vacío y paro de emergencia verificadas",
                "Operador puede verificar amarre",
                FailureReportStatus.RESOLVED
        );

        MachineReleaseJpaEntity jpa = mapper.toJpaEntity(release, 0L);
        MachineRelease restored = mapper.toDomain(jpa);

        assertThat(restored.getId()).isEqualTo(release.getId());
        assertThat(restored.getFailureReportId()).isEqualTo(release.getFailureReportId());
        assertThat(restored.getVerificationNotes()).isEqualTo(release.getVerificationNotes());
        assertThat(restored.getObservations()).isEqualTo(release.getObservations());
    }
}
