package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

public record MachineAssignmentHistoryDto(
    UUID id,
    UUID workstationId,
    String workstationCode,
    String workstationName,
    Instant validFrom,
    Instant validTo,
    String reason,
    String assignedBy
) implements Serializable {}
