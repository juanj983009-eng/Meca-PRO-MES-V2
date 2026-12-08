package com.mecapro.mes.planning.application;

import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class WorkstationCompatibilityEvaluator {

    private final MachineAssignmentRepository machineAssignmentRepository;

    public WorkstationCompatibilityEvaluator(MachineAssignmentRepository machineAssignmentRepository) {
        this.machineAssignmentRepository = machineAssignmentRepository;
    }

    public boolean isCompatible(Operation operation, Workstation workstation) {
        try {
            validateCompatibility(operation, workstation);
            return true;
        } catch (IncompatibleWorkstationException e) {
            return false;
        }
    }

    public void validateCompatibility(Operation operation, Workstation workstation) {
        Objects.requireNonNull(operation, "operation must not be null");
        Objects.requireNonNull(workstation, "workstation must not be null");

        if (workstation.getStatus() != WorkstationStatus.ACTIVA) {
            throw new IncompatibleWorkstationException(
                    "Workstation " + workstation.getCode() + " is not active (status: " + workstation.getStatus() + ")"
            );
        }

        Machine machine = null;
        if (workstation.getWorkstationType().isMachineDependent()) {
            Optional<MachineAssignment> assignmentOpt = machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(workstation.getId());
            if (assignmentOpt.isEmpty()) {
                throw new IncompatibleWorkstationException(
                        "Workstation " + workstation.getCode() + " is a machine workstation but has no active machine assigned (No active machine assigned)"
                );
            }

            MachineAssignment assignment = assignmentOpt.get();
            machine = assignment.getMachine();
            if (machine == null || !machine.isActive()) {
                throw new IncompatibleWorkstationException(
                        "Workstation " + workstation.getCode() + " has an inactive machine assigned"
                );
            }

            OperationalStatus opStatus = machine.getOperationalStatus();
            boolean isUsable = opStatus == OperationalStatus.OPERATIVA
                    || opStatus == OperationalStatus.EN_PRODUCCION
                    || opStatus == OperationalStatus.DETENIDA;
            if (!isUsable) {
                throw new IncompatibleWorkstationException(
                        "Workstation " + workstation.getCode() + " machine is not available (status: " + opStatus + ")"
                );
            }
        }

        validateRequiredCapabilities(operation, workstation, machine);
    }

    public void validateRequiredCapabilities(Operation operation, Workstation workstation, Machine machine) {
        Objects.requireNonNull(operation, "operation must not be null");
        Objects.requireNonNull(workstation, "workstation must not be null");

        Set<Capability> effectiveCapabilities = new HashSet<>(
                workstation.getCapabilities() != null ? workstation.getCapabilities() : Set.of()
        );
        if (machine != null && machine.getCapabilities() != null) {
            effectiveCapabilities.addAll(machine.getCapabilities());
        }

        Set<Capability> requiredCapabilities = operation.getRequiredCapabilities();
        if (requiredCapabilities != null && !requiredCapabilities.isEmpty()) {
            Set<UUID> effectiveCapIds = effectiveCapabilities.stream()
                    .map(Capability::getId)
                    .collect(Collectors.toSet());

            Set<UUID> missingCapIds = requiredCapabilities.stream()
                    .map(Capability::getId)
                    .filter(capId -> !effectiveCapIds.contains(capId))
                    .collect(Collectors.toSet());

            if (!missingCapIds.isEmpty()) {
                throw new IncompatibleWorkstationException(
                        "Workstation " + workstation.getCode() + " is missing required capabilities: " + missingCapIds
                );
            }
        }
    }
}
