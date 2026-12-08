package com.mecapro.mes.resources.domain;

import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

@Service
public class MachineAssignmentDomainService {

    private final MachineAssignmentRepository machineAssignmentRepository;

    public MachineAssignmentDomainService(MachineAssignmentRepository machineAssignmentRepository) {
        this.machineAssignmentRepository = machineAssignmentRepository;
    }

    @Transactional
    public MachineAssignment transferMachine(Machine machine, Workstation targetWorkstation,
                                           String reason, String assignedBy, Instant timestamp) {
        Objects.requireNonNull(machine, "machine must not be null");
        Objects.requireNonNull(targetWorkstation, "targetWorkstation must not be null");
        Objects.requireNonNull(assignedBy, "assignedBy must not be null");
        Instant at = timestamp != null ? timestamp : Instant.now();

        if (targetWorkstation.getStatus() != WorkstationStatus.ACTIVA) {
            throw new ResourceDomainException("Target workstation is not active: " + targetWorkstation.getCode());
        }

        Optional<MachineAssignment> currentOccupant = machineAssignmentRepository
                .findByWorkstationIdAndValidToIsNull(targetWorkstation.getId());
        if (currentOccupant.isPresent()) {
            if (currentOccupant.get().getMachine().getId().equals(machine.getId())) {
                throw new ResourceDomainException("Machine " + machine.getCode() + " is already assigned to workstation " + targetWorkstation.getCode());
            }
            throw new ResourceDomainException("Target workstation " + targetWorkstation.getCode() + " is already occupied by machine " + currentOccupant.get().getMachine().getCode());
        }

        Optional<MachineAssignment> activeMachineAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machine.getId());
        if (activeMachineAssignment.isPresent()) {
            MachineAssignment current = activeMachineAssignment.get();
            current.close(at);
            machineAssignmentRepository.saveAndFlush(current);
        }

        MachineAssignment newAssignment = MachineAssignment.create(
                machine, targetWorkstation, reason, assignedBy, at
        );

        return machineAssignmentRepository.save(newAssignment);
    }
}
