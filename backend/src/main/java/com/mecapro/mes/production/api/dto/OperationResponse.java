package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record OperationResponse(
        UUID id,
        UUID hpId,
        Integer sequenceNo,
        String code,
        String operationType,
        String description,
        Integer estimatedDurationMinutes,
        OperationStatus status,
        String cancellationReason,
        Instant cancelledAt,
        List<CapabilitySummaryDto> requiredCapabilities,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static OperationResponse from(Operation op) {
        List<CapabilitySummaryDto> capabilities = op.getRequiredCapabilities() != null
                ? op.getRequiredCapabilities().stream()
                .map(c -> new CapabilitySummaryDto(c.getId(), c.getCode(), c.getName()))
                .sorted(Comparator.comparing(CapabilitySummaryDto::code))
                .toList()
                : List.of();

        return new OperationResponse(
                op.getId(),
                op.getHp().getId(),
                op.getSequenceNo(),
                op.getCode(),
                op.getOperationType(),
                op.getDescription(),
                op.getEstimatedDurationMinutes(),
                op.getStatus(),
                op.getCancellationReason(),
                op.getCancelledAt(),
                capabilities,
                op.getCreatedAt(),
                op.getUpdatedAt(),
                op.getVersion()
        );
    }
}
