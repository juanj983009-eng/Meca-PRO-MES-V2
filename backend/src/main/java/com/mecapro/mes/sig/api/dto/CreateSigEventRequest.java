package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.SigEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateSigEventRequest(
        @NotNull UUID companyId,
        @NotNull UUID plantId,
        UUID areaId,
        UUID workstationId,
        UUID machineId,
        UUID affectedWorkerId,
        @NotNull SigEventType type,
        @NotNull SigSeverity severity,
        @NotNull Instant occurredAt,
        @NotBlank @Size(max = 200) String title,
        @NotBlank String description,
        String immediateAction
) {}
