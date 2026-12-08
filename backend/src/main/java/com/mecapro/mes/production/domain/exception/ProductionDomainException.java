package com.mecapro.mes.production.domain.exception;

public class ProductionDomainException extends RuntimeException {

    public ProductionDomainException(String message) {
        super(message);
    }

    public ProductionDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
