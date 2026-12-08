package com.mecapro.mes.identity.api.dto;

import com.mecapro.mes.identity.domain.UserStatus;
import java.io.Serializable;
import java.util.List;
import java.util.UUID;

public record UserDetailDto(
    UUID id,
    UUID companyId,
    UUID workerId,
    String username,
    UserStatus status,
    List<String> roles,
    List<UserScopeDto> scopes
) implements Serializable {}
