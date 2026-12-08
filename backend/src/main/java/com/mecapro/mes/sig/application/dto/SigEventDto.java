package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;

import java.time.Instant;
import java.util.UUID;

public record SigEventDto(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        UUID workstationId,
        UUID machineId,
        UUID affectedWorkerId,
        UUID reportedByUserId,
        UUID investigatedByUserId,
        SigEventType type,
        SigSeverity severity,
        SigEventStatus status,
        Instant occurredAt,
        Instant reportedAt,
        String title,
        String description,
        String immediateAction,
        String investigationNotes,
        Instant closedAt
) {
    public static SigEventDto fromDomain(SigEvent domain) {
        return new SigEventDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getWorkstationId(),
                domain.getMachineId(),
                domain.getAffectedWorkerId(),
                domain.getReportedByUserId(),
                domain.getInvestigatedByUserId(),
                domain.getType(),
                domain.getSeverity(),
                domain.getStatus(),
                domain.getOccurredAt(),
                domain.getReportedAt(),
                domain.getTitle(),
                domain.getDescription(),
                domain.getImmediateAction(),
                domain.getInvestigationNotes(),
                domain.getClosedAt()
        );
    }
}
