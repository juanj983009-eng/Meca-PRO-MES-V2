package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigWasteRecordDto;
import com.mecapro.mes.sig.domain.SigWasteStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SigWasteRecordResponse(
        UUID id,
        UUID companyId,
        UUID plantId,
        UUID areaId,
        UUID wasteTypeId,
        BigDecimal quantity,
        SigWasteStatus status,
        UUID recordedByUserId,
        Instant recordedAt,
        UUID disposedByUserId,
        Instant disposedAt,
        UUID cancelledByUserId,
        Instant cancelledAt,
        String cancellationReason,
        String notes
) {
    public static SigWasteRecordResponse fromDto(SigWasteRecordDto dto) {
        return new SigWasteRecordResponse(
                dto.id(),
                dto.companyId(),
                dto.plantId(),
                dto.areaId(),
                dto.wasteTypeId(),
                dto.quantity(),
                dto.status(),
                dto.recordedByUserId(),
                dto.recordedAt(),
                dto.disposedByUserId(),
                dto.disposedAt(),
                dto.cancelledByUserId(),
                dto.cancelledAt(),
                dto.cancellationReason(),
                dto.notes()
        );
    }
}
