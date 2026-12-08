package com.mecapro.mes.identity.api.dto;

import com.mecapro.mes.identity.domain.ScopeType;
import java.io.Serializable;
import java.util.UUID;

public record UserScopeDto(
    UUID id,
    ScopeType scopeType,
    UUID companyId,
    UUID plantId,
    UUID areaId
) implements Serializable {}
