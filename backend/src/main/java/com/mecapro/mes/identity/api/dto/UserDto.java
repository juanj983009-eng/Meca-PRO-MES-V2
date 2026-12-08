package com.mecapro.mes.identity.api.dto;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

public record UserDto(
    UUID id,
    String username,
    String workerName,
    List<String> roles,
    List<String> permissions,
    List<UserScopeDto> scopes
) implements Serializable {}
