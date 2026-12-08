package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeEffectiveStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigPpeAssignmentDto(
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
        SigPpeAssignmentStatus status,
        SigPpeEffectiveStatus effectiveStatus
) {
    public static SigPpeAssignmentDto fromDomain(SigPpeAssignment domain, LocalDate today) {
        return new SigPpeAssignmentDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getWorkerId(),
                domain.getItemId(),
                domain.getQuantity(),
                domain.getDeliveredAt(),
                domain.getExpiresAt(),
                domain.getDeliveredByUserId(),
                domain.getWarehouseMovementId(),
                domain.getNotes(),
                domain.getStatus(),
                domain.effectiveStatus(today)
        );
    }
}
