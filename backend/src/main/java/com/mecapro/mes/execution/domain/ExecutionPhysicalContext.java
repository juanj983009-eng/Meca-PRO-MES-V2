package com.mecapro.mes.execution.domain;

import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.Machine;

import java.util.Objects;

/**
 * Value object inmutable que representa el contexto físico operacional actual
 * resuelto a partir de un terminal (dispositivo, estación y máquina opcional).
 *
 * No representa un snapshot histórico persistido (lo cual corresponde a OperationExecution).
 */
public record ExecutionPhysicalContext(
        Device device,
        Workstation workstation,
        Machine machine
) {
    public ExecutionPhysicalContext {
        Objects.requireNonNull(device, "device must not be null");
        Objects.requireNonNull(workstation, "workstation must not be null");
    }

    public boolean hasMachine() {
        return machine != null;
    }
}
