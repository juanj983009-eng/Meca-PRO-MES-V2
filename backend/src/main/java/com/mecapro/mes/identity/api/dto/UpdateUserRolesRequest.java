package com.mecapro.mes.identity.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UpdateUserRolesRequest(
        @NotNull(message = "roleCodes is required")
        List<String> roleCodes
) {}
