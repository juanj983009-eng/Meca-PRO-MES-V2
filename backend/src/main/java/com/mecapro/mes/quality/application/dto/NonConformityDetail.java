package com.mecapro.mes.quality.application.dto;

import com.mecapro.mes.quality.domain.DefectCode;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.NonConformityDisposition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record NonConformityDetail(
        UUID id,
        UUID inspectionId,
        UUID hpId,
        BigDecimal affectedQty,
        DefectCode defectCode,
        String description,
        NonConformityDisposition disposition,
        Instant disposedAt,
        UUID disposedByUserId,
        String disposedByUsername,
        UUID createdByUserId,
        String createdByUsername,
        Instant createdAt,
        Instant updatedAt,
        ReworkCycleDetail reworkCycle,
        ScrapRecordDetail scrapRecord
) {
    public static NonConformityDetail from(NonConformity nc, ReworkCycleDetail reworkCycle, ScrapRecordDetail scrapRecord) {
        return new NonConformityDetail(
                nc.getId(),
                nc.getInspection().getId(),
                nc.getHp().getId(),
                nc.getAffectedQty(),
                nc.getDefectCode(),
                nc.getDescription(),
                nc.getDisposition(),
                nc.getDisposedAt(),
                nc.getDisposedByUser() != null ? nc.getDisposedByUser().getId() : null,
                nc.getDisposedByUser() != null ? nc.getDisposedByUser().getUsername() : null,
                nc.getCreatedByUser().getId(),
                nc.getCreatedByUser().getUsername(),
                nc.getCreatedAt(),
                nc.getUpdatedAt(),
                reworkCycle,
                scrapRecord
        );
    }
}
