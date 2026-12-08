package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HpResponse(
        UUID id,
        UUID workOrderId,
        String code,
        Integer sequenceInOrder,
        BigDecimal plannedQty,
        String unitOfMeasure,
        HpPriority priority,
        String priorityReason,
        Instant priorityChangedAt,
        String priorityChangedBy,
        HpStatus status,
        String description,
        String cancellationReason,
        Instant cancelledAt,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static HpResponse from(Hp hp) {
        String changedById = hp.getPriorityChangedBy() != null ? hp.getPriorityChangedBy().getId().toString() : null;

        return new HpResponse(
                hp.getId(),
                hp.getWorkOrder().getId(),
                hp.getCode(),
                hp.getSequenceInOrder(),
                hp.getPlannedQty(),
                hp.getUnitOfMeasure(),
                hp.getPriority(),
                hp.getPriorityReason(),
                hp.getPriorityChangedAt(),
                changedById,
                hp.getStatus(),
                hp.getDescription(),
                hp.getCancellationReason(),
                hp.getCancelledAt(),
                hp.getCreatedAt(),
                hp.getUpdatedAt(),
                hp.getVersion()
        );
    }
}
