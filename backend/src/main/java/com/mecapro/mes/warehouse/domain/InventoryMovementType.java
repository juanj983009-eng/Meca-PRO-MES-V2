package com.mecapro.mes.warehouse.domain;

import com.mecapro.mes.warehouse.domain.exception.InvalidMovementException;

import java.util.UUID;

public enum InventoryMovementType {
    RECEIPT,
    ISSUE,
    TRANSFER,
    PRODUCTION_RECEIPT,
    PRODUCTION_CONSUMPTION,
    ADJUSTMENT_IN,
    ADJUSTMENT_OUT;

    public void validateLocations(UUID fromLocationId, UUID toLocationId) {
        switch (this) {
            case RECEIPT, PRODUCTION_RECEIPT, ADJUSTMENT_IN -> {
                if (fromLocationId != null) {
                    throw new InvalidMovementException(name() + " movement must not have a fromLocationId");
                }
                if (toLocationId == null) {
                    throw new InvalidMovementException(name() + " movement requires toLocationId");
                }
            }
            case ISSUE, PRODUCTION_CONSUMPTION, ADJUSTMENT_OUT -> {
                if (fromLocationId == null) {
                    throw new InvalidMovementException(name() + " movement requires fromLocationId");
                }
                if (toLocationId != null) {
                    throw new InvalidMovementException(name() + " movement must not have a toLocationId");
                }
            }
            case TRANSFER -> {
                if (fromLocationId == null) {
                    throw new InvalidMovementException("TRANSFER movement requires fromLocationId");
                }
                if (toLocationId == null) {
                    throw new InvalidMovementException("TRANSFER movement requires toLocationId");
                }
                if (fromLocationId.equals(toLocationId)) {
                    throw new InvalidMovementException("TRANSFER movement requires fromLocationId and toLocationId to be distinct");
                }
            }
        }
    }
}
