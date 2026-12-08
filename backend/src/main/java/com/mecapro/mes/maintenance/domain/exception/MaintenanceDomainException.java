package com.mecapro.mes.maintenance.domain.exception;

public abstract class MaintenanceDomainException extends RuntimeException {

    protected MaintenanceDomainException(String message) {
        super(message);
    }

    protected MaintenanceDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
