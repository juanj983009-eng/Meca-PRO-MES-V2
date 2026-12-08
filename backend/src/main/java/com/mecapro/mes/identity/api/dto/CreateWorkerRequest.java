package com.mecapro.mes.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateWorkerRequest(
    @NotNull UUID companyId,
    @NotBlank @Size(max = 30) String employeeCode,
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Size(max = 50) String documentNumber
) {}
