package com.mecapro.mes.warehouse.domain.exception;

public class InsufficientStockException extends WarehouseDomainException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
