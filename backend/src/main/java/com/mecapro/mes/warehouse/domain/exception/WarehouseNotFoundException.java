package com.mecapro.mes.warehouse.domain.exception;

public class WarehouseNotFoundException extends WarehouseDomainException {

    public WarehouseNotFoundException(String message) {
        super(message);
    }

    public WarehouseNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
