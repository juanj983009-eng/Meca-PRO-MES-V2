package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.util.UUID;

public record MachineLocationDto(
    UUID plantId,
    String plantCode,
    String plantName,
    UUID areaId,
    String areaCode,
    String areaName,
    UUID workstationId,
    String workstationCode,
    String workstationName
) implements Serializable {}
