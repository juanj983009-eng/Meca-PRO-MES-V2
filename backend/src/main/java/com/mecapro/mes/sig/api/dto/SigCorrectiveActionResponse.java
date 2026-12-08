package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigCorrectiveActionDto;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigCorrectiveActionResponse(
        UUID id,
        UUID eventId,
        String description,
        UUID responsibleWorkerId,
        LocalDate dueDate,
        SigCorrectiveActionStatus status,
        UUID assignedByUserId,
        Instant completedAt,
        UUID verifiedByUserId,
        Instant verifiedAt,
        String verificationNotes,
        UUID cancelledByUserId,
        Instant cancelledAt,
        String cancellationReason
) {
    public static SigCorrectiveActionResponse fromDto(SigCorrectiveActionDto dto) {
        return new SigCorrectiveActionResponse(
                dto.id(),
                dto.eventId(),
                dto.description(),
                dto.responsibleWorkerId(),
                dto.dueDate(),
                dto.status(),
                dto.assignedByUserId(),
                dto.completedAt(),
                dto.verifiedByUserId(),
                dto.verifiedAt(),
                dto.verificationNotes(),
                dto.cancelledByUserId(),
                dto.cancelledAt(),
                dto.cancellationReason()
        );
    }
}
