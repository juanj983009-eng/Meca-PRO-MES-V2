package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.resources.application.ActiveExecutionResourceGuard;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

@Component
public class ExecutionResourceUsageAdapter implements ActiveExecutionResourceGuard {

    private final OperationExecutionRepository operationExecutionRepository;

    public ExecutionResourceUsageAdapter(OperationExecutionRepository operationExecutionRepository) {
        this.operationExecutionRepository = Objects.requireNonNull(operationExecutionRepository, "operationExecutionRepository must not be null");
    }

    @Override
    public boolean isDeviceInActiveExecution(UUID deviceId) {
        if (deviceId == null) {
            return false;
        }
        return operationExecutionRepository.existsActiveByDeviceId(deviceId);
    }

    @Override
    public boolean isMachineInActiveExecution(UUID machineId) {
        if (machineId == null) {
            return false;
        }
        return operationExecutionRepository.existsActiveByMachineId(machineId);
    }

    @Override
    public boolean isWorkstationInActiveExecution(UUID workstationId) {
        if (workstationId == null) {
            return false;
        }
        return operationExecutionRepository.existsActiveByWorkstationId(workstationId);
    }
}
