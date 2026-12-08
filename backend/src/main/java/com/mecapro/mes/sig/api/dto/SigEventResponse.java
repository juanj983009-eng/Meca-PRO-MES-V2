package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigEventDto;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;

import java.time.Instant;
import java.util.UUID;

public record SigEventResponse(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        UUID workstationId,
        UUID machineId,
        UUID affectedWorkerId,
        SigEventType type,
        SigSeverity severity,
        Instant occurredAt,
        String title,
        String description,
        String immediateAction,
        SigEventStatus status,
        UUID reportedByUserId,
        Instant reportedAt,
        UUID investigatedByUserId,
        String investigationNotes,
        Instant closedAt
) {
    public static SigEventResponse fromDto(SigEventDto dto) {
        return new SigEventResponse(
                dto.id(),
                dto.companyId(),
                dto.plantId(),
                dto.areaId(),
                dto.workstationId(),
                dto.machineId(),
                dto.affectedWorkerId(),
                dto.type(),
                dto.severity(),
                dto.occurredAt(),
                dto.title(),
                dto.description(),
                dto.immediateAction(),
                dto.status(),
                dto.reportedByUserId(),
                dto.reportedAt(),
                dto.investigatedByUserId(),
                dto.investigationNotes(),
                dto.closedAt()
        );
    }
}
