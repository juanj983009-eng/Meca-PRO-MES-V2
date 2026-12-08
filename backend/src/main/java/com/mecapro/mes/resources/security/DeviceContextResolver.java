package com.mecapro.mes.resources.security;

import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.resources.api.dto.AreaSummaryDto;
import com.mecapro.mes.resources.api.dto.DeviceContextResponse;
import com.mecapro.mes.resources.api.dto.DeviceSummaryDto;
import com.mecapro.mes.resources.api.dto.MachineSummaryDto;
import com.mecapro.mes.resources.api.dto.PlantSummaryDto;
import com.mecapro.mes.resources.api.dto.WorkstationSummaryDto;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class DeviceContextResolver {

    private final DeviceTokenService deviceTokenService;
    private final DeviceAssignmentRepository deviceAssignmentRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;

    public DeviceContextResolver(
            DeviceTokenService deviceTokenService,
            DeviceAssignmentRepository deviceAssignmentRepository,
            MachineAssignmentRepository machineAssignmentRepository) {
        this.deviceTokenService = deviceTokenService;
        this.deviceAssignmentRepository = deviceAssignmentRepository;
        this.machineAssignmentRepository = machineAssignmentRepository;
    }

    @Transactional
    public DeviceContextResponse resolveContext(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Device token header X-Device-Token is required");
        }

        Device device = deviceTokenService.resolveDevice(rawToken)
            .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Optional<DeviceAssignment> optAssignment = deviceAssignmentRepository
            .findByDeviceIdAndValidToIsNull(device.getId());

        if (optAssignment.isEmpty()) {
            return DeviceContextResponse.unconfigured(
                new DeviceSummaryDto(device.getId(), device.getCode(), device.getName()),
                "Dispositivo no asignado a ninguna estación de trabajo. Solicite configuración a un administrador."
            );
        }

        DeviceAssignment assignment = optAssignment.get();
        Workstation ws = assignment.getWorkstation();
        Area area = ws.getArea();
        Plant plant = area.getPlant();

        Optional<MachineAssignment> optMachineAssignment = machineAssignmentRepository
            .findByWorkstationIdAndValidToIsNull(ws.getId());

        Machine machine = optMachineAssignment.map(MachineAssignment::getMachine).orElse(null);

        return DeviceContextResponse.configured(
            new DeviceSummaryDto(device.getId(), device.getCode(), device.getName()),
            new WorkstationSummaryDto(ws.getId(), ws.getCode(), ws.getName()),
            new AreaSummaryDto(area.getId(), area.getCode(), area.getName()),
            new PlantSummaryDto(plant.getId(), plant.getCode(), plant.getName()),
            machine != null
                ? new MachineSummaryDto(machine.getId(), machine.getCode(), machine.getName(), machine.getOperationalStatus().name())
                : null
        );
    }

    @Transactional(readOnly = true)
    public Optional<Device> findDeviceByToken(String rawToken) {
        return deviceTokenService.findDeviceByToken(rawToken);
    }

    @Transactional(readOnly = true)
    public Optional<DeviceAssignment> findActiveDeviceAssignment(java.util.UUID deviceId) {
        return deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(deviceId);
    }

    @Transactional(readOnly = true)
    public Optional<MachineAssignment> findActiveMachineAssignment(java.util.UUID workstationId) {
        return machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(workstationId);
    }

    @Transactional(readOnly = true)
    public Optional<Machine> findActiveMachine(java.util.UUID workstationId) {
        return machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(workstationId)
            .map(MachineAssignment::getMachine);
    }
}
