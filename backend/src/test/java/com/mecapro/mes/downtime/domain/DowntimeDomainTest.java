package com.mecapro.mes.downtime.domain;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.identity.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Downtime Domain Entities Unit Tests")
class DowntimeDomainTest {

    @Test
    @DisplayName("DowntimeCategory contains only the 4 canonical values")
    void downtimeCategoryCanonicalValues() {
        assertThat(DowntimeCategory.values()).containsExactlyInAnyOrder(
                DowntimeCategory.OPERACIONAL,
                DowntimeCategory.TECNICA,
                DowntimeCategory.LOGISTICA,
                DowntimeCategory.CALIDAD
        );
    }

    @Test
    @DisplayName("DowntimeReason entity preserves immutable properties and equals/hashCode")
    void downtimeReasonEntityBehavior() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        DowntimeReason reason = new DowntimeReason(
                id, "CAMBIO_HERRAMIENTA_PROGRAMADO", "Cambio de Herramienta Programado",
                DowntimeCategory.OPERACIONAL, true, true, now
        );

        assertThat(reason.getId()).isEqualTo(id);
        assertThat(reason.getCode()).isEqualTo("CAMBIO_HERRAMIENTA_PROGRAMADO");
        assertThat(reason.getName()).isEqualTo("Cambio de Herramienta Programado");
        assertThat(reason.getCategory()).isEqualTo(DowntimeCategory.OPERACIONAL);
        assertThat(reason.isPlanned()).isTrue();
        assertThat(reason.isActive()).isTrue();
        assertThat(reason.getCreatedAt()).isEqualTo(now);

        DowntimeReason sameId = new DowntimeReason(
                id, "OTHER", "Other", DowntimeCategory.TECNICA, false, false, now
        );
        assertThat(reason).isEqualTo(sameId);
        assertThat(reason.hashCode()).isEqualTo(sameId.hashCode());
    }

    @Test
    @DisplayName("DowntimeEvent.start factory sets open state with null ended fields")
    void downtimeEventCreationActiveState() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User user = Mockito.mock(User.class);
        Instant startedAt = Instant.now();
        String note = "Herramienta desgastada";

        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, startedAt, note, user);

        assertThat(event.getId()).isEqualTo(eventId);
        assertThat(event.getOperationExecution()).isSameAs(execution);
        assertThat(event.getReason()).isSameAs(reason);
        assertThat(event.getStartedAt()).isEqualTo(startedAt);
        assertThat(event.getNote()).isEqualTo(note);
        assertThat(event.getStartedByUser()).isSameAs(user);
        assertThat(event.getEndedAt()).isNull();
        assertThat(event.getDurationSeconds()).isNull();
        assertThat(event.getEndedByUser()).isNull();
        assertThat(event.isActive()).isTrue();
        assertThat(event.isClosed()).isFalse();
    }

    @Test
    @DisplayName("DowntimeEvent validates note length <= 500 chars")
    void downtimeEventNoteValidation() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User user = Mockito.mock(User.class);
        Instant startedAt = Instant.now();

        // 500 chars is valid
        String note500 = "a".repeat(500);
        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, startedAt, note500, user);
        assertThat(event.getNote()).hasSize(500);

        // 501 chars is rejected
        String note501 = "a".repeat(501);
        assertThatThrownBy(() -> DowntimeEvent.start(eventId, execution, reason, startedAt, note501, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("500");
    }

    @Test
    @DisplayName("DowntimeEvent.end calculates durationSeconds automatically and sets endedByUser and updatedAt")
    void downtimeEventEndSuccessfully() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User startUser = Mockito.mock(User.class);
        User endUser = Mockito.mock(User.class);
        Instant startedAt = Instant.parse("2026-09-19T10:00:00Z");
        Instant endedAt = Instant.parse("2026-09-19T10:15:30Z"); // 15m 30s = 930s

        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, startedAt, "Nota inicial", startUser);
        event.end(endedAt, endUser);

        assertThat(event.getEndedAt()).isEqualTo(endedAt);
        assertThat(event.getEndedByUser()).isSameAs(endUser);
        assertThat(event.getDurationSeconds()).isEqualTo(930L);
        assertThat(event.getUpdatedAt()).isEqualTo(endedAt);
        assertThat(event.getNote()).isEqualTo("Nota inicial"); // note remains immutable
        assertThat(event.isActive()).isFalse();
        assertThat(event.isClosed()).isTrue();
    }

    @Test
    @DisplayName("No public setter or method exists to supply durationSeconds externally")
    void noPublicDurationSecondsSetterExists() {
        boolean hasDurationSetter = Arrays.stream(DowntimeEvent.class.getMethods())
                .anyMatch(m -> m.getName().equalsIgnoreCase("setDurationSeconds")
                        || (m.getName().equals("end") && m.getParameterCount() > 2)
                        || m.getName().equals("close")
                        || m.getName().equals("createActive"));
        assertThat(hasDurationSetter).isFalse();
    }

    @Test
    @DisplayName("DowntimeEvent.end rejects endedAt earlier than startedAt")
    void downtimeEventEndRejectsEarlierEndedAt() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User user = Mockito.mock(User.class);
        Instant startedAt = Instant.parse("2026-09-19T10:00:00Z");
        Instant earlier = Instant.parse("2026-09-19T09:59:59Z");

        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, startedAt, null, user);
        assertThatThrownBy(() -> event.end(earlier, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startedAt");
    }

    @Test
    @DisplayName("DowntimeEvent.end rejects double close")
    void downtimeEventRejectsDoubleClose() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User user = Mockito.mock(User.class);
        Instant startedAt = Instant.parse("2026-09-19T10:00:00Z");
        Instant endedAt = Instant.parse("2026-09-19T10:10:00Z");

        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, startedAt, null, user);
        event.end(endedAt, user);

        assertThatThrownBy(() -> event.end(endedAt.plusSeconds(60), user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already closed");
    }

    @Test
    @DisplayName("DowntimeEvent validates non-null requirements on construction and close")
    void downtimeEventNullValidations() {
        UUID eventId = UUID.randomUUID();
        OperationExecution execution = Mockito.mock(OperationExecution.class);
        DowntimeReason reason = Mockito.mock(DowntimeReason.class);
        User user = Mockito.mock(User.class);
        Instant now = Instant.now();

        assertThatThrownBy(() -> DowntimeEvent.start(null, execution, reason, now, null, user))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DowntimeEvent.start(eventId, null, reason, now, null, user))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DowntimeEvent.start(eventId, execution, null, now, null, user))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DowntimeEvent.start(eventId, execution, reason, null, null, user))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> DowntimeEvent.start(eventId, execution, reason, now, null, null))
                .isInstanceOf(NullPointerException.class);

        DowntimeEvent event = DowntimeEvent.start(eventId, execution, reason, now, null, user);
        assertThatThrownBy(() -> event.end(null, user))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> event.end(now.plusSeconds(10), null))
                .isInstanceOf(NullPointerException.class);
    }
}
