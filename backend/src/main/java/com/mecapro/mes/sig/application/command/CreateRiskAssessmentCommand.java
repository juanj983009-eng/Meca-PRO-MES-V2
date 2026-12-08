package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record CreateRiskAssessmentCommand(
        UUID companyId,
        UUID plantId,
        UUID areaId,
        String code,
        String name,
        UUID createdByUserId
) {
    public CreateRiskAssessmentCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(createdByUserId, "createdByUserId must not be null");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        code = code.trim();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        name = name.trim();
    }
}
