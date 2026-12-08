package com.mecapro.mes.sig.application.command;

import java.util.Objects;
import java.util.UUID;

public record UpdateWasteTypeCommand(
        UUID id,
        String name,
        boolean hazardous,
        boolean active
) {
    public UpdateWasteTypeCommand {
        Objects.requireNonNull(id, "id must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        name = name.trim();
    }
}
