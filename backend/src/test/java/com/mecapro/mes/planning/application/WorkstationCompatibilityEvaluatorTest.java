package com.mecapro.mes.planning.application;

import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WorkstationCompatibilityEvaluator Unit Tests")
class WorkstationCompatibilityEvaluatorTest {

    @Mock
    private MachineAssignmentRepository machineAssignmentRepository;

    private WorkstationCompatibilityEvaluator evaluator;

    private Capability capTorno;
    private Capability capFresa;
    private Capability capCalidad;

    @BeforeEach
    void setUp() {
        evaluator = new WorkstationCompatibilityEvaluator(machineAssignmentRepository);
        Instant now = Instant.now();
        capTorno = new Capability(UUID.randomUUID(), "CAP-TORNO", "Torneado", "Desc", now);
        capFresa = new Capability(UUID.randomUUID(), "CAP-FRESA", "Fresado", "Desc", now);
        capCalidad = new Capability(UUID.randomUUID(), "CAP-CALIDAD", "Calidad", "Desc", now);
    }

    private Workstation createWorkstation(WorkstationType type, WorkstationStatus status, Set<Capability> caps) {
        Instant now = Instant.now();
        Workstation ws = new Workstation(
                UUID.randomUUID(), mock(Area.class), "WS-01", "Workstation 1",
                type, status, now, now
        );
        ws.setCapabilities(caps);
        return ws;
    }

    private Machine createMachine(OperationalStatus opStatus, boolean active, Set<Capability> caps) {
        Instant now = Instant.now();
        Machine m = new Machine(
                UUID.randomUUID(), mock(com.mecapro.mes.organization.domain.Company.class), "M-01", "Machine 1", "CNC",
                "Man", "Mod", "SN1", opStatus, active, now, now
        );
        m.setCapabilities(caps);
        return m;
    }

    private Operation createOperation(String opType, Set<Capability> reqCaps) {
        Instant now = Instant.now();
        Operation op = new Operation(
                UUID.randomUUID(), mock(Hp.class), 1, "OP-01", opType, "Desc",
                30, OperationStatus.READY, mock(com.mecapro.mes.identity.domain.User.class), now, now
        );
        op.setRequiredCapabilities(reqCaps);
        return op;
    }

    @Test
    @DisplayName("1. Machine WS + active usable machine + caps suficientes -> compatible")
    void machineWsUsableMachineSufficientCapsCompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
        assertThatCode(() -> evaluator.validateCompatibility(op, ws)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("2. Machine WS sin active assignment -> incompatible")
    void machineWsWithoutActiveAssignmentIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Set.of(capTorno));
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.empty());

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("No active machine assigned");
    }

    @Test
    @DisplayName("3. Machine inactive -> incompatible")
    void machineInactiveIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, false, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("inactive");
    }

    @Test
    @DisplayName("4. Machine en MANTENIMIENTO -> incompatible")
    void machineMantenimientoIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.MANTENIMIENTO, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("MANTENIMIENTO");
    }

    @Test
    @DisplayName("5. Machine en FUERA_DE_SERVICIO -> incompatible")
    void machineFueraDeServicioIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.FUERA_DE_SERVICIO, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("FUERA_DE_SERVICIO");
    }

    @Test
    @DisplayName("6. Machine en OPERATIVA -> compatible")
    void machineOperativaCompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
    }

    @Test
    @DisplayName("7. Machine en EN_PRODUCCION -> compatible")
    void machineEnProduccionCompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.EN_PRODUCCION, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
    }

    @Test
    @DisplayName("8. Machine en DETENIDA -> compatible")
    void machineDetenidaCompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.DETENIDA, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
    }

    @Test
    @DisplayName("9. Missing required capability -> incompatible")
    void missingRequiredCapabilityIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("FRESADO", Set.of(capTorno, capFresa));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("missing required capabilities");
    }

    @Test
    @DisplayName("10. Workstation direct cap + machine cap forman union correcta")
    void workstationAndMachineCapabilitiesUnion() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Set.of(capCalidad));
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capTorno));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("COMPLEJO", Set.of(capCalidad, capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
    }

    @Test
    @DisplayName("11. Non-machine WS no necesita MachineAssignment")
    void nonMachineWsDoesNotNeedMachineAssignment() {
        Workstation ws = createWorkstation(WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, Set.of(capCalidad));

        Operation op = createOperation("HIDRAULICA", Set.of(capCalidad));

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
        assertThatCode(() -> evaluator.validateCompatibility(op, ws)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("12. Non-machine WS no usa capabilities de maquina accidental")
    void nonMachineWsDoesNotUseAccidentalMachineCapabilities() {
        Workstation ws = createWorkstation(WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, Collections.emptySet());

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
    }

    @Test
    @DisplayName("13. Empty required caps respeta structural rules")
    void emptyRequiredCapsRespectsStructuralRules() {
        // Para MAQUINA_CNC sin asignacion activa -> rechazada aunque required caps sea vacio
        Workstation wsMachine = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsMachine.getId()))
                .thenReturn(Optional.empty());

        Operation opEmpty = createOperation("GENERAL", Collections.emptySet());

        assertThat(evaluator.isCompatible(opEmpty, wsMachine)).isFalse();

        // Para BANCO_HIDRAULICO -> compatible con required caps vacio
        Workstation wsBanco = createWorkstation(WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, Collections.emptySet());
        assertThat(evaluator.isCompatible(opEmpty, wsBanco)).isTrue();
    }

    @Test
    @DisplayName("14. operationType no influye en las capabilities inferidas")
    void operationTypeDoesNotInferCapabilities() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capFresa));
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        // El texto "TORNEADO_CNC" en operationType NO debe hacer que requiera capTorno si requiredCapabilities está vacío
        Operation op = createOperation("TORNEADO_CNC", Collections.emptySet());

        assertThat(evaluator.isCompatible(op, ws)).isTrue();
    }

    @Test
    @DisplayName("15. Machine con operationalStatus null o no-whitelist -> incompatible (fail-closed)")
    void machineOperationalStatusNullOrUnrecognizedIncompatible() {
        Workstation ws = createWorkstation(WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, Collections.emptySet());
        Machine machine = createMachine(OperationalStatus.OPERATIVA, true, Set.of(capTorno));
        machine.setOperationalStatus(null);
        MachineAssignment assignment = MachineAssignment.create(machine, ws, "Assign", "admin", Instant.now());
        when(machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(ws.getId()))
                .thenReturn(Optional.of(assignment));

        Operation op = createOperation("TORNEADO", Set.of(capTorno));

        assertThat(evaluator.isCompatible(op, ws)).isFalse();
        assertThatThrownBy(() -> evaluator.validateCompatibility(op, ws))
                .isInstanceOf(IncompatibleWorkstationException.class)
                .hasMessageContaining("not available");
    }
}
