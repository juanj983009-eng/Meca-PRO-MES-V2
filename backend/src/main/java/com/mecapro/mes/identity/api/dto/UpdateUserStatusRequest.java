package com.mecapro.mes.identity.api.dto;

import com.mecapro.mes.identity.domain.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "status is required")
        UserStatus status
) {}
