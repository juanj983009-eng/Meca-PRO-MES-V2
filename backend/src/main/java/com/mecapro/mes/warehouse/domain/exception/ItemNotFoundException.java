package com.mecapro.mes.warehouse.domain.exception;

public class ItemNotFoundException extends WarehouseDomainException {

    public ItemNotFoundException(String message) {
        super(message);
    }

    public ItemNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
