package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record AddRiskAssessmentItemCommand(
        UUID assessmentId,
        String processName,
        String activity,
        boolean routine,
        String hazard,
        String risk,
        String existingControls,
        String proposedControls,
        int probability,
        int severity,
        UUID responsibleUserId
) {
    public AddRiskAssessmentItemCommand {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        if (processName == null || processName.isBlank()) {
            throw new IllegalArgumentException("processName must not be blank");
        }
        processName = processName.trim();
        if (activity == null || activity.isBlank()) {
            throw new IllegalArgumentException("activity must not be blank");
        }
        activity = activity.trim();
        if (hazard == null || hazard.isBlank()) {
            throw new IllegalArgumentException("hazard must not be blank");
        }
        hazard = hazard.trim();
        if (risk == null || risk.isBlank()) {
            throw new IllegalArgumentException("risk must not be blank");
        }
        risk = risk.trim();
        if (existingControls == null || existingControls.isBlank()) {
            throw new IllegalArgumentException("existingControls must not be blank");
        }
        existingControls = existingControls.trim();
        proposedControls = (proposedControls != null && !proposedControls.isBlank()) ? proposedControls.trim() : null;
    }
}
