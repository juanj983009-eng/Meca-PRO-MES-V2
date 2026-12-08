package com.mecapro.mes.warehouse.domain.exception;

public abstract class WarehouseDomainException extends RuntimeException {

    protected WarehouseDomainException(String message) {
        super(message);
    }

    protected WarehouseDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
