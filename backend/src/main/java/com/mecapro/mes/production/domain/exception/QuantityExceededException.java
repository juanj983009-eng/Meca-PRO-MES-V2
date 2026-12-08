package com.mecapro.mes.production.domain.exception;

public class QuantityExceededException extends ProductionDomainException {

    public QuantityExceededException(String message) {
        super(message);
    }
}
