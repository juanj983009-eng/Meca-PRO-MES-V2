package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigRiskAssessmentDto(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        String code,
        String name,
        int revisionNumber,
        SigRiskAssessmentStatus status,
        LocalDate effectiveFrom,
        UUID approvedByUserId,
        Instant activatedAt,
        UUID createdByUserId
) {
    public static SigRiskAssessmentDto fromDomain(SigRiskAssessment domain) {
        return new SigRiskAssessmentDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getCode(),
                domain.getName(),
                domain.getRevisionNumber(),
                domain.getStatus(),
                domain.getEffectiveFrom(),
                domain.getApprovedByUserId(),
                domain.getActivatedAt(),
                domain.getCreatedByUserId()
        );
    }
}
