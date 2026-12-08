package com.mecapro.mes.resources.api.dto;

import com.mecapro.mes.resources.domain.OperationalStatus;
import java.io.Serializable;
import java.util.UUID;

public record MachineDetailDto(
    UUID id,
    UUID companyId,
    String code,
    String name,
    String machineType,
    String manufacturer,
    String model,
    String serialNumber,
    OperationalStatus operationalStatus,
    boolean active,
    MachineLocationDto currentLocation
) implements Serializable {}
