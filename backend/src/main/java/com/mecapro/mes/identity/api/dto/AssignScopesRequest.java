package com.mecapro.mes.identity.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AssignScopesRequest(
    @NotNull @Valid List<ScopeAssignmentItem> scopes
) {}
