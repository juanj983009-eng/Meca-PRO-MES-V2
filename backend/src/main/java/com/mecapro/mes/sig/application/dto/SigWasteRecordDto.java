package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SigWasteRecordDto(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        UUID wasteTypeId,
        BigDecimal quantity,
        Instant recordedAt,
        UUID recordedByUserId,
        Instant disposedAt,
        UUID disposedByUserId,
        String cancellationReason,
        Instant cancelledAt,
        UUID cancelledByUserId,
        String notes,
        SigWasteStatus status
) {
    public static SigWasteRecordDto fromDomain(SigWasteRecord domain) {
        return new SigWasteRecordDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getWasteTypeId(),
                domain.getQuantity(),
                domain.getRecordedAt(),
                domain.getRecordedByUserId(),
                domain.getDisposedAt(),
                domain.getDisposedByUserId(),
                domain.getCancellationReason(),
                domain.getCancelledAt(),
                domain.getCancelledByUserId(),
                domain.getNotes(),
                domain.getStatus()
        );
    }
}
