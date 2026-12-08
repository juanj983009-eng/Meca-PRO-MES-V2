package com.mecapro.mes.warehouse.domain.exception;

public class InvalidWarehouseContextException extends WarehouseDomainException {

    public InvalidWarehouseContextException(String message) {
        super(message);
    }

    public InvalidWarehouseContextException(String message, Throwable cause) {
        super(message, cause);
    }
}
