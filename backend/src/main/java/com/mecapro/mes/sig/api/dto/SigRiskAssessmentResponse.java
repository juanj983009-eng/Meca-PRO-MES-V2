package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigRiskAssessmentResponse(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        String code,
        String name,
        int revisionNumber,
        SigRiskAssessmentStatus status,
        UUID createdByUserId,
        UUID approvedByUserId,
        LocalDate effectiveFrom,
        Instant activatedAt
) {
    public static SigRiskAssessmentResponse fromDto(SigRiskAssessmentDto dto) {
        return new SigRiskAssessmentResponse(
                dto.id(),
                dto.companyId(),
                dto.plantId(),
                dto.areaId(),
                dto.code(),
                dto.name(),
                dto.revisionNumber(),
                dto.status(),
                dto.createdByUserId(),
                dto.approvedByUserId(),
                dto.effectiveFrom(),
                dto.activatedAt()
        );
    }
}
