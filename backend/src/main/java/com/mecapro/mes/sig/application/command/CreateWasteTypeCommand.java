package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record CreateWasteTypeCommand(
        UUID companyId,
        String code,
        String name,
        boolean hazardous,
        String unitOfMeasure,
        boolean active
) {
    public CreateWasteTypeCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        code = code.trim();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        name = name.trim();
        if (unitOfMeasure == null || unitOfMeasure.isBlank()) {
            throw new IllegalArgumentException("unitOfMeasure must not be blank");
        }
        unitOfMeasure = unitOfMeasure.trim();
    }
}
