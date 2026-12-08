package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigRiskAssessmentItemDto;
import com.mecapro.mes.sig.domain.SigRiskLevel;

import java.util.UUID;

public record SigRiskAssessmentItemResponse(
        UUID id,
        UUID assessmentId,
        int sequenceNo,
        String processName,
        String activity,
        boolean routine,
        String hazard,
        String risk,
        String existingControls,
        String proposedControls,
        int probability,
        int severity,
        int riskScore,
        SigRiskLevel riskLevel,
        UUID responsibleUserId
) {
    public static SigRiskAssessmentItemResponse fromDto(SigRiskAssessmentItemDto dto) {
        return new SigRiskAssessmentItemResponse(
                dto.id(),
                dto.assessmentId(),
                dto.sequenceNo(),
                dto.processName(),
                dto.activity(),
                dto.routine(),
                dto.hazard(),
                dto.risk(),
                dto.existingControls(),
                dto.proposedControls(),
                dto.probability(),
                dto.severity(),
                dto.riskScore(),
                dto.riskLevel(),
                dto.responsibleUserId()
        );
    }
}
