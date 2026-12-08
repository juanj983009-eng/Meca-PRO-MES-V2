package com.mecapro.mes.warehouse.domain.exception;

public class InventoryLotNotFoundException extends WarehouseDomainException {

    public InventoryLotNotFoundException(String message) {
        super(message);
    }

    public InventoryLotNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
