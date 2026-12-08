package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.ScrapRecord;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ScrapRecordDetail(
        UUID id,
        UUID nonConformityId,
        UUID hpId,
        BigDecimal scrapQty,
        String reasonCode,
        String notes,
        UUID scrappedByUserId,
        String scrappedByUsername,
        Instant createdAt
) {
    public static ScrapRecordDetail from(ScrapRecord s) {
        return new ScrapRecordDetail(
                s.getId(),
                s.getNonConformity().getId(),
                s.getHp().getId(),
                s.getScrapQty(),
                s.getReasonCode(),
                s.getNotes(),
                s.getScrappedByUser().getId(),
                s.getScrappedByUser().getUsername(),
                s.getCreatedAt()
        );
    }
}
