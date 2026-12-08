package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import com.mecapro.mes.sig.domain.exception.PendingCorrectiveActionsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigEvent Domain Aggregate & Invariants Unit Tests")
class SigEventDomainTest {

    private static final UUID EVENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000102");
    private static final UUID PLANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000103");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000104");
    private static final UUID INVESTIGATOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000105");

    private SigEvent createSampleEvent() {
        Instant now = Instant.now();
        return SigEvent.create(
                EVENT_ID, COMPANY_ID, PLANT_ID, null, null, null, null,
                USER_ID, SigEventType.UNSAFE_CONDITION, SigSeverity.MEDIUM,
                now, now, "Derrame de aceite en pasillo", "Aceite cerca de torno CNC", "Limpieza con trapos"
        );
    }

    @Nested
    @DisplayName("1. Event Creation & Factory Validation")
    class CreationTests {

        @Test
        @DisplayName("1.1 create inicializa evento en estado REPORTED con campos obligatorios")
        void createInitializesReportedEvent() {
            Instant now = Instant.now();
            UUID areaId = UUID.randomUUID();
            UUID workstationId = UUID.randomUUID();
            UUID machineId = UUID.randomUUID();
            UUID workerId = UUID.randomUUID();

            SigEvent event = SigEvent.create(
                    EVENT_ID, COMPANY_ID, PLANT_ID, areaId, workstationId, machineId, workerId,
                    USER_ID, SigEventType.ACCIDENT, SigSeverity.HIGH,
                    now, now, "Corte en mano izquierda", "Operario sufrió corte al cambiar inserto", "Primeros auxilios"
            );

            assertThat(event.getId()).isEqualTo(EVENT_ID);
            assertThat(event.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(event.getPlantId()).isEqualTo(PLANT_ID);
            assertThat(event.getAreaId()).isEqualTo(areaId);
            assertThat(event.getWorkstationId()).isEqualTo(workstationId);
            assertThat(event.getMachineId()).isEqualTo(machineId);
            assertThat(event.getAffectedWorkerId()).isEqualTo(workerId);
            assertThat(event.getReportedByUserId()).isEqualTo(USER_ID);
            assertThat(event.getType()).isEqualTo(SigEventType.ACCIDENT);
            assertThat(event.getSeverity()).isEqualTo(SigSeverity.HIGH);
            assertThat(event.getStatus()).isEqualTo(SigEventStatus.REPORTED);
            assertThat(event.getTitle()).isEqualTo("Corte en mano izquierda");
            assertThat(event.getDescription()).isEqualTo("Operario sufrió corte al cambiar inserto");
            assertThat(event.getImmediateAction()).isEqualTo("Primeros auxilios");
            assertThat(event.getOccurredAt()).isEqualTo(now);
            assertThat(event.getReportedAt()).isEqualTo(now);
            assertThat(event.getInvestigatedByUserId()).isNull();
            assertThat(event.getClosedAt()).isNull();
        }

        @Test
        @DisplayName("1.2 Rechaza IDs obligatorios nulos")
        void rejectsNullMandatoryIds() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> SigEvent.create(null, COMPANY_ID, PLANT_ID, null, null, null, null, USER_ID, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "T", "D", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> SigEvent.create(EVENT_ID, null, PLANT_ID, null, null, null, null, USER_ID, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "T", "D", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> SigEvent.create(EVENT_ID, COMPANY_ID, null, null, null, null, null, USER_ID, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "T", "D", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> SigEvent.create(EVENT_ID, COMPANY_ID, PLANT_ID, null, null, null, null, null, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "T", "D", null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("1.3 Rechaza título o descripción en blanco")
        void rejectsBlankTitleOrDescription() {
            Instant now = Instant.now();
            assertThatThrownBy(() -> SigEvent.create(EVENT_ID, COMPANY_ID, PLANT_ID, null, null, null, null, USER_ID, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "   ", "Desc", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("title must not be blank");

            assertThatThrownBy(() -> SigEvent.create(EVENT_ID, COMPANY_ID, PLANT_ID, null, null, null, null, USER_ID, SigEventType.INCIDENT, SigSeverity.LOW, now, now, "Title", "  ", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("description must not be blank");
        }

        @ParameterizedTest
        @EnumSource(SigEventType.class)
        @DisplayName("1.4 Soporta los 5 tipos canónicos de evento")
        void supportsAllEventTypes(SigEventType type) {
            Instant now = Instant.now();
            SigEvent event = SigEvent.create(EVENT_ID, COMPANY_ID, PLANT_ID, null, null, null, null, USER_ID, type, SigSeverity.LOW, now, now, "Title", "Desc", null);
            assertThat(event.getType()).isEqualTo(type);
        }
    }

    @Nested
    @DisplayName("2. State Machine Transitions")
    class TransitionTests {

        @Test
        @DisplayName("2.1 REPORTED -> UNDER_INVESTIGATION registra investigador")
        void reportedToUnderInvestigation() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);

            assertThat(event.getStatus()).isEqualTo(SigEventStatus.UNDER_INVESTIGATION);
            assertThat(event.getInvestigatedByUserId()).isEqualTo(INVESTIGATOR_ID);
        }

        @Test
        @DisplayName("2.2 startInvestigation requiere investigador no nulo")
        void startInvestigationRequiresInvestigator() {
            SigEvent event = createSampleEvent();
            assertThatThrownBy(() -> event.startInvestigation(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("2.3 REPORTED -> DISMISSED registra justificación y cierra terminalmente")
        void reportedToDismissed() {
            SigEvent event = createSampleEvent();
            Instant now = Instant.now();
            event.dismiss("Reporte duplicado con EV-2026-004", now);

            assertThat(event.getStatus()).isEqualTo(SigEventStatus.DISMISSED);
            assertThat(event.getClosedAt()).isEqualTo(now);
            assertThat(event.getInvestigationNotes()).contains("Reporte duplicado");
        }

        @Test
        @DisplayName("2.4 UNDER_INVESTIGATION -> ACTIONS_PENDING")
        void underInvestigationToActionsPending() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            assertThat(event.getStatus()).isEqualTo(SigEventStatus.ACTIONS_PENDING);
        }

        @Test
        @DisplayName("2.5 UNDER_INVESTIGATION -> CLOSED directo sin acciones si se constata no requerir medidas")
        void underInvestigationDirectToClosedWithoutActions() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            Instant now = Instant.now();
            event.close(Collections.emptyList(), now);

            assertThat(event.getStatus()).isEqualTo(SigEventStatus.CLOSED);
            assertThat(event.getClosedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("2.6 REPORTED -> CLOSED directo es rechazado (debe investigarse primero)")
        void reportedDirectToClosedIsRejected() {
            SigEvent event = createSampleEvent();
            assertThatThrownBy(() -> event.close(Collections.emptyList(), Instant.now()))
                    .isInstanceOf(InvalidSigStateTransitionException.class)
                    .hasMessageContaining("Cannot close event from status: REPORTED");
        }
    }

    @Nested
    @DisplayName("3. Closing Invariants with Corrective Actions")
    class ClosingInvariantTests {

        private SigCorrectiveAction createAction(SigCorrectiveActionStatus status) {
            SigCorrectiveAction action = SigCorrectiveAction.create(
                    UUID.randomUUID(), EVENT_ID, "Reparar guarda de seguridad", null, USER_ID, null
            );
            if (status == SigCorrectiveActionStatus.IN_PROGRESS) {
                action.start();
            } else if (status == SigCorrectiveActionStatus.COMPLETED) {
                action.start();
                action.complete(Instant.now());
            } else if (status == SigCorrectiveActionStatus.VERIFIED) {
                action.start();
                action.complete(Instant.now());
                action.verify(INVESTIGATOR_ID, Instant.now(), "Guarda reparada correctamente");
            } else if (status == SigCorrectiveActionStatus.CANCELLED) {
                action.cancel("Máquina fue dada de baja", USER_ID, Instant.now());
            }
            return action;
        }

        @Test
        @DisplayName("3.1 ACTIONS_PENDING NO puede cerrar si tiene acción en PENDING")
        void cannotCloseWithPendingAction() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            SigCorrectiveAction pendingAction = createAction(SigCorrectiveActionStatus.PENDING);
            assertThatThrownBy(() -> event.close(List.of(pendingAction), Instant.now()))
                    .isInstanceOf(PendingCorrectiveActionsException.class)
                    .hasMessageContaining("unresolved or unverified actions");
        }

        @Test
        @DisplayName("3.2 ACTIONS_PENDING NO puede cerrar si tiene acción en IN_PROGRESS")
        void cannotCloseWithInProgressAction() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            SigCorrectiveAction inProgressAction = createAction(SigCorrectiveActionStatus.IN_PROGRESS);
            assertThatThrownBy(() -> event.close(List.of(inProgressAction), Instant.now()))
                    .isInstanceOf(PendingCorrectiveActionsException.class);
        }

        @Test
        @DisplayName("3.3 ACTIONS_PENDING NO puede cerrar si tiene acción en COMPLETED (debe verificarse)")
        void cannotCloseWithCompletedUnverifiedAction() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            SigCorrectiveAction completedAction = createAction(SigCorrectiveActionStatus.COMPLETED);
            assertThatThrownBy(() -> event.close(List.of(completedAction), Instant.now()))
                    .isInstanceOf(PendingCorrectiveActionsException.class);
        }

        @Test
        @DisplayName("3.4 ACTIONS_PENDING cierra exitosamente cuando el 100% de acciones están VERIFIED")
        void closesSuccessfullyWhenAllActionsVerified() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            SigCorrectiveAction action1 = createAction(SigCorrectiveActionStatus.VERIFIED);
            SigCorrectiveAction action2 = createAction(SigCorrectiveActionStatus.VERIFIED);

            Instant now = Instant.now();
            event.close(List.of(action1, action2), now);

            assertThat(event.getStatus()).isEqualTo(SigEventStatus.CLOSED);
            assertThat(event.getClosedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("3.5 ACTIONS_PENDING cierra exitosamente con mezcla de VERIFIED y CANCELLED justificada")
        void closesSuccessfullyWithVerifiedAndCancelled() {
            SigEvent event = createSampleEvent();
            event.startInvestigation(INVESTIGATOR_ID);
            event.requireActions();

            SigCorrectiveAction action1 = createAction(SigCorrectiveActionStatus.VERIFIED);
            SigCorrectiveAction action2 = createAction(SigCorrectiveActionStatus.CANCELLED);

            event.close(List.of(action1, action2), Instant.now());
            assertThat(event.getStatus()).isEqualTo(SigEventStatus.CLOSED);
        }

        @Test
        @DisplayName("3.6 CLOSED y DISMISSED son terminales: no permiten transiciones posteriores")
        void terminalStatesRejectFurtherTransitions() {
            SigEvent closedEvent = createSampleEvent();
            closedEvent.startInvestigation(INVESTIGATOR_ID);
            closedEvent.close(Collections.emptyList(), Instant.now());

            assertThatThrownBy(() -> closedEvent.startInvestigation(INVESTIGATOR_ID))
                    .isInstanceOf(InvalidSigStateTransitionException.class);
            assertThatThrownBy(() -> closedEvent.dismiss("Razón", Instant.now()))
                    .isInstanceOf(InvalidSigStateTransitionException.class);

            SigEvent dismissedEvent = createSampleEvent();
            dismissedEvent.dismiss("Desestimado", Instant.now());

            assertThatThrownBy(() -> dismissedEvent.startInvestigation(INVESTIGATOR_ID))
                    .isInstanceOf(InvalidSigStateTransitionException.class);
        }
    }
}
