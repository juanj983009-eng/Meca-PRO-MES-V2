package com.mecapro.mes.warehouse.application.command;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record ReceiptCommand(
        UUID companyId,
        UUID plantId,
        UUID destinationLocationId,
        UUID itemId,
        BigDecimal quantity,
        String supplierLot,
        String referenceType,
        UUID referenceId,
        String notes,
        UUID performedByUserId
) {
    public ReceiptCommand {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(destinationLocationId, "destinationLocationId must not be null");
        Objects.requireNonNull(itemId, "itemId must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(performedByUserId, "performedByUserId must not be null");
        supplierLot = (supplierLot != null && !supplierLot.isBlank()) ? supplierLot.trim() : null;
        referenceType = (referenceType != null && !referenceType.isBlank()) ? referenceType.trim() : null;
        notes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
    }

    public String supplierLotNumber() {
        return supplierLot;
    }
}
