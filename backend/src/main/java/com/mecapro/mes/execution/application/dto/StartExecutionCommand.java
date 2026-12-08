package com.mecapro.mes.execution.application.dto;

import org.springframework.security.core.Authentication;

import java.util.Objects;
import java.util.UUID;

public record StartExecutionCommand(
        UUID scheduleId,
        String rawDeviceToken,
        Authentication authentication
) {
    public StartExecutionCommand {
        Objects.requireNonNull(scheduleId, "scheduleId must not be null");
        Objects.requireNonNull(rawDeviceToken, "rawDeviceToken must not be null");
        Objects.requireNonNull(authentication, "authentication must not be null");
    }
}
