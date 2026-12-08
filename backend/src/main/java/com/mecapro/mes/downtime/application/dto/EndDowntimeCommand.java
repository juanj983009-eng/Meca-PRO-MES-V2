package com.mecapro.mes.downtime.application.dto;

import org.springframework.security.core.Authentication;

import java.util.Objects;
import java.util.UUID;

public record EndDowntimeCommand(
        UUID downtimeId,
        String rawDeviceToken,
        Authentication authentication
) {
    public EndDowntimeCommand {
        Objects.requireNonNull(downtimeId, "downtimeId must not be null");
    }
}
