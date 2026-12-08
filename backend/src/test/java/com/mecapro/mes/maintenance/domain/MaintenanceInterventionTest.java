package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MaintenanceIntervention Pure Domain Unit Tests")
class MaintenanceInterventionTest {

    private static final Instant T0 = Instant.parse("2026-10-23T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-10-23T10:45:00Z");

    @Test
    @DisplayName("InterventionResult contains exact canonical values")
    void canonicalResults() {
        assertThat(InterventionResult.values()).containsExactlyInAnyOrder(
                InterventionResult.IN_PROGRESS,
                InterventionResult.SUCCESSFUL,
                InterventionResult.INCOMPLETE,
                InterventionResult.UNRESOLVED
        );
    }

    @Test
    @DisplayName("start() initializes IN_PROGRESS intervention and finish(SUCCESSFUL) requires diagnosis and actions")
    void startAndFinishSuccessful() {
        MaintenanceIntervention intervention = MaintenanceIntervention.start(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                T0,
                "Inspección inicial"
        );

        assertThat(intervention.isInProgress()).isTrue();
        assertThat(intervention.getEndedAt()).isNull();

        assertThatThrownBy(() -> intervention.finish(
                InterventionResult.SUCCESSFUL, "   ", "Cambio de sello", null, T1
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> intervention.finish(
                InterventionResult.SUCCESSFUL, "Sello hidráulico dañado", " ", null, T1
        )).isInstanceOf(IllegalArgumentException.class);

        intervention.finish(
                InterventionResult.SUCCESSFUL,
                "Sello hidráulico fisurado",
                "Reemplazo de sello y purga de circuito",
                "Pruebas de presión OK",
                T1
        );

        assertThat(intervention.isInProgress()).isFalse();
        assertThat(intervention.getResult()).isEqualTo(InterventionResult.SUCCESSFUL);
        assertThat(intervention.getEndedAt()).isEqualTo(T1);
        assertThat(intervention.getDiagnosis()).isEqualTo("Sello hidráulico fisurado");
        assertThat(intervention.getActionsPerformed()).isEqualTo("Reemplazo de sello y purga de circuito");
        assertThat(intervention.getObservations()).isEqualTo("Pruebas de presión OK");

        assertThatThrownBy(() -> intervention.finish(
                InterventionResult.INCOMPLETE, null, null, null, T1
        )).isInstanceOf(InvalidMaintenanceStateException.class);
    }

    @Test
    @DisplayName("finish() rejects endedAt before startedAt and IN_PROGRESS result, but allows INCOMPLETE without diagnosis")
    void finishValidationAndIncomplete() {
        MaintenanceIntervention intervention = MaintenanceIntervention.start(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), T1, null
        );

        assertThatThrownBy(() -> intervention.finish(
                InterventionResult.INCOMPLETE, null, null, null, T0
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> intervention.finish(
                InterventionResult.IN_PROGRESS, "dx", "act", null, T1.plusSeconds(60)
        )).isInstanceOf(IllegalArgumentException.class);

        intervention.finish(
                InterventionResult.INCOMPLETE,
                null,
                "Desmontaje parcial para esperar repuesto",
                null,
                T1.plusSeconds(300)
        );
        assertThat(intervention.getResult()).isEqualTo(InterventionResult.INCOMPLETE);
        assertThat(intervention.getDiagnosis()).isNull();
    }
}
