package com.mecapro.mes.identity.api.dto;

import java.io.Serializable;

public record LoginResponse(
    UserDto user
) implements Serializable {}
