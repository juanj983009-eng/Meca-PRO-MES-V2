package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SigCorrectiveActionDto(
        UUID id,
        UUID eventId,
        String description,
        UUID responsibleWorkerId,
        UUID assignedByUserId,
        LocalDate dueDate,
        SigCorrectiveActionStatus status,
        Instant completedAt,
        Instant verifiedAt,
        UUID verifiedByUserId,
        String verificationNotes,
        String cancellationReason,
        Instant cancelledAt,
        UUID cancelledByUserId
) {
    public static SigCorrectiveActionDto fromDomain(SigCorrectiveAction domain) {
        return new SigCorrectiveActionDto(
                domain.getId(),
                domain.getEventId(),
                domain.getDescription(),
                domain.getResponsibleWorkerId(),
                domain.getAssignedByUserId(),
                domain.getDueDate(),
                domain.getStatus(),
                domain.getCompletedAt(),
                domain.getVerifiedAt(),
                domain.getVerifiedByUserId(),
                domain.getVerificationNotes(),
                domain.getCancellationReason(),
                domain.getCancelledAt(),
                domain.getCancelledByUserId()
        );
    }
}
