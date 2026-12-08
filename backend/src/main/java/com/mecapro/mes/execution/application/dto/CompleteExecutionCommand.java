package com.mecapro.mes.execution.application.dto;

import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record CompleteExecutionCommand(
        UUID executionId,
        BigDecimal processedQty,
        String rawDeviceToken,
        Authentication authentication
) {
    public CompleteExecutionCommand {
        Objects.requireNonNull(executionId, "executionId must not be null");
        Objects.requireNonNull(processedQty, "processedQty must not be null");
        Objects.requireNonNull(rawDeviceToken, "rawDeviceToken must not be null");
        Objects.requireNonNull(authentication, "authentication must not be null");
    }
}
