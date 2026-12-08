package com.mecapro.mes.identity.api.dto;

public record CsrfResponse(
    String token,
    String headerName,
    String parameterName
) {}
