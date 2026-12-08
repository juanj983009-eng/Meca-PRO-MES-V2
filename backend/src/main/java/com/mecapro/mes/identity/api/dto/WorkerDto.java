package com.mecapro.mes.identity.api.dto;

import java.io.Serializable;
import java.util.UUID;

public record WorkerDto(
    UUID id,
    UUID companyId,
    String employeeCode,
    String firstName,
    String lastName,
    String documentNumber,
    boolean active
) implements Serializable {}
