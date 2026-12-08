package com.mecapro.mes.sig.application.command;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record RecordWasteCommand(
        UUID companyId,
        UUID plantId,
        UUID areaId,
        UUID wasteTypeId,
        BigDecimal quantity,
        UUID recordedByUserId,
        String notes
) {
    public RecordWasteCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(wasteTypeId, "wasteTypeId must not be null");
        Objects.requireNonNull(recordedByUserId, "recordedByUserId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("quantity must be strictly greater than zero");
        }
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }
}
