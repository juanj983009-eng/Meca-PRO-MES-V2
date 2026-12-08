package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigPpeAssignmentDto;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeEffectiveStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigPpeAssignmentResponse(
        UUID id,
        UUID companyId,
        UUID workerId,
        UUID itemId,
        int quantity,
        Instant deliveredAt,
        LocalDate expiresAt,
        UUID deliveredByUserId,
        UUID warehouseMovementId,
        String notes,
        SigPpeAssignmentStatus persistedStatus,
        SigPpeEffectiveStatus effectiveStatus
) {
    public static SigPpeAssignmentResponse fromDto(SigPpeAssignmentDto dto) {
        return new SigPpeAssignmentResponse(
                dto.id(),
                dto.companyId(),
                dto.workerId(),
                dto.itemId(),
                dto.quantity(),
                dto.deliveredAt(),
                dto.expiresAt(),
                dto.deliveredByUserId(),
                dto.warehouseMovementId(),
                dto.notes(),
                dto.status(),
                dto.effectiveStatus()
        );
    }
}
