package com.mecapro.mes.execution.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.Machine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OperationExecution Domain Entity Unit Tests")
class OperationExecutionDomainTest {

    @Test
    @DisplayName("A. OperationExecutionStatus contiene exactamente IN_PROGRESS y COMPLETED")
    void verifiesOperationExecutionStatusValues() {
        assertThat(OperationExecutionStatus.values())
                .containsExactlyInAnyOrder(OperationExecutionStatus.IN_PROGRESS, OperationExecutionStatus.COMPLETED);
    }

    @Test
    @DisplayName("B. OperationScheduleStatus contiene STARTED")
    void verifiesOperationScheduleStatusContainsStarted() {
        assertThat(Arrays.stream(OperationScheduleStatus.values()).map(Enum::name))
                .contains("STARTED", "SCHEDULED", "RESCHEDULED", "CANCELLED");
    }

    @Test
    @DisplayName("C. Crear execution válida: status IN_PROGRESS con campos requeridos")
    void createsValidExecutionWithInProgressStatus() {
        UUID id = UUID.randomUUID();
        Operation op = Mockito.mock(Operation.class);
        OperationSchedule sched = Mockito.mock(OperationSchedule.class);
        Workstation ws = Mockito.mock(Workstation.class);
        Machine mach = Mockito.mock(Machine.class);
        Device dev = Mockito.mock(Device.class);
        Worker worker = Mockito.mock(Worker.class);
        User user = Mockito.mock(User.class);
        Shift shift = Mockito.mock(Shift.class);
        Instant startedAt = Instant.now();

        OperationExecution exec = OperationExecution.start(
                id, op, sched, ws, mach, dev, worker, user, shift, startedAt
        );

        assertThat(exec.getId()).isEqualTo(id);
        assertThat(exec.getOperation()).isSameAs(op);
        assertThat(exec.getOperationSchedule()).isSameAs(sched);
        assertThat(exec.getWorkstation()).isSameAs(ws);
        assertThat(exec.getMachine()).isSameAs(mach);
        assertThat(exec.getDevice()).isSameAs(dev);
        assertThat(exec.getWorker()).isSameAs(worker);
        assertThat(exec.getUser()).isSameAs(user);
        assertThat(exec.getShift()).isSameAs(shift);
        assertThat(exec.getStartedAt()).isEqualTo(startedAt);
        assertThat(exec.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
        assertThat(exec.getCompletedAt()).isNull();
        assertThat(exec.getProcessedQty()).isNull();
        assertThat(exec.getCreatedAt()).isEqualTo(startedAt);
        assertThat(exec.getUpdatedAt()).isEqualTo(startedAt);
    }

    @Test
    @DisplayName("D. machine null es permitida (estación manual sin máquina CNC)")
    void createsValidExecutionWithNullMachine() {
        UUID id = UUID.randomUUID();
        Operation op = Mockito.mock(Operation.class);
        OperationSchedule sched = Mockito.mock(OperationSchedule.class);
        Workstation ws = Mockito.mock(Workstation.class);
        Device dev = Mockito.mock(Device.class);
        Worker worker = Mockito.mock(Worker.class);
        User user = Mockito.mock(User.class);
        Shift shift = Mockito.mock(Shift.class);
        Instant startedAt = Instant.now();

        OperationExecution exec = OperationExecution.start(
                id, op, sched, ws, null, dev, worker, user, shift, startedAt
        );

        assertThat(exec.getMachine()).isNull();
        assertThat(exec.getStatus()).isEqualTo(OperationExecutionStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("E. Snapshots obligatorios no pueden ser null")
    void constructorEnforcesNonNullRequiredSnapshots() {
        UUID id = UUID.randomUUID();
        Operation op = Mockito.mock(Operation.class);
        OperationSchedule sched = Mockito.mock(OperationSchedule.class);
        Workstation ws = Mockito.mock(Workstation.class);
        Machine mach = Mockito.mock(Machine.class);
        Device dev = Mockito.mock(Device.class);
        Worker worker = Mockito.mock(Worker.class);
        User user = Mockito.mock(User.class);
        Shift shift = Mockito.mock(Shift.class);
        Instant startedAt = Instant.now();

        assertThatThrownBy(() -> OperationExecution.start(null, op, sched, ws, mach, dev, worker, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("id");

        assertThatThrownBy(() -> OperationExecution.start(id, null, sched, ws, mach, dev, worker, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("operation");

        assertThatThrownBy(() -> OperationExecution.start(id, op, null, ws, mach, dev, worker, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("operationSchedule");

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, null, mach, dev, worker, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("workstation");

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, ws, mach, null, worker, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("device");

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, ws, mach, dev, null, user, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("worker");

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, ws, mach, dev, worker, null, shift, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("user");

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, ws, mach, dev, worker, user, null, startedAt))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("shift");
    }

    @Test
    @DisplayName("F. startedAt es obligatorio")
    void constructorEnforcesNonNullStartedAt() {
        UUID id = UUID.randomUUID();
        Operation op = Mockito.mock(Operation.class);
        OperationSchedule sched = Mockito.mock(OperationSchedule.class);
        Workstation ws = Mockito.mock(Workstation.class);
        Machine mach = Mockito.mock(Machine.class);
        Device dev = Mockito.mock(Device.class);
        Worker worker = Mockito.mock(Worker.class);
        User user = Mockito.mock(User.class);
        Shift shift = Mockito.mock(Shift.class);

        assertThatThrownBy(() -> OperationExecution.start(id, op, sched, ws, mach, dev, worker, user, shift, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("startedAt");
    }

    @Test
    @DisplayName("G. Execution nueva inicializa completedAt y processedQty en null")
    void newExecutionInitializesCompletionFieldsAsNull() {
        OperationExecution exec = OperationExecution.start(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                Instant.now()
        );

        assertThat(exec.getCompletedAt()).isNull();
        assertThat(exec.getProcessedQty()).isNull();
    }

    @Test
    @DisplayName("H. Complete válido: transición IN_PROGRESS -> COMPLETED y asignación de cantidad y timestamp")
    void completeValidTransitionsStatusAndSetsFields() {
        Instant startedAt = Instant.now().minus(1, ChronoUnit.HOURS);
        OperationExecution exec = OperationExecution.start(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                startedAt
        );

        Instant completedAt = Instant.now();
        BigDecimal qty = new BigDecimal("25.000");

        exec.complete(qty, completedAt);

        assertThat(exec.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);
        assertThat(exec.getProcessedQty()).isEqualTo(qty);
        assertThat(exec.getCompletedAt()).isEqualTo(completedAt);
        assertThat(exec.getUpdatedAt()).isEqualTo(completedAt);
    }

    @Test
    @DisplayName("I. Complete con processedQty <= 0 o null es rechazado")
    void completeRejectsNonPositiveOrNullProcessedQty() {
        Instant startedAt = Instant.now().minus(1, ChronoUnit.HOURS);
        OperationExecution exec = OperationExecution.start(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                startedAt
        );

        assertThatThrownBy(() -> exec.complete(null, Instant.now()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("processedQty");

        assertThatThrownBy(() -> exec.complete(BigDecimal.ZERO, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("greater than zero");

        assertThatThrownBy(() -> exec.complete(new BigDecimal("-1.500"), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("greater than zero");
    }

    @Test
    @DisplayName("J. Complete con completedAt < startedAt o null es rechazado")
    void completeRejectsEarlierOrNullCompletedAt() {
        Instant startedAt = Instant.now();
        OperationExecution exec = OperationExecution.start(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                startedAt
        );

        assertThatThrownBy(() -> exec.complete(new BigDecimal("10.000"), null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("completedAt");

        assertThatThrownBy(() -> exec.complete(new BigDecimal("10.000"), startedAt.minus(1, ChronoUnit.MINUTES)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("earlier than startedAt");
    }

    @Test
    @DisplayName("K. Segundo complete sobre ejecución ya completada es rechazado")
    void secondCompleteRejectedWithIllegalStateException() {
        Instant startedAt = Instant.now().minus(1, ChronoUnit.HOURS);
        OperationExecution exec = OperationExecution.start(
                UUID.randomUUID(), Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                startedAt
        );

        exec.complete(new BigDecimal("10.000"), Instant.now());
        assertThat(exec.getStatus()).isEqualTo(OperationExecutionStatus.COMPLETED);

        assertThatThrownBy(() -> exec.complete(new BigDecimal("20.000"), Instant.now()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Cannot complete execution with status");
    }

    @Test
    @DisplayName("equals y hashCode dependen exclusivamente del ID")
    void equalsAndHashCodeRelyOnId() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        Instant now = Instant.now();

        OperationExecution e1 = OperationExecution.start(
                id1, Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                now
        );
        OperationExecution e1Same = OperationExecution.start(
                id1, Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                now
        );
        OperationExecution e2 = OperationExecution.start(
                id2, Mockito.mock(Operation.class), Mockito.mock(OperationSchedule.class),
                Mockito.mock(Workstation.class), null, Mockito.mock(Device.class),
                Mockito.mock(Worker.class), Mockito.mock(User.class), Mockito.mock(Shift.class),
                now
        );

        assertThat(e1).isEqualTo(e1Same);
        assertThat(e1.hashCode()).isEqualTo(e1Same.hashCode());
        assertThat(e1).isNotEqualTo(e2);
    }
}
