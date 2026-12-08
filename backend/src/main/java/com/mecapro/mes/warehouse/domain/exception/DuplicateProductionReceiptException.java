package com.mecapro.mes.warehouse.domain.exception;

public class DuplicateProductionReceiptException extends WarehouseDomainException {

    public DuplicateProductionReceiptException(String message) {
        super(message);
    }

    public DuplicateProductionReceiptException(String message, Throwable cause) {
        super(message, cause);
    }
}
