package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.QualityRelease;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QualityReleaseDetail(
        UUID id,
        UUID inspectionId,
        UUID hpId,
        BigDecimal releasedQty,
        UUID releasedByUserId,
        String releasedByUsername,
        Instant releasedAt,
        String notes,
        Instant createdAt
) {
    public static QualityReleaseDetail from(QualityRelease r) {
        return new QualityReleaseDetail(
                r.getId(),
                r.getInspection().getId(),
                r.getHp().getId(),
                r.getReleasedQty(),
                r.getReleasedByUser().getId(),
                r.getReleasedByUser().getUsername(),
                r.getReleasedAt(),
                r.getNotes(),
                r.getCreatedAt()
        );
    }
}
