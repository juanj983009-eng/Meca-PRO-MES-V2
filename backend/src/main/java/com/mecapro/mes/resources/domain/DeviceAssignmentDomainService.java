package com.mecapro.mes.resources.domain;

import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

@Service
public class DeviceAssignmentDomainService {

    private final DeviceAssignmentRepository deviceAssignmentRepository;

    public DeviceAssignmentDomainService(DeviceAssignmentRepository deviceAssignmentRepository) {
        this.deviceAssignmentRepository = deviceAssignmentRepository;
    }

    @Transactional
    public DeviceAssignment reassignDevice(Device device, Workstation targetWorkstation,
                                          String reason, String assignedBy, Instant timestamp) {
        Objects.requireNonNull(device, "device must not be null");
        Objects.requireNonNull(targetWorkstation, "targetWorkstation must not be null");
        Objects.requireNonNull(assignedBy, "assignedBy must not be null");
        Instant at = timestamp != null ? timestamp : Instant.now();

        if (device.getStatus() == DeviceStatus.REVOKED) {
            throw new ResourceDomainException("Cannot assign revoked device: " + device.getCode());
        }

        if (targetWorkstation.getStatus() != WorkstationStatus.ACTIVA) {
            throw new ResourceDomainException("Target workstation is not active: " + targetWorkstation.getCode());
        }

        Optional<DeviceAssignment> currentOccupant = deviceAssignmentRepository
                .findByWorkstationIdAndValidToIsNull(targetWorkstation.getId());
        if (currentOccupant.isPresent()) {
            if (currentOccupant.get().getDevice().getId().equals(device.getId())) {
                throw new ResourceDomainException("Device " + device.getCode() + " is already assigned to workstation " + targetWorkstation.getCode());
            }
            throw new ResourceDomainException("Target workstation " + targetWorkstation.getCode() + " already has active device " + currentOccupant.get().getDevice().getCode());
        }

        Optional<DeviceAssignment> activeDeviceAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(device.getId());
        if (activeDeviceAssignment.isPresent()) {
            DeviceAssignment current = activeDeviceAssignment.get();
            current.close(at);
            deviceAssignmentRepository.saveAndFlush(current);
        }

        DeviceAssignment newAssignment = DeviceAssignment.create(
                device, targetWorkstation, reason, assignedBy, at
        );

        return deviceAssignmentRepository.save(newAssignment);
    }
}
