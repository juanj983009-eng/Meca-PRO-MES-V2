package com.mecapro.mes.downtime.application.dto;

import org.springframework.security.core.Authentication;

import java.util.Objects;
import java.util.UUID;

public record StartDowntimeCommand(
        UUID executionId,
        UUID reasonId,
        String note,
        String rawDeviceToken,
        Authentication authentication
) {
    public StartDowntimeCommand {
        Objects.requireNonNull(executionId, "executionId must not be null");
        Objects.requireNonNull(reasonId, "reasonId must not be null");
    }
}
