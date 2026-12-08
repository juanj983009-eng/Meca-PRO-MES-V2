package com.mecapro.mes.identity.api.dto;

import com.mecapro.mes.identity.domain.ScopeType;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ScopeAssignmentItem(
    @NotNull ScopeType scopeType,
    UUID companyId,
    UUID plantId,
    UUID areaId
) {}
