package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.ReworkCycle;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReworkCycleDetail(
        UUID id,
        UUID nonConformityId,
        UUID hpId,
        BigDecimal reworkQty,
        int cycleNumber,
        UUID createdByUserId,
        String createdByUsername,
        Instant createdAt
) {
    public static ReworkCycleDetail from(ReworkCycle rc) {
        return new ReworkCycleDetail(
                rc.getId(),
                rc.getNonConformity().getId(),
                rc.getHp().getId(),
                rc.getReworkQty(),
                rc.getCycleNumber(),
                rc.getCreatedByUser().getId(),
                rc.getCreatedByUser().getUsername(),
                rc.getCreatedAt()
        );
    }
}
