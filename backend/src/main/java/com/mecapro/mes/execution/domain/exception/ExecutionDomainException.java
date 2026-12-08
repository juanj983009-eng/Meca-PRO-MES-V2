package com.mecapro.mes.execution.domain.exception;

public abstract class ExecutionDomainException extends RuntimeException {

    protected ExecutionDomainException(String message) {
        super(message);
    }

    protected ExecutionDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
