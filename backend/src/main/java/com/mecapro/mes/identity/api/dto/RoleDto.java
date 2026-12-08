package com.mecapro.mes.identity.api.dto;

import java.util.UUID;

public record RoleDto(
        UUID id,
        String code,
        String name,
        String description
) {}
