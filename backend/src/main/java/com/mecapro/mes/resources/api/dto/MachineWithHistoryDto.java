package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.util.List;

public record MachineWithHistoryDto(
    MachineDetailDto machine,
    List<MachineAssignmentHistoryDto> history
) implements Serializable {}
