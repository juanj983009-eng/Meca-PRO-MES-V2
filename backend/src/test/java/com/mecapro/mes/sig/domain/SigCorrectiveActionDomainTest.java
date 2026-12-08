package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigCorrectiveAction Domain Entity & Invariants Unit Tests")
class SigCorrectiveActionDomainTest {

    private static final UUID ACTION_ID = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final UUID EVENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000202");
    private static final UUID WORKER_ID = UUID.fromString("00000000-0000-0000-0000-000000000203");
    private static final UUID SUPERVISOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000204");
    private static final UUID INSPECTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000205");

    @Nested
    @DisplayName("1. Action Creation & Responsibility Validation")
    class CreationTests {

        @Test
        @DisplayName("1.1 create inicializa acción en PENDING con actor creador obligatorio")
        void createInitializesPendingAction() {
            LocalDate dueDate = LocalDate.now().plusDays(7);
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Instalar guarda protectora", WORKER_ID, SUPERVISOR_ID, dueDate
            );

            assertThat(action.getId()).isEqualTo(ACTION_ID);
            assertThat(action.getEventId()).isEqualTo(EVENT_ID);
            assertThat(action.getDescription()).isEqualTo("Instalar guarda protectora");
            assertThat(action.getResponsibleWorkerId()).isEqualTo(WORKER_ID);
            assertThat(action.getAssignedByUserId()).isEqualTo(SUPERVISOR_ID);
            assertThat(action.getDueDate()).isEqualTo(dueDate);
            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.PENDING);
            assertThat(action.getVerifiedByUserId()).isNull();
            assertThat(action.getCompletedAt()).isNull();
            assertThat(action.getVerifiedAt()).isNull();
            assertThat(action.getCancellationReason()).isNull();
        }

        @Test
        @DisplayName("1.2 Rechaza assignedByUserId nulo o descripción en blanco")
        void rejectsInvalidParametersOnCreate() {
            assertThatThrownBy(() -> SigCorrectiveAction.create(ACTION_ID, EVENT_ID, "Desc", WORKER_ID, null, null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("assignedByUserId");

            assertThatThrownBy(() -> SigCorrectiveAction.create(ACTION_ID, EVENT_ID, "   ", WORKER_ID, SUPERVISOR_ID, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("description must not be blank");
        }
    }

    @Nested
    @DisplayName("2. Action Lifecycle Transitions")
    class LifecycleTests {

        @Test
        @DisplayName("2.1 PENDING -> IN_PROGRESS -> COMPLETED -> VERIFIED")
        void normalHappyPathLifecycle() {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Limpiar derrames", WORKER_ID, SUPERVISOR_ID, null
            );

            action.start();
            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.IN_PROGRESS);

            Instant completedAt = Instant.now();
            action.complete(completedAt);
            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.COMPLETED);
            assertThat(action.getCompletedAt()).isEqualTo(completedAt);

            Instant verifiedAt = Instant.now();
            action.verify(INSPECTOR_ID, verifiedAt, "Inspección conforme");
            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.VERIFIED);
            assertThat(action.getVerifiedByUserId()).isEqualTo(INSPECTOR_ID);
            assertThat(action.getVerifiedAt()).isEqualTo(verifiedAt);
            assertThat(action.getVerificationNotes()).isEqualTo("Inspección conforme");
        }

        @Test
        @DisplayName("2.2 No se puede verificar directamente desde PENDING o IN_PROGRESS")
        void cannotVerifyPrematurely() {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Tarea", WORKER_ID, SUPERVISOR_ID, null
            );

            assertThatThrownBy(() -> action.verify(INSPECTOR_ID, Instant.now(), "Nota"))
                    .isInstanceOf(InvalidSigStateTransitionException.class)
                    .hasMessageContaining("Cannot verify action from status: PENDING");

            action.start();
            assertThatThrownBy(() -> action.verify(INSPECTOR_ID, Instant.now(), "Nota"))
                    .isInstanceOf(InvalidSigStateTransitionException.class)
                    .hasMessageContaining("Cannot verify action from status: IN_PROGRESS");
        }

        @Test
        @DisplayName("2.3 rejectVerification regresa de COMPLETED a IN_PROGRESS si la verificación no fue satisfactoria")
        void rejectVerificationReturnsToInProgress() {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Tarea", WORKER_ID, SUPERVISOR_ID, null
            );
            action.start();
            action.complete(Instant.now());

            action.rejectVerification("La guarda sigue floja, ajustar pernos");
            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.IN_PROGRESS);
            assertThat(action.getVerificationNotes()).contains("La guarda sigue floja");
        }

        @Test
        @DisplayName("2.4 cancel requiere motivo no en blanco, usuario y fecha")
        void cancelRequiresReasonAndActor() {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Tarea", WORKER_ID, SUPERVISOR_ID, null
            );

            assertThatThrownBy(() -> action.cancel("   ", SUPERVISOR_ID, Instant.now()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cancellationReason must not be blank");

            assertThatThrownBy(() -> action.cancel("Motivo", null, Instant.now()))
                    .isInstanceOf(NullPointerException.class);

            Instant cancelledAt = Instant.now();
            action.cancel("Proceso descontinuado", SUPERVISOR_ID, cancelledAt);

            assertThat(action.getStatus()).isEqualTo(SigCorrectiveActionStatus.CANCELLED);
            assertThat(action.getCancellationReason()).isEqualTo("Proceso descontinuado");
            assertThat(action.getCancelledByUserId()).isEqualTo(SUPERVISOR_ID);
            assertThat(action.getCancelledAt()).isEqualTo(cancelledAt);
        }

        @Test
        @DisplayName("2.5 VERIFIED y CANCELLED son terminales")
        void verifiedAndCancelledAreTerminal() {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    ACTION_ID, EVENT_ID, "Tarea", WORKER_ID, SUPERVISOR_ID, null
            );
            action.start();
            action.complete(Instant.now());
            action.verify(INSPECTOR_ID, Instant.now(), "OK");

            assertThatThrownBy(action::start)
                    .isInstanceOf(InvalidSigStateTransitionException.class);
            assertThatThrownBy(() -> action.cancel("Motivo", SUPERVISOR_ID, Instant.now()))
                    .isInstanceOf(InvalidSigStateTransitionException.class);
        }
    }
}
