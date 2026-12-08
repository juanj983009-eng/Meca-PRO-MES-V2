package com.mecapro.mes.sig.domain.exception;

public abstract class SigDomainException extends RuntimeException {

    protected SigDomainException(String message) {
        super(message);
    }

    protected SigDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
