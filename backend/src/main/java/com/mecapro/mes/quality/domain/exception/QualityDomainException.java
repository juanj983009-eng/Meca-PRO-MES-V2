package com.mecapro.mes.quality.domain.exception;

public abstract class QualityDomainException extends RuntimeException {

    protected QualityDomainException(String message) {
        super(message);
    }

    protected QualityDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
