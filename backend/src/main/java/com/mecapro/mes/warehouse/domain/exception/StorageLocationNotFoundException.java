package com.mecapro.mes.warehouse.domain.exception;

public class StorageLocationNotFoundException extends WarehouseDomainException {

    public StorageLocationNotFoundException(String message) {
        super(message);
    }

    public StorageLocationNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
