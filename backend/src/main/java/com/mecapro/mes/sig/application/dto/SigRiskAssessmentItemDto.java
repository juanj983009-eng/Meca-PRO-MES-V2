package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigRiskLevel;

import java.util.UUID;

public record SigRiskAssessmentItemDto(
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
    public static SigRiskAssessmentItemDto fromDomain(SigRiskAssessmentItem domain) {
        return new SigRiskAssessmentItemDto(
                domain.getId(),
                domain.getAssessmentId(),
                domain.getSequenceNo(),
                domain.getProcessName(),
                domain.getActivity(),
                domain.isRoutine(),
                domain.getHazard(),
                domain.getRisk(),
                domain.getExistingControls(),
                domain.getProposedControls(),
                domain.getProbability(),
                domain.getSeverity(),
                domain.getRiskScore(),
                domain.getRiskLevel(),
                domain.getResponsibleUserId()
        );
    }
}
