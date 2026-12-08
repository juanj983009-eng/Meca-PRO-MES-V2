package com.mecapro.mes.identity.api.dto;

import com.mecapro.mes.identity.domain.UserStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateUserRequest(
    @NotNull UUID companyId,
    UUID workerId,
    @NotBlank @Size(max = 100) String username,
    @NotBlank @Size(min = 6, max = 100) String password,
    List<String> roleCodes,
    UserStatus status,
    @Valid List<ScopeAssignmentItem> scopes
) {}
