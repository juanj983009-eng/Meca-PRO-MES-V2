package com.mecapro.mes.planning.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.production.domain.Operation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OperationSchedule Domain Entity Unit Tests")
class OperationScheduleDomainTest {

    @Test
    @DisplayName("Creates scheduled OperationSchedule with required fields")
    void createsScheduledOperationSchedule() {
        UUID id = UUID.randomUUID();
        Operation operation = Mockito.mock(Operation.class);
        Workstation workstation = Mockito.mock(Workstation.class);
        Shift shift = Mockito.mock(Shift.class);
        User scheduler = Mockito.mock(User.class);
        LocalDate date = LocalDate.of(2026, 9, 20);
        Instant now = Instant.now();

        OperationSchedule schedule = new OperationSchedule(
                id, operation, workstation, shift, null, date, 1,
                scheduler, now, now, now
        );

        assertThat(schedule.getId()).isEqualTo(id);
        assertThat(schedule.getOperation()).isSameAs(operation);
        assertThat(schedule.getWorkstation()).isSameAs(workstation);
        assertThat(schedule.getShift()).isSameAs(shift);
        assertThat(schedule.getPreviousSchedule()).isNull();
        assertThat(schedule.getScheduledDate()).isEqualTo(date);
        assertThat(schedule.getQueuePosition()).isEqualTo(1);
        assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);
        assertThat(schedule.getScheduledBy()).isSameAs(scheduler);
        assertThat(schedule.getScheduledAt()).isEqualTo(now);
        assertThat(schedule.getCreatedAt()).isEqualTo(now);
        assertThat(schedule.getUpdatedAt()).isEqualTo(now);
        assertThat(schedule.getRescheduledBy()).isNull();
        assertThat(schedule.getRescheduledAt()).isNull();
        assertThat(schedule.getRescheduleReason()).isNull();
        assertThat(schedule.getCancelledBy()).isNull();
        assertThat(schedule.getCancelledAt()).isNull();
        assertThat(schedule.getCancellationReason()).isNull();
    }

    @Test
    @DisplayName("Constructor enforces non-null required fields")
    void constructorEnforcesNonNullFields() {
        UUID id = UUID.randomUUID();
        Operation op = Mockito.mock(Operation.class);
        Workstation ws = Mockito.mock(Workstation.class);
        Shift shift = Mockito.mock(Shift.class);
        User user = Mockito.mock(User.class);
        LocalDate date = LocalDate.now();
        Instant now = Instant.now();

        assertThatThrownBy(() -> new OperationSchedule(null, op, ws, shift, null, date, 1, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("id");
        assertThatThrownBy(() -> new OperationSchedule(id, null, ws, shift, null, date, 1, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("operation");
        assertThatThrownBy(() -> new OperationSchedule(id, op, null, shift, null, date, 1, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("workstation");
        assertThatThrownBy(() -> new OperationSchedule(id, op, ws, null, null, date, 1, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("shift");
        assertThatThrownBy(() -> new OperationSchedule(id, op, ws, shift, null, null, 1, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("scheduledDate");
        assertThatThrownBy(() -> new OperationSchedule(id, op, ws, shift, null, date, null, user, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("queuePosition");
        assertThatThrownBy(() -> new OperationSchedule(id, op, ws, shift, null, date, 1, null, now, now, now))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("scheduledBy");
    }

    @Test
    @DisplayName("markRescheduled transitions status to RESCHEDULED and sets audit fields")
    void markRescheduledSetsAuditFields() {
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(Workstation.class),
                Mockito.mock(Shift.class), null, LocalDate.now(), 1,
                Mockito.mock(User.class), Instant.now(), Instant.now(), Instant.now()
        );

        User rescheduler = Mockito.mock(User.class);
        Instant reschedAt = Instant.now();
        String reason = "Maintenance on machine";
        Instant updatedAt = Instant.now();

        schedule.markRescheduled(rescheduler, reschedAt, reason, updatedAt);

        assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.RESCHEDULED);
        assertThat(schedule.getRescheduledBy()).isSameAs(rescheduler);
        assertThat(schedule.getRescheduledAt()).isEqualTo(reschedAt);
        assertThat(schedule.getRescheduleReason()).isEqualTo(reason);
        assertThat(schedule.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    @DisplayName("markCancelled transitions status to CANCELLED and sets audit fields")
    void markCancelledSetsAuditFields() {
        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(Workstation.class),
                Mockito.mock(Shift.class), null, LocalDate.now(), 1,
                Mockito.mock(User.class), Instant.now(), Instant.now(), Instant.now()
        );

        User canceller = Mockito.mock(User.class);
        Instant cancelledAt = Instant.now();
        String reason = "Client order cancelled";
        Instant updatedAt = Instant.now();

        schedule.markCancelled(canceller, cancelledAt, reason, updatedAt);

        assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.CANCELLED);
        assertThat(schedule.getCancelledBy()).isSameAs(canceller);
        assertThat(schedule.getCancelledAt()).isEqualTo(cancelledAt);
        assertThat(schedule.getCancellationReason()).isEqualTo(reason);
        assertThat(schedule.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    @DisplayName("equals and hashCode rely strictly on ID without touching relations")
    void equalsAndHashCodeRelyOnId() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        OperationSchedule s1 = new OperationSchedule(
                id1, Mockito.mock(Operation.class), Mockito.mock(Workstation.class),
                Mockito.mock(Shift.class), null, LocalDate.now(), 1,
                Mockito.mock(User.class), Instant.now(), Instant.now(), Instant.now()
        );
        OperationSchedule s1SameId = new OperationSchedule(
                id1, Mockito.mock(Operation.class), Mockito.mock(Workstation.class),
                Mockito.mock(Shift.class), null, LocalDate.now(), 2,
                Mockito.mock(User.class), Instant.now(), Instant.now(), Instant.now()
        );
        OperationSchedule s2 = new OperationSchedule(
                id2, Mockito.mock(Operation.class), Mockito.mock(Workstation.class),
                Mockito.mock(Shift.class), null, LocalDate.now(), 1,
                Mockito.mock(User.class), Instant.now(), Instant.now(), Instant.now()
        );

        assertThat(s1).isEqualTo(s1SameId);
        assertThat(s1.hashCode()).isEqualTo(s1SameId.hashCode());
        assertThat(s1).isNotEqualTo(s2);
    }
}
