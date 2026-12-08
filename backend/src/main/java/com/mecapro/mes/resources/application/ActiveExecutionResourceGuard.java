package com.mecapro.mes.resources.application;

import java.util.UUID;

public interface ActiveExecutionResourceGuard {

    boolean isDeviceInActiveExecution(UUID deviceId);

    boolean isMachineInActiveExecution(UUID machineId);

    boolean isWorkstationInActiveExecution(UUID workstationId);
}
