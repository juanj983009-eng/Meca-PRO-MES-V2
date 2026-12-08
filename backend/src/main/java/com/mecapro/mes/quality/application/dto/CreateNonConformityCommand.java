package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.DefectCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateNonConformityCommand(
        UUID inspectionId,
        BigDecimal affectedQty,
        DefectCode defectCode,
        String description,
        UUID actorUserId,
        Instant createdAt
) {
    public CreateNonConformityCommand(
            UUID inspectionId,
            BigDecimal affectedQty,
            DefectCode defectCode,
            String description,
            UUID actorUserId
    ) {
        this(inspectionId, affectedQty, defectCode, description, actorUserId, null);
    }
}
