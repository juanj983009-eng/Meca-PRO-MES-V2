package com.mecapro.mes.resources.api.dto;

import com.mecapro.mes.resources.domain.OperationalStatus;
import java.util.List;
import java.util.UUID;

public record TransferImpactResponse(
        UUID machineId,
        String machineCode,
        OperationalStatus machineStatus,
        boolean expectUnassigned,
        UUID expectedAssignmentId,
        WorkstationSummaryDto sourceWorkstation,
        WorkstationSummaryDto targetWorkstation,
        DeviceImpactDto deviceOnSource,
        List<ScheduledOperationImpactDto> originScheduledOperations,
        List<ScheduledOperationImpactDto> targetScheduledOperations,
        String impactDigest
) {
    public record DeviceImpactDto(
            UUID id,
            String code,
            String name,
            String note
    ) {}
}
